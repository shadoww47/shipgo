package com.reyanshraw.shipgo;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.util.Base64;

import androidx.core.content.ContextCompat;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.Reader;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;

/**
 * Talks to Termux through its RUN_COMMAND intent.
 *
 * Termux starts assets/termux/bridge.sh, which connects back to a one-shot server socket that
 * THIS app opened on 127.0.0.1. The socket carries a random nonce (so other apps cannot
 * impersonate Termux), optional stdin, the live command output and the final exit code.
 *
 * Commands are always sent as an argument vector, never as a shell string, so text typed in the
 * UI (commit messages, branch names, URLs) can never be interpreted as shell syntax.
 */
final class TermuxBridge {
    static final String TERMUX_PKG = "com.termux";
    static final String PERMISSION = "com.termux.permission.RUN_COMMAND";
    static final String HOME = "/data/data/com.termux/files/home";
    static final String PREFIX = "/data/data/com.termux/files/usr";

    private static final String EXIT_MARK = "\n@@SHIPGO_EXIT@@ ";
    private static final int HOLD_BACK = 40;
    private static final int CONNECT_TIMEOUT_MS = 20000;

    private TermuxBridge() {}

    /** One command to run inside Termux. */
    static final class Request {
        final String[] command;
        String workdir = HOME;
        /** Optional data piped to the command's stdin (e.g. a token). Never logged or persisted. */
        transient String stdin;
        int idleTimeoutSec = 600;

        Request(String... command) { this.command = command; }

        Request in(String dir) { this.workdir = dir; return this; }
        Request withStdin(String s) { this.stdin = s; return this; }
    }

    interface Listener {
        /** Called on the main thread with new output. */
        void onOutput(String chunk);
        /** Called on the main thread when the command finished (exit code -1 = connection lost). */
        void onFinished(int exitCode, String fullOutput);
        /** Called on the main thread when the command could not be started at all. */
        void onError(String message);
    }

    static final class Handle {
        private volatile boolean cancelled;
        private volatile ServerSocket server;
        private volatile Socket socket;

        void cancel() {
            cancelled = true;
            try { if (socket != null) socket.close(); } catch (IOException ignored) { }
            try { if (server != null) server.close(); } catch (IOException ignored) { }
        }
    }

    // ------------------------------------------------------------------ status ---

    static boolean isTermuxInstalled(Context c) {
        try {
            c.getPackageManager().getPackageInfo(TERMUX_PKG, 0);
            return true;
        } catch (PackageManager.NameNotFoundException e) {
            return false;
        }
    }

    static boolean hasPermission(Context c) {
        return ContextCompat.checkSelfPermission(c, PERMISSION) == PackageManager.PERMISSION_GRANTED;
    }

    static String[] permissionArray() { return new String[] {PERMISSION}; }

    // --------------------------------------------------------------------- run ---

