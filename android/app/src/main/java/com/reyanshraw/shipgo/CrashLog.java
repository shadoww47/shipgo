package com.reyanshraw.shipgo;

import android.content.Context;
import android.os.Build;

import java.io.File;
import java.io.FileOutputStream;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Optional, opt-in crash log. It is written to this app's private storage only and is never
 * uploaded. The user can choose to share it manually from Settings.
 */
final class CrashLog {
    private CrashLog() {}

    static File file(Context c) { return new File(c.getFilesDir(), "last-crash.txt"); }

    static void install(final Context app) {
        final Thread.UncaughtExceptionHandler prev = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((t, e) -> {
            try {
                if (new Prefs(app).crashReports()) {
                    StringWriter sw = new StringWriter();
                    e.printStackTrace(new PrintWriter(sw));
                    String text = "ShipGo " + BuildConfig.VERSION_NAME + "\n"
                            + "Android " + Build.VERSION.RELEASE + " (API " + Build.VERSION.SDK_INT + ")\n"
                            + new SimpleDateFormat("yyyy-MM-dd HH:mm:ss Z", Locale.US).format(new Date()) + "\n\n"
                            + sw;
                    try (FileOutputStream out = new FileOutputStream(file(app))) {
                        out.write(text.getBytes(StandardCharsets.UTF_8));
                    }
                }
            } catch (Throwable ignored) {
            }
            if (prev != null) prev.uncaughtException(t, e);
        });
    }
}
