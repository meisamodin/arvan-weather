package ir.arvanping.arvanweather;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class WxReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent in) {
        final PendingResult pr = goAsync();
        final String act = in.getAction() == null ? "" : in.getAction();
        final int mode = act.equals("aw.morning") ? 1 : act.equals("aw.evening") ? 2 : 0;
        final Context app = c.getApplicationContext();
        new Thread(() -> {
            try {
                WxJob.run(app, mode);
                if (mode > 0) WxJob.schedule(app); // the next morning or evening
            } finally {
                pr.finish();
            }
        }).start();
    }
}
