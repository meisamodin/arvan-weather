package ir.arvanping.arvanweather;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.widget.RemoteViews;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

// 1.98 (owner, 29 Dec): the V2Fall forecast radar around your city — the frame nearest to now from the maps of
// arvan-weather/v2fall/grid.py, cut around the city with fx_HHH.json (where the map sits in the picture), a dot on the
// city. Refreshed in the background at most every 45 minutes; tap opens the app.
public class WxWidgetRadar extends AppWidgetProvider {
    static final String[] BASES = {"https://dl.v2fall.com/aw/maps/", "https://raw.githubusercontent.com/meisamodin/arvan-weather/v2fall-maps/"};

    @Override
    public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        render(c, m, ids);
        refreshAsync(c, false);
    }

    static File file(Context c) { return new File(c.getFilesDir(), "wradar.jpg"); }

    static void render(Context c, AppWidgetManager m, int[] ids) {
        SharedPreferences sp = c.getSharedPreferences("mg", Context.MODE_PRIVATE);
        String lbl = sp.getString("wradar_lbl", "رادار V2Fall · در حال گرفتن…");
        Bitmap bm = null;
        try { if (file(c).exists()) bm = BitmapFactory.decodeFile(file(c).getAbsolutePath()); } catch (Throwable e) {}
        for (int id : ids) {
            RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.wx_widget_radar);
            v.setTextViewText(R.id.x_msg, lbl);
            if (bm != null) v.setImageViewBitmap(R.id.x_map, bm);
            v.setOnClickPendingIntent(R.id.x_root, WxWidget.open(c, 44));
            m.updateAppWidget(id, v);
        }
        if (System.currentTimeMillis() - sp.getLong("wradar_at", 0) > 45 * 60000L) refreshAsync(c, false);
    }

    static volatile boolean busy = false;
    static void refreshAsync(final Context c0, final boolean force) {
        if (busy) return;
        final Context c = c0.getApplicationContext();
        SharedPreferences sp = c.getSharedPreferences("mg", Context.MODE_PRIVATE);
        if (!force && System.currentTimeMillis() - sp.getLong("wradar_try", 0) < 10 * 60000L) return;
        sp.edit().putLong("wradar_try", System.currentTimeMillis()).apply();
        busy = true;
        new Thread(() -> {
            try { if (refresh(c)) { AppWidgetManager m = AppWidgetManager.getInstance(c); int[] ids = m.getAppWidgetIds(new android.content.ComponentName(c, WxWidgetRadar.class)); if (ids != null && ids.length > 0) render(c, m, ids); } }
            catch (Throwable e) {}
            busy = false;
        }).start();
    }

    static byte[] bytes(String u) throws Exception {
        HttpURLConnection h = (HttpURLConnection) new URL(u).openConnection();
        h.setConnectTimeout(12000); h.setReadTimeout(25000);
        try (InputStream in = h.getInputStream(); ByteArrayOutputStream o = new ByteArrayOutputStream()) {
            byte[] b = new byte[16384]; int n; while ((n = in.read(b)) > 0) o.write(b, 0, n); return o.toByteArray();
        } finally { h.disconnect(); }
    }
    static byte[] any(String path) throws Exception {
        Exception last = null;
        for (String b : BASES) { try { return bytes(b + path); } catch (Exception e) { last = e; } }
        throw last;
    }
    static String fa(String s) { return WxWidgetRain.fa(s); }

    static boolean refresh(Context c) throws Exception {
        JSONObject o = WxJob.cfg(c); if (!o.has("lat")) return false;
        double la = o.getDouble("lat"), lo = o.getDouble("lon"); String name = o.optString("name", "");
        JSONObject I = new JSONObject(new String(any("index.json?t=" + (System.currentTimeMillis() / 600000L)), "UTF-8"));
        String run = I.getString("run"); JSONArray R = I.optJSONArray("radar_steps"); if (R == null || R.length() == 0) return false;
        SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd'T'HH'Z'", Locale.US); f.setTimeZone(TimeZone.getTimeZone("UTC"));
        long t0 = f.parse(run).getTime(), now = System.currentTimeMillis();
        int best = -1; long bd = Long.MAX_VALUE;
        for (int i = 0; i < R.length(); i++) { int h = R.getInt(i); long d = Math.abs(t0 + h * 3600000L - now); if (d < bd) { bd = d; best = h; } }
        if (best < 0) return false;
        String hh = String.format(Locale.US, "%03d", best), q = "?r=" + run;
        byte[] jpg = any("radar_" + hh + ".jpg" + q);
        JSONObject fx = new JSONObject(new String(any("fx_" + hh + ".json" + q), "UTF-8"));
        JSONArray bb = fx.getJSONArray("bb"), box = fx.getJSONArray("box");
        Bitmap src = BitmapFactory.decodeByteArray(jpg, 0, jpg.length); if (src == null) return false;
        int W = src.getWidth(), H = src.getHeight();
        double L = bb.getDouble(0) * W, T = bb.getDouble(1) * H, Rr = bb.getDouble(2) * W, B = bb.getDouble(3) * H;
        double x0 = box.getDouble(0), x1 = box.getDouble(1), y0 = box.getDouble(2), y1 = box.getDouble(3);
        double px = L + (lo - x0) / (x1 - x0) * (Rr - L), py = T + (y1 - la) / (y1 - y0) * (B - T);
        double hw = 3.4 / (x1 - x0) * (Rr - L), hh2 = hw * 9 / 16;               // about ±3.4° of longitude, 16:9
        int cx0 = (int) Math.max(L, Math.min(Rr - 2 * hw, px - hw)), cy0 = (int) Math.max(T, Math.min(B - 2 * hh2, py - hh2));
        Rect crop = new Rect(cx0, cy0, (int) (cx0 + 2 * hw), (int) (cy0 + 2 * hh2));
        Bitmap out = Bitmap.createBitmap(640, 360, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(out);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        cv.drawBitmap(src, crop, new Rect(0, 0, 640, 360), p);
        float dx = (float) ((px - crop.left) / crop.width() * 640), dy = (float) ((py - crop.top) / crop.height() * 360);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(5); p.setColor(0xFFFFFFFF); cv.drawCircle(dx, dy, 13, p);
        p.setStyle(Paint.Style.FILL); p.setColor(0xFF38BDF8); cv.drawCircle(dx, dy, 7, p);
        if (!name.isEmpty()) {
            Paint t = new Paint(Paint.ANTI_ALIAS_FLAG); t.setColor(0xFFFFFFFF); t.setTextSize(30); t.setFakeBoldText(true); t.setShadowLayer(6, 0, 0, 0xFF000000);
            t.setTextAlign(dx > 420 ? Paint.Align.RIGHT : Paint.Align.LEFT); cv.drawText(name, dx > 420 ? dx - 22 : dx + 22, dy + 10, t);
        }
        try (FileOutputStream fo = new FileOutputStream(file(c))) { out.compress(Bitmap.CompressFormat.JPEG, 88, fo); }
        SimpleDateFormat tf = new SimpleDateFormat("HH:mm", Locale.US); tf.setTimeZone(TimeZone.getTimeZone("Asia/Tehran"));
        String lbl = "🌧️ رادار پیش‌بینی V2Fall · ساعت " + fa(tf.format(new Date(t0 + best * 3600000L)));
        c.getSharedPreferences("mg", Context.MODE_PRIVATE).edit().putString("wradar_lbl", lbl).putLong("wradar_at", System.currentTimeMillis()).apply();
        return true;
    }
}
