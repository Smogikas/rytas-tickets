package lt.smogikas.rytas;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;

/** Home-screen widget: Android calls onUpdate every 30 minutes (and when the widget is added). */
public class WidgetProvider extends AppWidgetProvider {

    @Override
    public void onUpdate(final Context context, AppWidgetManager manager, int[] ids) {
        // show what we have right away, then fetch fresh data in the background
        pushAll(context);
        final PendingResult result = goAsync();
        final Context app = context.getApplicationContext();
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    Data.refresh(app);
                    pushAll(app);
                } finally {
                    result.finish();
                }
            }
        }).start();
    }

    /** Redraw every placed widget from the saved data. */
    static void pushAll(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        int[] ids = m.getAppWidgetIds(new ComponentName(c, WidgetProvider.class));
        if (ids.length == 0) return;
        m.updateAppWidget(ids, Render.build(c, Data.cached(c), Data.updateAvailable(c)));
    }
}
