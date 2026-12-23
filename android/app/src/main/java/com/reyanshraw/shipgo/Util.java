package com.reyanshraw.shipgo;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.widget.Toast;

import androidx.browser.customtabs.CustomTabsIntent;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;
import java.util.zip.GZIPOutputStream;

/** Small helpers shared across the app. */
final class Util {
    private static final Pattern ANSI = Pattern.compile("\u001B\\[[0-9;?]*[ -/]*[@-~]");
    private static final Pattern BAD_NAME = Pattern.compile("[^A-Za-z0-9._-]+");

    private Util() {}

    static String stripAnsi(String s) {
        return s == null ? "" : ANSI.matcher(s).replaceAll("");
    }

    /** Folder-safe project name: letters, digits, dot, dash, underscore. Never empty, never starts with . or -. */
    static String sanitizeName(String raw) {
        String s = raw == null ? "" : raw.trim();
        if (s.toLowerCase().endsWith(".zip")) s = s.substring(0, s.length() - 4);
        s = BAD_NAME.matcher(s).replaceAll("-");
        while (s.startsWith(".") || s.startsWith("-")) s = s.substring(1);
        if (s.length() > 60) s = s.substring(0, 60);
        return s.isEmpty() ? "project" : s;
    }

    static boolean isSafeBranch(String s) {
        return s != null && s.matches("[A-Za-z0-9._/-]+") && !s.startsWith("-") && !s.contains("..") && !s.endsWith("/") && !s.endsWith(".lock");
    }

    /** Relative path inside a project: no leading slash or dash, no "..", no control characters. */
    static boolean isSafeRelPath(String s) {
        return s != null && !s.isEmpty() && s.length() < 200 && !s.startsWith("/") && !s.startsWith("-")
                && !s.contains("..") && !s.contains("\\") && s.matches("[A-Za-z0-9._ /-]+")
                && !s.equals(".git") && !s.startsWith(".git/") && !s.contains("/.git/") && !s.endsWith("/");
    }

    static boolean isSafeRemoteUrl(String u) {
        if (u == null) return false;
        return u.matches("https://[A-Za-z0-9._~:/?#\\[\\]@!$&'()*+,;=%-]+")
                || u.matches("git@[A-Za-z0-9.-]+:[A-Za-z0-9._/~-]+");
    }

    static void toast(Context c, String msg) {
        Toast.makeText(c, msg, Toast.LENGTH_LONG).show();
    }

    static void copy(Context c, String label, String text) {
        ClipboardManager cm = (ClipboardManager) c.getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null) cm.setPrimaryClip(ClipData.newPlainText(label, text));
    }

    static void openUrl(Context c, String url) {
        Uri uri = Uri.parse(url);
        try {
            new CustomTabsIntent.Builder().build().launchUrl(c, uri);
        } catch (Exception e) {
            try {
                Intent i = new Intent(Intent.ACTION_VIEW, uri);
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                c.startActivity(i);
            } catch (Exception ignored) {
                toast(c, url);
            }
        }
    }

    static byte[] readAsset(Context c, String path) throws IOException {
        try (InputStream in = c.getAssets().open(path)) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            return out.toByteArray();
        }
    }

    static String readAssetText(Context c, String path) throws IOException {
        return new String(readAsset(c, path), StandardCharsets.UTF_8);
    }

    static byte[] gzip(byte[] data) throws IOException {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        try (GZIPOutputStream gz = new GZIPOutputStream(bos)) {
            gz.write(data);
        }
        return bos.toByteArray();
    }
}
