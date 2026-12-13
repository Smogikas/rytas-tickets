package lt.smogikas.rytas;

import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.os.Build;
import android.util.Log;

/**
 * Refreshes the widgets every 30 minutes while the app is closed. Android's own widget timer
 * (updatePeriodMillis) is often held back or gets no internet in the background; a job with a
 * network condition is run by the system when the phone allows it, and again after a restart.
 */
public class RefreshJob extends JobService {
    static final String TAG = "RytasWidget";
    private static final int ID = 1;
    private static final long EVERY = 30L * 60 * 1000;

    @Override
    public boolean onStartJob(final JobParameters params) {
        final Context app = getApplicationContext();
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    Data.refresh(app);
                    WidgetProvider.pushAll(app);
                    Log.i(TAG, "refresh job done");
                } catch (Throwable t) {
                    Log.w(TAG, "refresh job failed", t);
                } finally {
                    jobFinished(params, false);
                }
            }
        }).start();
        return true;   // working in the thread above
    }

    @Override
    public boolean onStopJob(JobParameters params) {
        return true;   // stopped by the system (e.g. lost network): try again later
    }

    /** Make sure the job is scheduled while any widget is placed; cancel it when none is.
     *  Never throws: a phone that refuses the job keeps the widget's own 30-minute timer. */
    static void schedule(Context c) {
        try {
            scheduleOrThrow(c);
        } catch (Throwable t) {
            Log.w(TAG, "refresh job not scheduled", t);
        }
    }

    private static void scheduleOrThrow(Context c) {
        JobScheduler js = (JobScheduler) c.getSystemService(Context.JOB_SCHEDULER_SERVICE);
        if (js == null) return;
        if (!anyWidget(c)) {
            js.cancel(ID);
            return;
        }
        for (JobInfo j : js.getAllPendingJobs()) if (j.getId() == ID) return;   // already scheduled
        JobInfo.Builder b = new JobInfo.Builder(ID, new ComponentName(c, RefreshJob.class))
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .setPersisted(true);                                            // survives a restart
        if (Build.VERSION.SDK_INT >= 24) b.setPeriodic(EVERY, 10L * 60 * 1000);
        else b.setPeriodic(EVERY);
        int r = js.schedule(b.build());
        Log.i(TAG, "refresh job scheduled: " + (r == JobScheduler.RESULT_SUCCESS));
    }

    private static boolean anyWidget(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        return m.getAppWidgetIds(new ComponentName(c, WidgetProvider.class)).length > 0
                || m.getAppWidgetIds(new ComponentName(c, ArenaWidgetProvider.class)).length > 0;
    }
}
