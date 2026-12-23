package com.reyanshraw.shipgo;

import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;

/** Last known repo status, cached for the home-screen widget. Contains no secrets. */
final class WidgetData {
    private WidgetData() {}

    private static SharedPreferences sp(Context c) {
        return c.getApplicationContext().getSharedPreferences("shipgo_widget", Context.MODE_PRIVATE);
    }

    static void save(Context c, String project, String branch, String summary) {
        sp(c).edit().putString("project", project).putString("branch", branch)
                .putString("summary", summary).putLong("time", System.currentTimeMillis()).apply();
        refresh(c);
    }

    static String project(Context c) { return sp(c).getString("project", ""); }
    static String branch(Context c) { return sp(c).getString("branch", ""); }
    static String summary(Context c) { return sp(c).getString("summary", ""); }
    static long time(Context c) { return sp(c).getLong("time", 0); }

    static void clear(Context c) {
        sp(c).edit().clear().apply();
        refresh(c);
    }

    static void refresh(Context c) {
        Context app = c.getApplicationContext();
        AppWidgetManager m = AppWidgetManager.getInstance(app);
        int[] ids = m.getAppWidgetIds(new ComponentName(app, StatusWidget.class));
        if (ids.length > 0) StatusWidget.update(app, m, ids);
    }
}
