package com.reyanshraw.shipgo;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;

/** Optional "job finished" notifications. Only shown when the app is in the background and the user opted in. */
final class Notifier {
    private static final String CHANNEL = "shipgo_jobs";
    private static int nextId = 100;

    private Notifier() {}

    static boolean canPost(Context c) {
        if (Build.VERSION.SDK_INT >= 33) {
            return c.checkSelfPermission("android.permission.POST_NOTIFICATIONS") == PackageManager.PERMISSION_GRANTED;
        }
        return true;
    }

    static void jobFinished(Context c, String title, int exitCode) {
        if (ShipGoApp.isForeground() || !new Prefs(c).notifyJobs() || !canPost(c)) return;
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(new NotificationChannel(CHANNEL,
                    c.getString(R.string.notif_channel), NotificationManager.IMPORTANCE_DEFAULT));
        }
        PendingIntent pi = PendingIntent.getActivity(c, 0, new Intent(c, MainActivity.class),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        // Never include command output: it could contain file names or repository details.
        String text = exitCode == 0 ? c.getString(R.string.notif_ok) : c.getString(R.string.notif_fail, exitCode);
        android.app.Notification n = new NotificationCompat.Builder(c, CHANNEL)
                .setSmallIcon(R.drawable.ic_notif)
                .setContentTitle(title)
                .setContentText(text)
                .setContentIntent(pi)
                .setAutoCancel(true)
                .build();
        try {
            NotificationManagerCompat.from(c).notify(nextId++, n);
        } catch (SecurityException ignored) {
        }
    }
}