    static Handle run(Context ctx, final Request req, final Listener l) {
        final Context app = ctx.getApplicationContext();
        final Handler main = new Handler(Looper.getMainLooper());
        final Handle h = new Handle();

        if (!isTermuxInstalled(app)) {
            main.post(() -> l.onError(app.getString(R.string.err_termux_missing)));
            return h;
        }
        if (!hasPermission(app)) {
            main.post(() -> l.onError(app.getString(R.string.err_termux_permission)));
            return h;
        }

        new Thread(() -> {
            ServerSocket server = null;
            try {
                server = new ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"));
                h.server = server;
                final String nonce = randomNonce();
                try {
                    launch(app, server.getLocalPort(), nonce, req);
                } catch (SecurityException se) {
                    postError(main, l, app.getString(R.string.err_termux_permission));
                    return;
                } catch (Exception e) {
                    postError(main, l, app.getString(R.string.err_termux_start) + " " + e.getMessage());
                    return;
                }

                Socket s = acceptWithNonce(server, nonce);
                if (s == null) {
                    if (!h.cancelled) postError(main, l, app.getString(R.string.err_termux_no_connect));
                    return;
                }
                h.socket = s;
                s.setSoTimeout(req.idleTimeoutSec * 1000);

                OutputStream out = s.getOutputStream();
                String payload = req.stdin == null ? ""
                        : Base64.encodeToString(req.stdin.getBytes(StandardCharsets.UTF_8), Base64.NO_WRAP);
                out.write(("OK " + payload + "\n").getBytes(StandardCharsets.US_ASCII));
                out.flush();

                final StringBuilder full = new StringBuilder();
                int emitted = 0;
                Reader r = new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8);
                char[] buf = new char[4096];
                boolean timedOut = false;
                while (true) {
                    int n;
                    try {
                        n = r.read(buf);
                    } catch (SocketTimeoutException ste) {
                        timedOut = true;
                        break;
                    } catch (IOException ioe) {
                        break;
                    }
                    if (n < 0) break;
                    full.append(buf, 0, n);
                    int upTo = full.length() - HOLD_BACK;
                    if (upTo > emitted) {
                        postOutput(main, l, full.substring(emitted, upTo));
                        emitted = upTo;
                    }
                }
                try { s.close(); } catch (IOException ignored) { }

                String all = full.toString();
                int code = -1;
                int at = all.lastIndexOf(EXIT_MARK);
                String body = all;
                if (at >= 0) {
                    body = all.substring(0, at);
                    try {
                        code = Integer.parseInt(all.substring(at + EXIT_MARK.length()).trim());
                    } catch (NumberFormatException ignored) { }
                }
                if (body.length() > emitted) postOutput(main, l, body.substring(emitted));
                if (timedOut) postOutput(main, l, "\n[timed out waiting for output]\n");
                final int fc = code;
                final String fb = body;
                main.post(() -> l.onFinished(fc, fb));
            } catch (IOException e) {
                if (!h.cancelled) postError(main, l, e.getMessage() == null ? "I/O error" : e.getMessage());
            } finally {
                try { if (server != null) server.close(); } catch (IOException ignored) { }
            }
        }, "shipgo-bridge").start();
        return h;
    }

    private static Socket acceptWithNonce(ServerSocket server, String nonce) throws IOException {
        long deadline = System.currentTimeMillis() + CONNECT_TIMEOUT_MS;
        while (true) {
            long left = deadline - System.currentTimeMillis();
            if (left <= 0) return null;
            try {
                server.setSoTimeout((int) left);
                Socket s = server.accept();
                s.setSoTimeout(5000);
                String line = readLine(s.getInputStream(), 128);
                if (nonce.equals(line)) return s;
                s.close(); // wrong caller: ignore and keep waiting
            } catch (SocketTimeoutException e) {
                return null;
            } catch (IOException e) {
                if (server.isClosed()) return null;
            }
        }
    }

    private static String readLine(InputStream in, int max) throws IOException {
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        int c;
        while ((c = in.read()) >= 0 && c != '\n' && b.size() < max) b.write(c);
        return new String(b.toByteArray(), StandardCharsets.US_ASCII).trim();
    }

    private static String randomNonce() {
        byte[] b = new byte[18];
        new SecureRandom().nextBytes(b);
        return Base64.encodeToString(b, Base64.NO_WRAP | Base64.URL_SAFE | Base64.NO_PADDING);
    }

    private static void postOutput(Handler m, Listener l, String s) { m.post(() -> l.onOutput(s)); }
    private static void postError(Handler m, Listener l, String s) { m.post(() -> l.onError(s)); }

    // ------------------------------------------------------------------ launch ---

    /** Starts bridge.sh inside Termux (background, no terminal window). */
    private static void launch(Context app, int port, String nonce, Request req) throws IOException {
        String bridge = Util.readAssetText(app, "termux/bridge.sh");
        // bash -c <bridge> $0=shipgo-bridge $1=port $2=nonce $3=workdir $4...=command
        String[] full = new String[6 + req.command.length];
        full[0] = "-c";
        full[1] = bridge;
        full[2] = "shipgo-bridge";
        full[3] = Integer.toString(port);
        full[4] = nonce;
        full[5] = req.workdir;
        System.arraycopy(req.command, 0, full, 6, req.command.length);
        startService(app, PREFIX + "/bin/bash", full, HOME, true);
    }

    /** Opens a visible Termux session running a bundled script (for interactive steps). */
    static void openSession(Context app, String assetScript) throws IOException {
        String script = Util.readAssetText(app, "termux/" + assetScript);
        startService(app, PREFIX + "/bin/bash", new String[] {"-c", script}, HOME, false);
    }

    /** Brings the Termux app to the foreground. */
    static boolean openTermux(Context c) {
        Intent i = c.getPackageManager().getLaunchIntentForPackage(TERMUX_PKG);
        if (i == null) return false;
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        c.startActivity(i);
        return true;
    }

    private static void startService(Context app, String path, String[] args, String workdir, boolean background) {
        Intent i = new Intent("com.termux.RUN_COMMAND");
        i.setClassName(TERMUX_PKG, "com.termux.app.RunCommandService");
        i.putExtra("com.termux.RUN_COMMAND_PATH", path);
        i.putExtra("com.termux.RUN_COMMAND_ARGUMENTS", args);
        i.putExtra("com.termux.RUN_COMMAND_WORKDIR", workdir);
        i.putExtra("com.termux.RUN_COMMAND_BACKGROUND", background);
        if (!background) i.putExtra("com.termux.RUN_COMMAND_SESSION_ACTION", "0");
        if (Build.VERSION.SDK_INT >= 26) app.startForegroundService(i);
        else app.startService(i);
    }

    // ------------------------------------------------- convenience: shipgo CLI ---

    static Request shipgo(String workdir, String... args) {
        String[] cmd = new String[args.length + 1];
        cmd[0] = "shipgo"; // mapped to ~/.shipgo/bin/shipgo.sh by bridge.sh
        System.arraycopy(args, 0, cmd, 1, args.length);
        return new Request(cmd).in(workdir);
    }

    /** Runs a bundled shell script with positional arguments ($1, $2, ...). */
    static Request script(Context c, String asset, String workdir, String... args) throws IOException {
        String body = Util.readAssetText(c, "termux/" + asset);
        // bash -c <script> $0=<asset name> $1... = args
        String[] full = new String[4 + args.length];
        full[0] = "bash";
        full[1] = "-c";
        full[2] = body;
        full[3] = asset;
        System.arraycopy(args, 0, full, 4, args.length);
        return new Request(full).in(workdir);
    }

    /** Request that installs/updates the bundled shipgo.sh into ~/.shipgo/bin. */
    static Request install(Context c) throws IOException {
        byte[] sh = Util.readAsset(c, "termux/shipgo.sh");
        String b64 = Base64.encodeToString(Util.gzip(sh), Base64.NO_WRAP);
        return script(c, "install.sh", HOME, b64);
    }

    static String projectDir(String name) { return HOME + "/projects/" + name; }
}
