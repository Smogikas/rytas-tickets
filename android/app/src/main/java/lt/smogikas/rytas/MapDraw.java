package lt.smogikas.rytas;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;

import org.json.JSONArray;

import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.List;

/** Draws the arena plan (the page's "% užimta" map) into PNG files, one per theme. */
final class MapDraw {
    private MapDraw() {}

    // the page's colours (index.html): light and dark theme
    private static final int[][] PAL = {
        // low, mid, high, line, seat-line (not on sale), muted (taken off sale), fan, court
        {0xFFF0E2C8, 0xFFCF9F67, 0xFF7B4A23, 0xFFE2D3BA, 0xFFB8A386, 0xFF6B5644, 0xFF8E3B46, 0xFFD8C7A8},
        {0xFF26355A, 0xFF2A9D8F, 0xFFF2C14E, 0xFF36393D, 0xFF5A5E63, 0xFFA6A39C, 0xFF9C83C9, 0xFF45494E},
    };
    static final String[] FILES = {"map-light.png", "map-dark.png"};
    private static final int WIDTH = 1000;   // pixels

    /** Writes both pictures; returns false when there is no map. */
    static boolean write(Context c, JSONArray map) {
        if (map == null || map.length() == 0) return false;
        try {
            List<float[]> polys = new ArrayList<>();
            RectF box = new RectF(390, 170, 615, 600);   // the court
            for (int i = 0; i < map.length(); i++) {
                String[] pts = map.getJSONArray(i).getString(0).trim().split("\\s+");
                float[] xy = new float[pts.length * 2];
                for (int k = 0; k < pts.length; k++) {
                    String[] p = pts[k].split(",");
                    xy[2 * k] = Float.parseFloat(p[0]);
                    xy[2 * k + 1] = Float.parseFloat(p[1]);
                    box.union(xy[2 * k], xy[2 * k + 1]);
                }
                polys.add(xy);
            }
            box.inset(-8, -8);
            for (int t = 0; t < 2; t++) {
                Bitmap b = draw(map, polys, box, PAL[t]);
                File f = new File(c.getFilesDir(), FILES[t]);
                File tmp = new File(c.getFilesDir(), FILES[t] + ".tmp");
                FileOutputStream out = new FileOutputStream(tmp);
                b.compress(Bitmap.CompressFormat.PNG, 100, out);
                out.close();
                b.recycle();
                if (!tmp.renameTo(f)) return false;
            }
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private static Bitmap draw(JSONArray map, List<float[]> polys, RectF box, int[] pal) throws Exception {
        float s = WIDTH / box.width();
        Bitmap bmp = Bitmap.createBitmap(WIDTH, Math.round(box.height() * s), Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(bmp);
        cv.scale(s, s);
        cv.translate(-box.left, -box.top);
        float px = 1 / s;   // one picture pixel in map units

        Paint court = new Paint(Paint.ANTI_ALIAS_FLAG);
        court.setStyle(Paint.Style.STROKE);
        court.setColor(pal[7]);
        court.setStrokeWidth(3 * px);
        cv.drawRoundRect(new RectF(390, 170, 615, 600), 10, 10, court);
        cv.drawLine(390, 385, 615, 385, court);
        cv.drawCircle(502, 385, 38, court);

        Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeJoin(Paint.Join.ROUND);
        Paint stripes = new Paint(Paint.ANTI_ALIAS_FLAG);
        stripes.setColor(Color.argb(140, 255, 255, 255));
        stripes.setStrokeWidth(7 * px);

        for (int i = 0; i < polys.size(); i++) {
            JSONArray item = map.getJSONArray(i);
            Path p = path(polys.get(i));
            Object v = item.get(1);
            line.setPathEffect(null);
            line.setStrokeWidth(2.5f * px);
            line.setColor(pal[3]);
            if (v instanceof Number) {
                fill.setColor(scale(pal, ((Number) v).floatValue()));
                cv.drawPath(p, fill);
                if (item.length() > 2 && item.optInt(2) == 1) {          // sold out: stripes
                    cv.save();
                    cv.clipPath(p);
                    RectF r = new RectF();
                    p.computeBounds(r, true);
                    for (float x = r.left - r.height(); x < r.right; x += 22 * px)
                        cv.drawLine(x, r.bottom, x + r.height(), r.top, stripes);
                    cv.restore();
                }
            } else if ("f".equals(v)) {                                 // B Tribūna (fans)
                fill.setColor(pal[6]);
                cv.drawPath(p, fill);
            } else {                                                    // not on sale / taken off sale
                line.setColor("w".equals(v) ? pal[5] : pal[4]);
                line.setPathEffect(new DashPathEffect(new float[]{9 * px, 7 * px}, 0));
                line.setStrokeWidth(2 * px);
            }
            cv.drawPath(p, line);
        }
        return bmp;
    }

    private static Path path(float[] xy) {
        Path p = new Path();
        p.moveTo(xy[0], xy[1]);
        for (int k = 2; k < xy.length; k += 2) p.lineTo(xy[k], xy[k + 1]);
        p.close();
        return p;
    }

    /** 0..1 -> low..mid..high, like the page. */
    private static int scale(int[] pal, float f) {
        f = Math.max(0, Math.min(1, f));
        return f < 0.5f ? mix(pal[0], pal[1], f * 2) : mix(pal[1], pal[2], (f - 0.5f) * 2);
    }

    private static int mix(int a, int b, float f) {
        return Color.rgb(Math.round(Color.red(a) + (Color.red(b) - Color.red(a)) * f),
                Math.round(Color.green(a) + (Color.green(b) - Color.green(a)) * f),
                Math.round(Color.blue(a) + (Color.blue(b) - Color.blue(a)) * f));
    }
}
