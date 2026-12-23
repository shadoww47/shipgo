package com.reyanshraw.shipgo;

import android.content.Context;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.util.Base64;

import androidx.browser.customtabs.CustomTabsIntent;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;

/**
 * GitHub sign-in: device flow, web (authorization code + PKCE), and personal access tokens.
 * A successful login always ends in {@link #finishLogin}: the token is validated, stored encrypted
 * and handed to the GitHub CLI inside Termux through stdin (never on a command line).
 */
final class GitHubAuth {
    static final String SCOPES = "repo read:org workflow";
    static final String REDIRECT = "shipgo://oauth/callback";

    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private GitHubAuth() {}

    interface Callback {
        void onProgress(String message);
        void onDone(String login);
        void onError(String message);
    }

    interface DeviceListener {
        /** Show this code to the user and send them to the verification page. */
        void onCode(String userCode, String verificationUri);
    }

    /** Handle to stop polling. */
    static final class Cancel { volatile boolean cancelled; }

    // ---------------------------------------------------------------- device flow ---

    static Cancel startDeviceFlow(final Context c, final DeviceListener dl, final Callback cb) {
        final Cancel cancel = new Cancel();
        final String clientId = new Prefs(c).clientId();
        if (clientId.isEmpty()) {
            cb.onError(c.getString(R.string.err_no_client_id));
            return cancel;
        }
        new Thread(() -> {
            try {
                JSONObject r = postForm("https://github.com/login/device/code",
                        "client_id=" + enc(clientId) + "&scope=" + enc(SCOPES));
                if (r.has("error")) {
                    postError(cb, describe(c, r));
                    return;
                }
                final String deviceCode = r.getString("device_code");
                final String userCode = r.getString("user_code");
                final String uri = r.getString("verification_uri");
                int interval = Math.max(5, r.optInt("interval", 5));
                long deadline = System.currentTimeMillis() + r.optInt("expires_in", 900) * 1000L;
                MAIN.post(() -> dl.onCode(userCode, uri));

                while (!cancel.cancelled && System.currentTimeMillis() < deadline) {
                    Thread.sleep(interval * 1000L);
                    if (cancel.cancelled) return;
                    JSONObject t = postForm("https://github.com/login/oauth/access_token",
                            "client_id=" + enc(clientId) + "&device_code=" + enc(deviceCode)
                                    + "&grant_type=" + enc("urn:ietf:params:oauth:grant-type:device_code"));
                    String err = t.optString("error", "");
                    if (err.isEmpty() && t.has("access_token")) {
                        finishLogin(c, t.getString("access_token"), "device", cb);
                        return;
                    }
                    if ("authorization_pending".equals(err)) continue;
                    if ("slow_down".equals(err)) { interval += 5; continue; }
                    if ("expired_token".equals(err)) { postError(cb, c.getString(R.string.err_code_expired)); return; }
                    if ("access_denied".equals(err)) { postError(cb, c.getString(R.string.err_denied)); return; }
                    postError(cb, describe(c, t));
                    return;
                }
                if (!cancel.cancelled) postError(cb, c.getString(R.string.err_code_expired));
            } catch (Exception e) {
                postError(cb, c.getString(R.string.err_network) + " " + e.getMessage());
            }
        }, "shipgo-device-flow").start();
        return cancel;
    }

    // ------------------------------------------------------------------- web flow ---

    private static volatile String pendingState;
    private static volatile String pendingVerifier;

    /** Opens github.com/login/oauth/authorize in a Custom Tab. The result arrives in OAuthRedirectActivity. */
    static boolean startWebFlow(Context c) {
        String clientId = new Prefs(c).clientId();
        if (clientId.isEmpty()) return false;
        SecureRandom rnd = new SecureRandom();
        byte[] v = new byte[48];
        rnd.nextBytes(v);
        pendingVerifier = Base64.encodeToString(v, Base64.NO_WRAP | Base64.URL_SAFE | Base64.NO_PADDING);
        byte[] s = new byte[16];
        rnd.nextBytes(s);
        pendingState = Base64.encodeToString(s, Base64.NO_WRAP | Base64.URL_SAFE | Base64.NO_PADDING);
        String challenge;
        try {
            byte[] d = MessageDigest.getInstance("SHA-256").digest(pendingVerifier.getBytes(StandardCharsets.US_ASCII));
            challenge = Base64.encodeToString(d, Base64.NO_WRAP | Base64.URL_SAFE | Base64.NO_PADDING);
        } catch (Exception e) {
            return false;
        }
        Uri uri = Uri.parse("https://github.com/login/oauth/authorize").buildUpon()
                .appendQueryParameter("client_id", clientId)
                .appendQueryParameter("redirect_uri", REDIRECT)
                .appendQueryParameter("scope", SCOPES)
                .appendQueryParameter("state", pendingState)
                .appendQueryParameter("code_challenge", challenge)
                .appendQueryParameter("code_challenge_method", "S256")
                .build();
        new CustomTabsIntent.Builder().build().launchUrl(c, uri);
        return true;
    }

