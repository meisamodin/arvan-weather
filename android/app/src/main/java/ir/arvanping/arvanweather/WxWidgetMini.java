package ir.arvanping.arvanweather;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.content.Intent;
import android.widget.RemoteViews;

import org.json.JSONObject;

// 1x1: just the icon and the temperature
public class WxWidgetMini extends AppWidgetProvider {
    @Override
    public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        render(c, m, ids);
        final Context app = c.getApplicationContext();
        final PendingResult pr = goAsync();
        new Thread(() -> { try { WxJob.run(app, false); } finally { pr.finish(); } }).start();
    }

    static void render(Context c, AppWidgetManager m, int[] ids) {
        JSONObject w = WxWidget.data(c);
        boolean has = w.has("t"), day = w.optBoolean("day", true);
        PendingIntent pi = PendingIntent.getActivity(c, 42, new Intent(c, MainActivity.class), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        for (int id : ids) {
            RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.wx_widget_mini);
            v.setInt(R.id.x_root, "setBackgroundResource", day ? R.drawable.wx_day : R.drawable.wx_night);
            v.setTextViewText(R.id.x_emo, has ? WxJob.emo(w.optInt("code"), day) : "🌤️");
            v.setTextViewText(R.id.x_t, has ? w.optString("t") : "");
            v.setOnClickPendingIntent(R.id.x_root, pi);
            m.updateAppWidget(id, v);
        }
    }
}
