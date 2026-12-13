package lt.smogikas.rytas;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ResolveInfo;
import android.os.Bundle;

import org.json.JSONObject;

/** The small widget: Android calls onUpdate every 30 minutes (and when it is added). */
public class WidgetProvider extends AppWidgetProvider {
    /** Below this height (dp) the breakdown line is hidden: number and bar only. */
    private static final int LEGEND_MIN_HEIGHT = 170;

    @Override
    public void onUpdate(final Context context, AppWidgetManager manager, int[] ids) {
        // show what we have right away, then fetch fresh data in the background
        pushAll(context);
        RefreshJob.schedule(context);
        final PendingResult result = goAsync();
        final Context app = context.getApplicationContext();
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    Data.refresh(app);
                    pushAll(app);
                } catch (Throwable t) {
                    android.util.Log.w(RefreshJob.TAG, "refresh failed", t);
                } finally {
                    result.finish();
                }
            }
        }).start();
    }

    @Override
    public void onAppWidgetOptionsChanged(Context context, AppWidgetManager manager, int id, Bundle options) {
        pushAll(context);   // resized: with or without the breakdown line
    }

    /** Redraw every placed widget (both kinds) from the saved data. */
    static void pushAll(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        JSONObject data = Data.cached(c);
        boolean update = Data.updateAvailable(c);
        for (int id : m.getAppWidgetIds(new ComponentName(c, WidgetProvider.class))) {
            int h = m.getAppWidgetOptions(id).getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0);
            m.updateAppWidget(id, Render.build(c, data, update, h > 0 && h < LEGEND_MIN_HEIGHT));
        }
        int[] big = m.getAppWidgetIds(new ComponentName(c, ArenaWidgetProvider.class));
        if (big.length > 0) {
            grantToHomeScreen(c);
            m.updateAppWidget(big, Render.buildArena(c, data, update));
        }
    }

    /** The home screen reads the arena pictures from our MapFiles provider. */
    private static void grantToHomeScreen(Context c) {
        try {
            ResolveInfo home = c.getPackageManager().resolveActivity(
                    new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0);
            if (home == null || home.activityInfo == null) return;
            long v = Data.mapVersion(c);
            for (String f : MapDraw.FILES)
                c.grantUriPermission(home.activityInfo.packageName, MapFiles.uri(f, v),
                        Intent.FLAG_GRANT_READ_URI_PERMISSION);
        } catch (Exception ignored) {
        }
    }

    @Override
    public void onDisabled(Context context) {
        RefreshJob.schedule(context);   // the last widget of this kind is gone: cancels the job if none is left
    }
}
