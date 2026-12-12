package lt.smogikas.rytas;

import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.res.Resources;
import android.net.Uri;
import android.os.Build;
import android.view.View;
import android.widget.RemoteViews;

import org.json.JSONObject;

import java.text.NumberFormat;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

/** Builds the widget's views from widget.json (the same numbers as the page's game card). */
final class Render {
    private static final TimeZone VILNIUS = TimeZone.getTimeZone("Europe/Vilnius");
    private static final TimeZone UTC = TimeZone.getTimeZone("UTC");
    private static final int SEGMENTS = 40;
    private static final int[] SEG_IDS = new int[SEGMENTS];
    static {
        for (int i = 0; i < SEGMENTS; i++) SEG_IDS[i] = idOf("s" + i);
    }

    private Render() {}

    private static int idOf(String name) {
        try { return R.id.class.getField(name).getInt(null); } catch (Exception e) { return 0; }
    }

    /** The small widget; compact = too low for the breakdown line. */
    static RemoteViews build(Context c, JSONObject data, boolean update, boolean compact) {
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget);
        JSONObject g = common(c, v, data, update);
        v.setViewVisibility(R.id.legend, compact || g == null ? View.GONE : View.VISIBLE);
        if (g == null) {
            bar(v, 0, 0, 0, 1);
            return v;
        }
        NumberFormat nf = numbers(c);
        long season = g.optLong("season"), fans = g.optLong("fans"), singles = g.optLong("singles");
        long seats = g.optLong("seats", season + singles + g.optLong("available"));
        bar(v, season, fans, singles, Math.max(1, seats + fans));   // like the page: seats + B Tribūna
        Resources r = c.getResources();
        v.setTextViewText(R.id.t_season, r.getString(R.string.l_season) + " " + nf.format(season));
        v.setTextViewText(R.id.t_single, r.getString(R.string.l_single) + " " + nf.format(singles));
        v.setTextViewText(R.id.t_fan, r.getString(R.string.l_fan) + " " + nf.format(fans));
        v.setTextViewText(R.id.t_free, r.getString(R.string.l_free) + " " + nf.format(g.optLong("available")));
        v.setViewVisibility(R.id.c_fan, fans > 0 ? View.VISIBLE : View.GONE);
        return v;
    }

    /** The big widget: the arena plan coloured by how full each section is. */
    static RemoteViews buildArena(Context c, JSONObject data, boolean update) {
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_arena);
        JSONObject g = common(c, v, data, update);
        long mv = Data.mapVersion(c);
        if (mv > 0 && g != null) {
            v.setImageViewUri(R.id.map_light, MapFiles.uri(MapDraw.FILES[0], mv));
            v.setImageViewUri(R.id.map_dark, MapFiles.uri(MapDraw.FILES[1], mv));
        }
        boolean fans = g != null && g.optLong("fans") > 0, seats = Data.seatsMode(c);
        v.setViewVisibility(R.id.legend_seats, seats ? View.VISIBLE : View.GONE);
        v.setViewVisibility(R.id.legend_fill, seats ? View.GONE : View.VISIBLE);
        v.setViewVisibility(R.id.fan_dot, fans ? View.VISIBLE : View.GONE);
        v.setViewVisibility(R.id.fan_lbl, fans ? View.VISIBLE : View.GONE);
        v.setViewVisibility(R.id.ls_fdot, fans ? View.VISIBLE : View.GONE);
        v.setViewVisibility(R.id.ls_f, fans ? View.VISIBLE : View.GONE);
        return v;
    }

    private static NumberFormat numbers(Context c) {
        return NumberFormat.getIntegerInstance(lithuanian(c) ? new Locale("lt", "LT") : Locale.UK);
    }

    /** Header, number and footer, the same in both widgets; returns the game or null. */
    private static JSONObject common(Context c, RemoteViews v, JSONObject data, boolean update) {
        Resources r = c.getResources();
        v.setOnClickPendingIntent(R.id.root, open(c, Data.PAGE, 0));
        v.setViewVisibility(R.id.update, update ? View.VISIBLE : View.GONE);
        if (update) v.setOnClickPendingIntent(R.id.update, open(c, Data.APK, 1));

        JSONObject g = data == null ? null : data.optJSONObject("game");
        if (g == null) {
            v.setTextViewText(R.id.comp, "");
            v.setViewVisibility(R.id.comp, View.GONE);
            v.setTextViewText(R.id.opp, r.getString(data == null ? R.string.loading : R.string.no_game));
            v.setTextViewText(R.id.when, "");
            v.setTextViewText(R.id.num, "–");
            v.setTextViewText(R.id.today, "");
            v.setTextViewText(R.id.upd, data == null ? "" : updatedText(c, data.optString("updated")));
            return null;
        }
        NumberFormat nf = numbers(c);
        v.setViewVisibility(R.id.comp, View.VISIBLE);
        v.setTextViewText(R.id.comp, g.optString("comp"));
        v.setTextViewText(R.id.opp, g.optString("opp"));
        v.setTextViewText(R.id.when, whenText(c, g.optString("start")));
        v.setTextViewText(R.id.num, nf.format(g.optLong("expected")));
        // "Šiandien +12 · Vakar +40" only while the data is from today
        boolean fresh = localDay(new Date()).equals(g.optString("day"));
        v.setTextViewText(R.id.today, fresh
                ? r.getString(R.string.sold_today, nf.format(g.optLong("today")), nf.format(g.optLong("yesterday")))
                : "");
        v.setTextViewText(R.id.upd, updatedText(c, data.optString("updated")));
        return g;
    }

    /** The page's bar: season tickets | B Tribūna | singles | free, in 40 segments. */
    private static void bar(RemoteViews v, long season, long fans, long singles, long total) {
        long[] ends = {season, season + fans, season + fans + singles};
        String[] names = {"season", "fan", "single", "free"};
        for (int i = 0; i < SEGMENTS; i++) {
            double mid = (i + 0.5) * total / SEGMENTS;   // a segment takes the colour of its middle
            int k = 0;
            while (k < 3 && mid >= ends[k]) k++;
            String end = i == 0 ? "_l" : i == SEGMENTS - 1 ? "_r" : "";
            v.setImageViewResource(SEG_IDS[i], drawable("seg_" + names[k] + end));
        }
    }

    private static int drawable(String name) {
        try { return R.drawable.class.getField(name).getInt(null); } catch (Exception e) { return 0; }
    }

    static PendingIntent open(Context c, String url, int code) {
        Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= 23) flags |= PendingIntent.FLAG_IMMUTABLE;
        return PendingIntent.getActivity(c, code, i, flags);
    }

    static boolean lithuanian(Context c) {
        return "lt".equals(c.getResources().getConfiguration().locale.getLanguage());
    }

    /** "12-12, št 19:10 · šiandien" */
    private static String whenText(Context c, String iso) {
        Date d = parse(iso);
        if (d == null) return "";
        Calendar k = Calendar.getInstance(VILNIUS);
        k.setTime(d);
        String wd = c.getResources().getStringArray(R.array.weekdays)[k.get(Calendar.DAY_OF_WEEK) - 1];
        String s = String.format(Locale.ROOT, "%02d-%02d, %s %02d:%02d", k.get(Calendar.MONTH) + 1,
                k.get(Calendar.DAY_OF_MONTH), wd, k.get(Calendar.HOUR_OF_DAY), k.get(Calendar.MINUTE));
        long days = dayNumber(d) - dayNumber(new Date());
        Resources r = c.getResources();
        String rel = days <= 0 ? r.getString(R.string.today) : days == 1 ? r.getString(R.string.tomorrow)
                : r.getString(R.string.in_days, days);
        return s + " · " + rel;
    }

    /** "15:12", or "12-11 15:12" when not from today. */
    private static String updatedText(Context c, String iso) {
        Date d = parse(iso);
        if (d == null) return "";
        SimpleDateFormat f = new SimpleDateFormat(localDay(d).equals(localDay(new Date())) ? "HH:mm" : "MM-dd HH:mm", Locale.ROOT);
        f.setTimeZone(VILNIUS);
        return f.format(d);
    }

    static String localDay(Date d) {
        SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd", Locale.ROOT);
        f.setTimeZone(VILNIUS);
        return f.format(d);
    }

    private static long dayNumber(Date d) {   // days since 1970 of the Vilnius calendar date
        Calendar k = Calendar.getInstance(VILNIUS);
        k.setTime(d);
        Calendar u = Calendar.getInstance(UTC);
        u.clear();
        u.set(k.get(Calendar.YEAR), k.get(Calendar.MONTH), k.get(Calendar.DAY_OF_MONTH));
        return u.getTimeInMillis() / 86400000L;
    }

    /** "2026-12-12T17:10:00Z" / "...+00:00" (always UTC) */
    static Date parse(String iso) {
        if (iso == null || iso.length() < 19) return null;
        try {
            SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.ROOT);
            f.setTimeZone(UTC);
            return f.parse(iso.substring(0, 19));
        } catch (Exception e) { return null; }
    }
}