    /** Completes the web flow from the redirect. Returns false if the redirect is not ours. */
    static boolean handleRedirect(final Context c, Uri data, final Callback cb) {
        if (data == null || !"shipgo".equals(data.getScheme())) return false;
        String error = data.getQueryParameter("error");
        if (error != null) {
            cb.onError(c.getString(R.string.err_denied));
            return true;
        }
        String code = data.getQueryParameter("code");
        String state = data.getQueryParameter("state");
        final String verifier = pendingVerifier;
        if (code == null || state == null || pendingState == null || !pendingState.equals(state) || verifier == null) {
            cb.onError(c.getString(R.string.err_state));
            return true;
        }
        pendingState = null;
        pendingVerifier = null;
        final String fcode = code;
        final String clientId = new Prefs(c).clientId();
        final String secret = new SecureStore(c).get(SecureStore.CLIENT_SECRET);
        new Thread(() -> {
            try {
                StringBuilder body = new StringBuilder()
                        .append("client_id=").append(enc(clientId))
                        .append("&code=").append(enc(fcode))
                        .append("&redirect_uri=").append(enc(REDIRECT))
                        .append("&code_verifier=").append(enc(verifier));
                if (secret != null && !secret.isEmpty()) body.append("&client_secret=").append(enc(secret));
                JSONObject t = postForm("https://github.com/login/oauth/access_token", body.toString());
                if (t.has("access_token")) {
                    finishLogin(c, t.getString("access_token"), "oauth", cb);
                } else {
                    postError(cb, describe(c, t));
                }
            } catch (Exception e) {
                postError(cb, c.getString(R.string.err_network) + " " + e.getMessage());
            }
        }, "shipgo-web-flow").start();
        return true;
    }

    // ------------------------------------------------------------ personal token ---

    static void loginWithToken(final Context c, final String token, final Callback cb) {
        new Thread(() -> finishLogin(c, token.trim(), "pat", cb), "shipgo-pat").start();
    }

    // ------------------------------------------------------------------- finish ---

    /** Runs on a worker thread. Validates the token, stores it encrypted, logs gh in inside Termux. */
    private static void finishLogin(final Context c, final String token, final String method, final Callback cb) {
        try {
            MAIN.post(() -> cb.onProgress(c.getString(R.string.progress_verifying)));
            JSONObject me = getJson("https://api.github.com/user", token);
            final String login = me.optString("login", "");
            if (login.isEmpty()) {
                postError(cb, c.getString(R.string.err_bad_token));
                return;
            }
            if (!new SecureStore(c).put(SecureStore.TOKEN, token)) {
                postError(cb, c.getString(R.string.err_keystore));
                return;
            }
            new Prefs(c).setAccount(login, method);
            MAIN.post(() -> cb.onProgress(c.getString(R.string.progress_sync_termux)));
            // Hand the token to gh in Termux via stdin. Failure is not fatal: the app login still works.
            MAIN.post(() -> syncToTermux(c, token, new TermuxBridge.Listener() {
                @Override public void onOutput(String chunk) { }
                @Override public void onFinished(int exitCode, String fullOutput) {
                    if (exitCode == 0) cb.onDone(login);
                    else cb.onError(c.getString(R.string.err_termux_login) + "\n" + Util.stripAnsi(fullOutput).trim());
                }
                @Override public void onError(String message) {
                    cb.onError(message + "\n" + c.getString(R.string.err_termux_login_later));
                }
            }));
        } catch (Exception e) {
            postError(cb, c.getString(R.string.err_bad_token) + " (" + e.getMessage() + ")");
        }
    }

    static void syncToTermux(Context c, String token, TermuxBridge.Listener l) {
        try {
            TermuxBridge.Request r = TermuxBridge.script(c, "login-token.sh", TermuxBridge.HOME).withStdin(token);
            TermuxBridge.run(c, r, l);
        } catch (Exception e) {
            l.onError(String.valueOf(e.getMessage()));
        }
    }

    static void logout(Context c, TermuxBridge.Listener l) {
        new SecureStore(c).remove(SecureStore.TOKEN);
        new Prefs(c).clearAccount();
        try {
            TermuxBridge.run(c, TermuxBridge.script(c, "logout.sh", TermuxBridge.HOME), l);
        } catch (Exception e) {
            l.onError(String.valueOf(e.getMessage()));
        }
    }

    // --------------------------------------------------------------------- http ---

    private static JSONObject postForm(String url, String body) throws Exception {
        HttpURLConnection h = (HttpURLConnection) new URL(url).openConnection();
        try {
            h.setRequestMethod("POST");
            h.setConnectTimeout(15000);
            h.setReadTimeout(20000);
            h.setDoOutput(true);
            h.setRequestProperty("Accept", "application/json");
            h.setRequestProperty("Content-Type", "application/x-www-form-urlencoded");
            h.setRequestProperty("User-Agent", "ShipGo-Android/" + BuildConfig.VERSION_NAME);
            try (OutputStream o = h.getOutputStream()) {
                o.write(body.getBytes(StandardCharsets.UTF_8));
            }
            return new JSONObject(readBody(h));
        } finally {
            h.disconnect();
        }
    }

    private static JSONObject getJson(String url, String token) throws Exception {
        HttpURLConnection h = (HttpURLConnection) new URL(url).openConnection();
        try {
            h.setConnectTimeout(15000);
            h.setReadTimeout(20000);
            h.setRequestProperty("Accept", "application/vnd.github+json");
            h.setRequestProperty("Authorization", "Bearer " + token);
            h.setRequestProperty("User-Agent", "ShipGo-Android/" + BuildConfig.VERSION_NAME);
            return new JSONObject(readBody(h));
        } finally {
            h.disconnect();
        }
    }

    private static String readBody(HttpURLConnection h) throws Exception {
        int code = h.getResponseCode();
        InputStream in = code >= 400 ? h.getErrorStream() : h.getInputStream();
        if (in == null) return "{}";
        try (BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = r.readLine()) != null) sb.append(line);
            return sb.length() == 0 ? "{}" : sb.toString();
        }
    }

    private static String describe(Context c, JSONObject o) {
        String d = o.optString("error_description", o.optString("message", o.optString("error", "")));
        return d.isEmpty() ? c.getString(R.string.err_unknown) : d;
    }

    private static String enc(String s) throws Exception { return URLEncoder.encode(s, "UTF-8"); }

    private static void postError(final Callback cb, final String m) { MAIN.post(() -> cb.onError(m)); }
}
