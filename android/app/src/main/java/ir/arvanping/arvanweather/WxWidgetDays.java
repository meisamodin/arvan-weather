package ir.arvanping.arvanweather;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.view.View;
import android.widget.RemoteViews;

import org.json.JSONArray;
import org.json.JSONObject;

// 4x2: the next five days
public class WxWidgetDays extends AppWidgetProvider {
    @Override
    public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        render(c, m, ids);
        WxWidget.fetch(c, goAsync());
    }

    static void render(Context c, AppWidgetManager m, int[] ids) {
        JSONObject w = WxWidget.data(c);
        JSONArray ds = w.optJSONArray("days");
        String ag = WxWidget.age(c, w);
        int[] cells = {R.id.d1, R.id.d2, R.id.d3, R.id.d4, R.id.d5};
        for (int id : ids) {
            RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.wx_widget_days);
            v.setInt(R.id.x_root, "setBackgroundResource", WxWidget.bg(w));
            v.setTextViewText(R.id.x_name, ds == null ? (WxJob.EN ? "Open the app to start" : "برای شروع برنامه را باز کن") : w.optString("name", ""));
            v.setTextViewText(R.id.x_age, ag);
            for (int i = 0; i < 5; i++) {
                JSONArray x = ds == null ? null : ds.optJSONArray(i);
                if (x == null) { v.setViewVisibility(cells[i], View.INVISIBLE); continue; }
                v.setViewVisibility(cells[i], View.VISIBLE);
                v.setTextViewText(cells[i], x.optString(0) + "\n" + x.optString(1) + "\n" + x.optString(2) + "\n" + x.optString(3));
            }
            v.setOnClickPendingIntent(R.id.x_root, WxWidget.open(c, 43));
            m.updateAppWidget(id, v);
        }
    }
}
