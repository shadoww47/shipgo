package com.reyanshraw.shipgo;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.content.Intent;
import android.text.format.DateUtils;
import android.widget.RemoteViews;

/** Home-screen widget: shows the status the app last saw and opens the app or the push wizard. */
public class StatusWidget extends AppWidgetProvider {
    @Override
    public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        update(c, m, ids);
    }

    static void update(Context c, AppWidgetManager m, int[] ids) {
        for (int id : ids) {
            RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_status);
            String project = WidgetData.project(c);
            v.setTextViewText(R.id.w_project, project.isEmpty() ? c.getString(R.string.app_name) : project);
            String branch = WidgetData.branch(c);
            v.setTextViewText(R.id.w_branch, branch.isEmpty() ? c.getString(R.string.widget_empty) : branch);
            String summary = WidgetData.summary(c);
            long t = WidgetData.time(c);
            String when = t == 0 ? "" : DateUtils.getRelativeTimeSpanString(t, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS).toString();
            v.setTextViewText(R.id.w_summary, summary.isEmpty() ? "" : summary + (when.isEmpty() ? "" : "\n" + when));

            int flags = PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT;
            v.setOnClickPendingIntent(R.id.w_root, PendingIntent.getActivity(c, 1, new Intent(c, MainActivity.class), flags));
            v.setOnClickPendingIntent(R.id.w_push, PendingIntent.getActivity(c, 2, new Intent(c, PushActivity.class), flags));
            m.updateAppWidget(id, v);
        }
    }
}
