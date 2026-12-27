package ir.arvanping.arvanweather;

import android.app.PendingIntent;
import android.content.Intent;
import android.os.Build;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;

import org.json.JSONObject;

// Quick Settings tile: pull down the status bar and the current temperature is there; a tap opens the app
public class WxTile extends TileService {
    @Override
    public void onStartListening() {
        Tile t = getQsTile();
        if (t == null) return;
        try {
            JSONObject w = new JSONObject(getSharedPreferences("mg", MODE_PRIVATE).getString("wx", "{}"));
            String temp = w.optString("t", "");
            t.setLabel(temp.isEmpty() ? "Arvan Weather" : temp + " · " + w.optString("txt", ""));
            if (Build.VERSION.SDK_INT >= 29) t.setSubtitle(w.optString("name", "") + (w.has("hi") ? "  ↑" + w.optString("hi") + " ↓" + w.optString("lo") : ""));
            t.setState(temp.isEmpty() ? Tile.STATE_INACTIVE : Tile.STATE_ACTIVE);
        } catch (Exception e) {
            t.setLabel("Arvan Weather");
            t.setState(Tile.STATE_INACTIVE);
        }
        t.updateTile();
    }

    @Override
    public void onClick() {
        Intent i = new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        if (Build.VERSION.SDK_INT >= 34) {
            startActivityAndCollapse(PendingIntent.getActivity(this, 797, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
        } else {
            startActivityAndCollapse(i);
        }
    }
}
