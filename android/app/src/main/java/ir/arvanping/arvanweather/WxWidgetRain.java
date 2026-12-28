package ir.arvanping.arvanweather;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.widget.RemoteViews;

import org.json.JSONArray;
import org.json.JSONObject;

// 1.91 (owner, 28 Dec): the next 2 hours of rain as 8 bars (every 15 minutes), the same picture as the app's card
public class WxWidgetRain extends AppWidgetProvider {
    @Override
    public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        render(c, m, ids);
        WxWidget.fetch(c, goAsync());
    }

    static String fa(String s) {
        StringBuilder b = new StringBuilder();
        for (char ch : s.toCharArray()) b.append(ch >= '0' && ch <= '9' ? (char) ('۰' + (ch - '0')) : ch);
        return b.toString();
    }

    static void render(Context c, AppWidgetManager m, int[] ids) {
        JSONObject w = WxWidget.data(c);
        JSONArray rq = w.optJSONArray("rq");
        double mx = 0; int first = -1, last = -1, n = rq == null ? 0 : rq.length();
        for (int i = 0; i < n; i++) { double v = rq.optDouble(i, 0); mx = Math.max(mx, v); if (v >= 0.1) { if (first < 0) first = i; last = i; } }
        String msg;
        if (n == 0) msg = "باز کردن برنامه برای بارش ۲ ساعت آینده";
        else if (first < 0) msg = "🌂 تا ۲ ساعت آینده بارشی نیست";
        else if (first == 0) msg = last == n - 1 ? "🌧️ بارش تا ۲ ساعت آینده ادامه دارد" : "🌧️ بارش حدود " + fa(String.valueOf((last + 1) * 15)) + " دقیقه دیگر بند می‌آید";
        else msg = "🌧️ بارش از حدود " + fa(String.valueOf(first * 15)) + " دقیقه دیگر";
        int W = 640, H = 170;
        Bitmap bm = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(bm);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG), t = new Paint(Paint.ANTI_ALIAS_FLAG);
        t.setColor(0xCCFFFFFF); t.setTextSize(22); t.setTextAlign(Paint.Align.CENTER);
        double top = Math.max(0.5, mx);
        int bars = Math.max(n, 8); float gap = 12, bw = (W - gap * (bars + 1)) / bars;
        for (int i = 0; i < bars; i++) {
            double v = i < n ? rq.optDouble(i, 0) : 0;
            float h = v > 0 ? (float) (14 + Math.sqrt(v / top) * 104) : 6;
            // right to left, like the app (now on the right)
            float x = W - gap - (i + 1) * bw - i * gap, y = 128 - h;
            p.setColor(v >= 0.1 ? (v < 1 ? 0xFF7DD3FC : v < 4 ? 0xFF38BDF8 : 0xFF6366F1) : 0x40FFFFFF);
            cv.drawRoundRect(new RectF(x, y, x + bw, 128), 10, 10, p);
            if (i % 2 == 0) cv.drawText(i == 0 ? "اکنون" : "+" + fa(String.valueOf(i * 15)), x + bw / 2, 160, t);
        }
        for (int id : ids) {
            RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.wx_widget_rain);
            v.setInt(R.id.x_root, "setBackgroundResource", WxWidget.bg(w));
            v.setTextViewText(R.id.x_msg, msg);
            v.setImageViewBitmap(R.id.x_bars, bm);
            v.setOnClickPendingIntent(R.id.x_root, WxWidget.open(c, 43));
            m.updateAppWidget(id, v);
        }
    }
}
