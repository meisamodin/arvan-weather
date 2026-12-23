package ir.arvanping.arvanweather;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.content.Intent;
import android.view.View;
import android.widget.RemoteViews;

import org.json.JSONArray;
import org.json.JSONObject;

// 4x1: the next five days
public class WxWidgetDays extends AppWidgetProvider {
    @Override
    public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        render(c, m, ids);
        final Context app = c.getApplicationContext();
        final PendingResult pr = goAsync();
        new Thread(() -> { try { WxJob.run(app, false); } finally { pr.finish(); } }).start();
    }

    static void render(Context c, AppWidgetManager m, int[] ids) {
        JSONObject w = WxWidget.data(c);
        JSONArray ds = w.optJSONArray("days");
        boolean day = w.optBoolean("day", true);
        PendingIntent pi = PendingIntent.getActivity(c, 43, new Intent(c, MainActivity.class), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        int[] cells = {R.id.d1, R.id.d2, R.id.d3, R.id.d4, R.id.d5};
        for (int id : ids) {
            RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.wx_widget_days);
            v.setInt(R.id.x_root, "setBackgroundResource", day ? R.drawable.wx_day : R.drawable.wx_night);
            v.setTextViewText(R.id.x_name, w.optString("name", ""));
            for (int i = 0; i < 5; i++) {
                JSONArray x = ds == null ? null : ds.optJSONArray(i);
                if (x == null) { v.setViewVisibility(cells[i], i == 0 ? View.VISIBLE : View.GONE); if (i == 0) v.setTextViewText(cells[i], "🌤️"); continue; }
                v.setViewVisibility(cells[i], View.VISIBLE);
                v.setTextViewText(cells[i], x.optString(0) + "\n" + x.optString(1) + "\n" + x.optString(2) + "\n" + x.optString(3));
            }
            v.setOnClickPendingIntent(R.id.x_root, pi);
            m.updateAppWidget(id, v);
        }
    }
}
