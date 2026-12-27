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

public class WxWidget extends AppWidgetProvider {
    @Override
    public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        render(c, m, ids, false);
        final Context app = c.getApplicationContext();
        final PendingResult pr = goAsync();
        new Thread(() -> { try { WxJob.run(app, false); } finally { pr.finish(); } }).start();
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
    }

    static void render(Context c, AppWidgetManager m, int[] ids, boolean wide) {
        JSONObject w = data(c);
        boolean has = w.has("t");
        boolean day = w.optBoolean("day", true);
        String age = "";
        long upd = w.optLong("upd", 0);
        if (upd > 0) {
            long min = (System.currentTimeMillis() - upd) / 60000L;
            boolean en = "en".equals(WxJob.cfg(c).optString("lang", "fa"));
            WxJob.EN = en;
            age = min < 2 ? (en ? "just now" : "همین الان") : min < 60 ? WxJob.fa(String.valueOf(min)) + (en ? " min ago" : " دقیقه پیش") : WxJob.fa(String.valueOf(min / 60)) + (en ? " h ago" : " ساعت پیش");
        }
        Intent open = new Intent(c, MainActivity.class);
        PendingIntent pi = PendingIntent.getActivity(c, wide ? 41 : 40, open, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        for (int id : ids) {
            RemoteViews v = new RemoteViews(c.getPackageName(), wide ? R.layout.wx_widget_wide : R.layout.wx_widget);
            v.setInt(R.id.x_root, "setBackgroundResource", day ? R.drawable.wx_day : R.drawable.wx_night);
            v.setTextViewText(R.id.x_name, has ? w.optString("name", "") : (WxJob.EN ? "Arvan Weather" : "Arvan Weather"));
            v.setTextViewText(R.id.x_emo, has ? WxJob.emo(w.optInt("code"), day) : "🌤️");
            v.setTextViewText(R.id.x_t, has ? w.optString("t") : "");
            v.setTextViewText(R.id.x_txt, has ? w.optString("txt") : (WxJob.EN ? "Open the app to start" : "برای شروع برنامه را باز کن"));
            v.setTextViewText(R.id.x_hl, has ? "↑" + w.optString("hi") + "  ↓" + w.optString("lo") + (w.optInt("pp", 0) > 0 ? "  💧" + WxJob.fa(String.valueOf(w.optInt("pp"))) + "٪" : "") : "");
            if (wide) {
                v.setTextViewText(R.id.x_age, age);
                JSONArray hs = w.optJSONArray("hours");
                int[] hh = {R.id.h1, R.id.h2, R.id.h3, R.id.h4, R.id.h5};
                for (int i = 0; i < 5; i++) {
                    JSONArray x = hs == null ? null : hs.optJSONArray(i);
                    if (x == null) { v.setViewVisibility(hh[i], View.GONE); continue; }
                    v.setViewVisibility(hh[i], View.VISIBLE);
                    v.setTextViewText(hh[i], x.optString(0) + "\n" + x.optString(1) + "\n" + x.optString(2));
                }
            }
            v.setOnClickPendingIntent(R.id.x_root, pi);
            m.updateAppWidget(id, v);
        }
    }
}
