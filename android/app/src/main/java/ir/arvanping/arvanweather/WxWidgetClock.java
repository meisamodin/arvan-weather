package ir.arvanping.arvanweather;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.widget.RemoteViews;

import org.json.JSONObject;

import java.util.Locale;

// 4x2: a big clock, today's Persian (Jalali) date and the weather of the user's city
public class WxWidgetClock extends AppWidgetProvider {
    @Override
    public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        render(c, m, ids);
        WxWidget.fetch(c, goAsync());
    }

    static String date() {
        if (WxJob.EN) return new java.text.SimpleDateFormat("EEEE, d MMMM", Locale.US).format(new java.util.Date());
        try {
            android.icu.util.ULocale fa = new android.icu.util.ULocale("fa_IR@calendar=persian");
            android.icu.text.SimpleDateFormat f = new android.icu.text.SimpleDateFormat("EEEE d MMMM", fa);
            f.setCalendar(android.icu.util.Calendar.getInstance(fa));
            return WxJob.fa(f.format(new java.util.Date()));
        } catch (Throwable e) {
            return "";
        }
    }

    static void render(Context c, AppWidgetManager m, int[] ids) {
        JSONObject w = WxWidget.data(c);
        WxJob.EN = "en".equals(WxJob.cfg(c).optString("lang", "fa"));
        boolean has = w.has("t"), day = w.optBoolean("day", true);
        String d = date();
        for (int id : ids) {
            RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.wx_widget_clock);
            v.setInt(R.id.x_root, "setBackgroundResource", WxWidget.bg(w));
            v.setTextViewText(R.id.x_date, d);
            v.setTextViewText(R.id.x_emo, has ? WxJob.emo(w.optInt("code"), day) : "🌤️");
            v.setTextViewText(R.id.x_t, has ? w.optString("t") : "");
            v.setTextViewText(R.id.x_txt, has ? w.optString("name", "") + "  ·  " + w.optString("txt") + "  ·  " + WxWidget.hl(w) : (WxJob.EN ? "Open the app to start" : "برای شروع برنامه را باز کن"));
            v.setOnClickPendingIntent(R.id.x_root, WxWidget.open(c, 44));
            m.updateAppWidget(id, v);
        }
    }
}
