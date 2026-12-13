package lt.smogikas.rytas;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;

/** The big widget (arena plan); data and refresh are shared with the small one. */
public class ArenaWidgetProvider extends AppWidgetProvider {
    @Override
    public void onUpdate(final Context context, AppWidgetManager manager, int[] ids) {
        WidgetProvider.pushAll(context);
        RefreshJob.schedule(context);
        final PendingResult result = goAsync();
        final Context app = context.getApplicationContext();
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    Data.refresh(app);
                    WidgetProvider.pushAll(app);
                } catch (Throwable t) {
                    android.util.Log.w(RefreshJob.TAG, "refresh failed", t);
                } finally {
                    result.finish();
                }
            }
        }).start();
    }

    @Override
    public void onDisabled(Context context) {
        RefreshJob.schedule(context);   // the last widget of this kind is gone: cancels the job if none is left
    }
}
