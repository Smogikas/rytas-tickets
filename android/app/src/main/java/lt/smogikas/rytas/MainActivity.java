package lt.smogikas.rytas;

import android.app.Activity;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Intent;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** The app's only screen: what the widget is, a live preview, "add to home screen", updates. */
public class MainActivity extends Activity {
    private FrameLayout preview, previewBig;
    private LinearLayout updateBox;
    private TextView seatsBtn, fillBtn;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        int p = dp(20);
        col.setPadding(p, dp(28), p, p);
        scroll.addView(col);

        TextView title = text(getString(R.string.app_name), 26, R.color.ink);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        col.addView(title);
        TextView intro = text(getString(R.string.intro), 14, R.color.muted);
        intro.setPadding(0, dp(6), 0, dp(18));
        col.addView(intro);

        preview = new FrameLayout(this);
        col.addView(preview, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(190)));

        updateBox = new LinearLayout(this);
        updateBox.setOrientation(LinearLayout.VERTICAL);
        updateBox.setPadding(0, dp(18), 0, 0);
        updateBox.addView(text(getString(R.string.update_text), 14, R.color.ink));
        updateBox.addView(button(getString(R.string.update_btn), true, new View.OnClickListener() {
            @Override public void onClick(View v) { browse(Data.APK); }
        }));
        updateBox.setVisibility(View.GONE);
        col.addView(updateBox);

        final AppWidgetManager m = AppWidgetManager.getInstance(this);
        if (Build.VERSION.SDK_INT >= 26 && m.isRequestPinAppWidgetSupported()) {
            col.addView(button(getString(R.string.add_widget), true, new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (Build.VERSION.SDK_INT >= 26)
                        m.requestPinAppWidget(new ComponentName(MainActivity.this, WidgetProvider.class), null, null);
                }
            }));
        }
        TextView modeLbl = text(getString(R.string.arena_mode), 14, R.color.muted);
        modeLbl.setPadding(0, dp(24), 0, 0);
        col.addView(modeLbl);
        LinearLayout modes = new LinearLayout(this);
        modes.setOrientation(LinearLayout.HORIZONTAL);
        seatsBtn = button(getString(R.string.mode_seats), false, new View.OnClickListener() {
            @Override public void onClick(View v) { setMode(true); }
        });
        fillBtn = button(getString(R.string.mode_fill), false, new View.OnClickListener() {
            @Override public void onClick(View v) { setMode(false); }
        });
        for (TextView b : new TextView[]{seatsBtn, fillBtn}) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1);
            lp.topMargin = dp(8);
            lp.rightMargin = b == seatsBtn ? dp(6) : 0;
            lp.leftMargin = b == fillBtn ? dp(6) : 0;
            modes.addView(b, lp);
        }
        col.addView(modes);
        markMode();

        previewBig = new FrameLayout(this);
        LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(380));
        bl.topMargin = dp(12);
        col.addView(previewBig, bl);
        if (Build.VERSION.SDK_INT >= 26 && m.isRequestPinAppWidgetSupported()) {
            col.addView(button(getString(R.string.add_arena), true, new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (Build.VERSION.SDK_INT >= 26)
                        m.requestPinAppWidget(new ComponentName(MainActivity.this, ArenaWidgetProvider.class), null, null);
                }
            }));
        }
        TextView how = text(getString(R.string.how_to_add), 13, R.color.muted);
        how.setPadding(0, dp(10), 0, 0);
        col.addView(how);
        col.addView(button(getString(R.string.open_page), false, new View.OnClickListener() {
            @Override public void onClick(View v) { browse(Data.PAGE); }
        }));
        TextView ver = text(getString(R.string.version, Data.myVersionName(this)), 12, R.color.muted);
        ver.setPadding(0, dp(18), 0, 0);
        col.addView(ver);

        setContentView(scroll);
        show();
    }

    @Override
    protected void onResume() {
        super.onResume();
        RefreshJob.schedule(this);
        new Thread(new Runnable() {
            @Override public void run() {
                try { Data.refresh(getApplicationContext()); } catch (Throwable t) { android.util.Log.w(RefreshJob.TAG, "refresh failed", t); }
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        if (!isFinishing()) show();
                        WidgetProvider.pushAll(getApplicationContext());
                    }
                });
            }
        }).start();
    }

    /** Preview = the real widget views, drawn from the saved data. */
    private void show() {
        boolean update = Data.updateAvailable(this);
        preview.removeAllViews();
        View w = Render.build(this, Data.cached(this), update, false).apply(this, preview);
        preview.addView(w, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        previewBig.removeAllViews();
        previewBig.addView(Render.buildArena(this, Data.cached(this), update).apply(this, previewBig),
                new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        updateBox.setVisibility(update ? View.VISIBLE : View.GONE);
    }

    private void markMode() {
        boolean on = Data.seatsMode(this);
        style(seatsBtn, on);
        style(fillBtn, !on);
    }

    private void style(TextView b, boolean selected) {
        b.setBackgroundResource(selected ? R.drawable.button_bg : R.drawable.button2_bg);
        b.setTextColor(getResources().getColor(selected ? R.color.accent_ink : R.color.ink));
    }

    /** Switch the big widget between seat dots and % taken, redraw it and the preview. */
    private void setMode(final boolean seats) {
        if (seats == Data.seatsMode(this)) return;
        final android.content.Context app = getApplicationContext();
        new Thread(new Runnable() {
            @Override public void run() {
                Data.setSeatsMode(app, seats);
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        if (!isFinishing()) { markMode(); show(); }
                        WidgetProvider.pushAll(app);
                    }
                });
            }
        }).start();
        // the selection shows at once
        style(seatsBtn, seats);
        style(fillBtn, !seats);
    }

    private void browse(String url) {
        try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))); } catch (Exception ignored) { }
    }

    private TextView text(String s, float sp, int color) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(getResources().getColor(color));
        t.setLineSpacing(0, 1.15f);
        return t;
    }

    private TextView button(String s, boolean primary, View.OnClickListener l) {
        TextView b = text(s, 15, primary ? R.color.accent_ink : R.color.ink);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setGravity(Gravity.CENTER);
        b.setBackgroundResource(primary ? R.drawable.button_bg : R.drawable.button2_bg);
        b.setPadding(dp(14), dp(13), dp(14), dp(13));
        b.setClickable(true);
        b.setOnClickListener(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(14);
        b.setLayoutParams(lp);
        return b;
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
