package ir.arvanping.arvanweather;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;

public class WxWidgetWide extends AppWidgetProvider {
    @Override
    public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        WxWidget.render(c, m, ids, true);
        final Context app = c.getApplicationContext();
        final PendingResult pr = goAsync();
        new Thread(() -> { try { WxJob.run(app, false); } finally { pr.finish(); } }).start();
    }
}
