package ir.arvanping.arvanweather;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.widget.RemoteViews;

import org.json.JSONObject;

// 1x1: just the icon and the temperature
public class WxWidgetMini extends AppWidgetProvider {
    @Override
    public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        render(c, m, ids);
        WxWidget.fetch(c, goAsync());
    }

    static void render(Context c, AppWidgetManager m, int[] ids) {
        JSONObject w = WxWidget.data(c);
        boolean has = w.has("t"), day = w.optBoolean("day", true);
        for (int id : ids) {
            RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.wx_widget_mini);
            v.setInt(R.id.x_root, "setBackgroundResource", WxWidget.bg(w));
            v.setTextViewText(R.id.x_emo, has ? WxJob.emo(w.optInt("code"), day) : "🌤️");
            v.setTextViewText(R.id.x_t, has ? w.optString("t") : "");
            v.setOnClickPendingIntent(R.id.x_root, WxWidget.open(c, 42));
            m.updateAppWidget(id, v);
        }
    }
}
