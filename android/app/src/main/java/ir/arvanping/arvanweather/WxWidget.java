package ir.arvanping.arvanweather;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.view.View;
import android.widget.RemoteViews;

import org.json.JSONArray;
import org.json.JSONObject;

// The home-screen widgets: 2x2 (this one), wide 4x2 with the next hours, 1x1, five days and clock + weather.
// All of them read the last forecast the app or the background job saved ("wx"); the ⟳ button fetches a new one.
public class WxWidget extends AppWidgetProvider {
    static final String REFRESH = "ir.arvanping.arvanweather.WIDGET_REFRESH";

    @Override
    public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        render(c, m, ids, false);
        fetch(c, goAsync());
    }

    @Override
    public void onReceive(Context c, Intent in) {
        if (REFRESH.equals(in.getAction())) { busy(c); fetch(c, goAsync(), true); return; }
        super.onReceive(c, in);
    }

    static void fetch(Context c, final PendingResult pr) { fetch(c, pr, false); }

    // a home screen with several of our widgets asks for each one: one download per 10 minutes is enough
    static void fetch(Context c, final PendingResult pr, boolean force) {
        final Context app = c.getApplicationContext();
        if (!force && System.currentTimeMillis() - data(c).optLong("upd", 0) < 10 * 60000L) { if (pr != null) pr.finish(); return; }
        new Thread(() -> { try { WxJob.run(app, false); updateAll(app); } catch (Throwable ignored) { } finally { if (pr != null) pr.finish(); } }).start();
    }

    // while a refresh runs the «updated» line says so
    static void busy(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        int[] b = m.getAppWidgetIds(new ComponentName(c, WxWidgetWide.class));
        for (int id : b) { RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.wx_widget_wide); v.setTextViewText(R.id.x_age, WxJob.EN ? "updating…" : "در حال به‌روزرسانی…"); m.partiallyUpdateAppWidget(id, v); }
    }

    static JSONObject data(Context c) {
        try {
            return new JSONObject(c.getSharedPreferences("mg", Context.MODE_PRIVATE).getString("wx", "{}"));
        } catch (Exception e) {
            return new JSONObject();
        }
    }

    static void updateAll(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        int[] a = m.getAppWidgetIds(new ComponentName(c, WxWidget.class));
        if (a != null && a.length > 0) render(c, m, a, false);
        int[] b = m.getAppWidgetIds(new ComponentName(c, WxWidgetWide.class));
        if (b != null && b.length > 0) render(c, m, b, true);
        int[] s1 = m.getAppWidgetIds(new ComponentName(c, WxWidgetMini.class));
        if (s1 != null && s1.length > 0) WxWidgetMini.render(c, m, s1);
        int[] s2 = m.getAppWidgetIds(new ComponentName(c, WxWidgetDays.class));
        if (s2 != null && s2.length > 0) WxWidgetDays.render(c, m, s2);
        int[] s4 = m.getAppWidgetIds(new ComponentName(c, WxWidgetRain.class));
        if (s4 != null && s4.length > 0) WxWidgetRain.render(c, m, s4);
        int[] s5 = m.getAppWidgetIds(new ComponentName(c, WxWidgetRadar.class));
        if (s5 != null && s5.length > 0) WxWidgetRadar.render(c, m, s5);
        int[] s3 = m.getAppWidgetIds(new ComponentName(c, WxWidgetClock.class));
        if (s3 != null && s3.length > 0) WxWidgetClock.render(c, m, s3);
    }

    // the background follows the sky: clear day/night, clouds, rain, snow, fog, storm, and a warm one above 35°
    static int bg(JSONObject w) {
        boolean day = w.optBoolean("day", true);
        int c = w.optInt("code", 0);
        if (c >= 95) return R.drawable.wx_storm;
        if ((c >= 71 && c <= 77) || c == 85 || c == 86) return R.drawable.wx_snow;
        if ((c >= 51 && c <= 67) || (c >= 80 && c <= 82)) return day ? R.drawable.wx_rain : R.drawable.wx_night;
        if (c == 45 || c == 48) return day ? R.drawable.wx_fog : R.drawable.wx_night;
        if (!day) return R.drawable.wx_night;
        if (c == 3) return R.drawable.wx_cloud;
        try { if (Integer.parseInt(latin(w.optString("t", "0")).replaceAll("[^0-9-]", "")) >= 35 && !"f".equals(w.optString("unit"))) return R.drawable.wx_hot; } catch (Exception ignored) { }
        return R.drawable.wx_day;
    }

    static String latin(String s) {
        StringBuilder b = new StringBuilder();
        for (char ch : s.toCharArray()) b.append(ch >= '۰' && ch <= '۹' ? (char) ('0' + (ch - '۰')) : ch == '−' ? '-' : ch);
        return b.toString();
    }

    static String age(Context c, JSONObject w) {
        long upd = w.optLong("upd", 0);
        if (upd <= 0) return "";
        WxJob.EN = "en".equals(WxJob.cfg(c).optString("lang", "fa"));
        boolean en = WxJob.EN;
        long min = (System.currentTimeMillis() - upd) / 60000L;
        if (min < 2) return en ? "just now" : "همین الان";
        if (min < 60) return WxJob.fa(String.valueOf(min)) + (en ? " min ago" : " دقیقه پیش");
        if (min < 48 * 60) return WxJob.fa(String.valueOf(min / 60)) + (en ? " h ago" : " ساعت پیش");
        return en ? "old data" : "قدیمی";
    }

    static String hl(JSONObject w) {
        return "↑" + w.optString("hi") + "  ↓" + w.optString("lo") + (w.optInt("pp", 0) > 0 ? "  💧" + WxJob.fa(String.valueOf(w.optInt("pp"))) + (WxJob.EN ? "%" : "٪") : "");
    }

    static PendingIntent open(Context c, int req) {
        Intent i = new Intent(c, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        return PendingIntent.getActivity(c, req, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    static PendingIntent refresh(Context c) {
        Intent i = new Intent(c, WxWidget.class).setAction(REFRESH);
        return PendingIntent.getBroadcast(c, 49, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    static void render(Context c, AppWidgetManager m, int[] ids, boolean wide) {
        JSONObject w = data(c);
        boolean has = w.has("t"), day = w.optBoolean("day", true);
        String ag = age(c, w);
        boolean en = WxJob.EN;
        PendingIntent pi = open(c, wide ? 41 : 40);
        for (int id : ids) {
            RemoteViews v = new RemoteViews(c.getPackageName(), wide ? R.layout.wx_widget_wide : R.layout.wx_widget);
            v.setInt(R.id.x_root, "setBackgroundResource", bg(w));
            v.setTextViewText(R.id.x_name, has ? w.optString("name", "") : "Arvan Weather");
            v.setTextViewText(R.id.x_emo, has ? WxJob.emo(w.optInt("code"), day) : "🌤️");
            v.setTextViewText(R.id.x_t, has ? w.optString("t") : "");
            v.setTextViewText(R.id.x_txt, has ? w.optString("txt") : (en ? "Open the app to start" : "برای شروع برنامه را باز کن"));
            v.setTextViewText(R.id.x_hl, has ? hl(w) : "");
            v.setTextViewText(R.id.x_age, ag);
            if (wide) {
                JSONArray hs = w.optJSONArray("hours");
                int[] hh = {R.id.h1, R.id.h2, R.id.h3, R.id.h4, R.id.h5};
                for (int i = 0; i < 5; i++) {
                    JSONArray x = hs == null ? null : hs.optJSONArray(i);
                    if (x == null) { v.setViewVisibility(hh[i], View.INVISIBLE); continue; }
                    v.setViewVisibility(hh[i], View.VISIBLE);
                    v.setTextViewText(hh[i], x.optString(0) + "\n" + x.optString(1) + "\n" + x.optString(2));
                }
                StringBuilder more = new StringBuilder();
                if (w.has("feels")) more.append(en ? "Feels " : "محسوس ").append(w.optString("feels"));
                int hu = w.optInt("hum", -1), wi = w.optInt("wind", -1);
                if (hu >= 0) more.append(more.length() > 0 ? "  ·  " : "").append(en ? "Humidity " : "رطوبت ").append(WxJob.fa(String.valueOf(hu))).append(en ? "%" : "٪");
                if (wi >= 0) more.append(more.length() > 0 ? "  ·  " : "").append(en ? "Wind " : "باد ").append(WxJob.fa(String.valueOf(wi))).append(en ? " km/h" : " کیلومتر");
                v.setTextViewText(R.id.x_more, more.toString());
                v.setOnClickPendingIntent(R.id.x_ref, refresh(c));
            }
            v.setOnClickPendingIntent(R.id.x_root, pi);
            m.updateAppWidget(id, v);
        }
    }
}
