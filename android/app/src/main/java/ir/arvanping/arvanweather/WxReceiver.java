package ir.arvanping.arvanweather;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class WxReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent in) {
        final PendingResult pr = goAsync();
        final boolean morning = "aw.morning".equals(in.getAction());
        final Context app = c.getApplicationContext();
        new Thread(() -> {
            try {
                WxJob.run(app, morning);
                if (morning) WxJob.schedule(app); // the next morning
            } finally {
                pr.finish();
            }
        }).start();
    }
}
