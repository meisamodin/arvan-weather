package ir.arvanping.arvanweather;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;

public class WxWidgetWide extends AppWidgetProvider {
    @Override
    public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        WxWidget.render(c, m, ids, true);
        WxWidget.fetch(c, goAsync());
    }
}
