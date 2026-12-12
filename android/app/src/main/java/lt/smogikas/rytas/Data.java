package lt.smogikas.rytas;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Downloads the page's widget.json and checks GitHub for a newer app version; keeps the last answers. */
final class Data {
    static final String PAGE = "https://smogikas.github.io/rytas-tickets/";
    static final String WIDGET_JSON = PAGE + "widget.json";
    static final String SEATS_JSON = PAGE + "widget-seats.json";   // seat dots for the big widget
    static final String LATEST_API = "https://api.github.com/repos/Smogikas/rytas-tickets/releases/latest";
    static final String APK = "https://github.com/Smogikas/rytas-tickets/releases/latest/download/ryto-bilietai.apk";
    private static final long UPDATE_CHECK_EVERY = 12L * 3600 * 1000;   // GitHub, twice a day

    private Data() {}

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("data", Context.MODE_PRIVATE);
    }

    /** Last saved widget.json, or null. */
    static JSONObject cached(Context c) {
        String s = prefs(c).getString("json", null);
        if (s == null) return null;
        try { return new JSONObject(s); } catch (Exception e) { return null; }
    }

    /** Fetch fresh data (and, twice a day, the latest app version). Network: call off the main thread. */
    static void refresh(Context c) {
        try {
            String s = get(WIDGET_JSON + "?t=" + System.currentTimeMillis() / 60000);  // past caches
            JSONObject j = new JSONObject(s);                                        // valid?
            boolean changed = !s.equals(prefs(c).getString("json", null));
            prefs(c).edit().putString("json", s).apply();
            if (changed && seatsMode(c)) {
                try {
                    String d = get(SEATS_JSON + "?t=" + System.currentTimeMillis() / 60000);
                    new JSONObject(d);
                    writeFile(c, "seats.json", d);
                } catch (Exception ignored) {
                }
            }
            if (changed || mapVersion(c) == 0) drawMap(c, j);
        } catch (Exception ignored) {
            // offline or the page is being updated: keep showing the last data
        }
        long last = prefs(c).getLong("checked", 0);
        if (System.currentTimeMillis() - last > UPDATE_CHECK_EVERY) {
            try {
                Matcher m = Pattern.compile("widget-v(\\d+)").matcher(new JSONObject(get(LATEST_API)).optString("tag_name"));
                if (m.find()) prefs(c).edit().putInt("latest", Integer.parseInt(m.group(1))).apply();
                prefs(c).edit().putLong("checked", System.currentTimeMillis()).apply();
            } catch (Exception ignored) {
            }
        }
    }

    /** Arena pictures for the big widget; a new version number makes the home screen reload them. */
    private static void drawMap(Context c, JSONObject j) {
        JSONObject seats = null;
        if (seatsMode(c)) {
            try {
                seats = new JSONObject(readFile(c, "seats.json"));
                if (j.optJSONObject("game") == null || !seats.optString("id").equals(j.optJSONObject("game").optString("id")))
                    seats = null;                                   // dots of another game
            } catch (Exception ignored) {
            }
        }
        if (MapDraw.write(c, j.optJSONArray("map"), seats))
            prefs(c).edit().putLong("mapv", System.currentTimeMillis()).apply();
    }

    /** Big widget: each seat (true, default) or sections by % taken. */
    static boolean seatsMode(Context c) {
        return prefs(c).getBoolean("seats_mode", true);
    }

    /** Switch the big widget's view; fetches the seat dots if needed. Network: off the main thread. */
    static void setSeatsMode(Context c, boolean on) {
        prefs(c).edit().putBoolean("seats_mode", on).remove("json").apply();   // forces a fresh download + redraw
        refresh(c);
        JSONObject j = cached(c);
        if (j != null) drawMap(c, j);
    }

    private static void writeFile(Context c, String name, String text) throws Exception {
        java.io.FileOutputStream out = c.openFileOutput(name, Context.MODE_PRIVATE);
        out.write(text.getBytes("UTF-8"));
        out.close();
    }

    private static String readFile(Context c, String name) throws Exception {
        java.io.FileInputStream in = c.openFileInput(name);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n);
        in.close();
        return out.toString("UTF-8");
    }

    static long mapVersion(Context c) {
        return prefs(c).getLong("mapv", 0);
    }

    static int myVersion(Context c) {
        try {
            PackageInfo p = c.getPackageManager().getPackageInfo(c.getPackageName(), 0);
            return p.versionCode;
        } catch (Exception e) { return 0; }
    }

    static String myVersionName(Context c) {
        try { return c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionName; }
        catch (Exception e) { return "?"; }
    }

    /** A newer version is published on GitHub. */
    static boolean updateAvailable(Context c) {
        return prefs(c).getInt("latest", 0) > myVersion(c);
    }

    private static String get(String url) throws Exception {
        HttpURLConnection h = (HttpURLConnection) new URL(url).openConnection();
        h.setConnectTimeout(10000);
        h.setReadTimeout(10000);
        h.setRequestProperty("User-Agent", "ryto-bilietai-widget");
        h.setRequestProperty("Accept", "application/json");
        try {
            if (h.getResponseCode() != 200) throw new Exception("HTTP " + h.getResponseCode());
            InputStream in = h.getInputStream();
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n);
            return out.toString("UTF-8");
        } finally {
            h.disconnect();
        }
    }
}
