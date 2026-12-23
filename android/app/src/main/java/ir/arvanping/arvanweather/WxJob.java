package ir.arvanping.arvanweather;

import android.app.AlarmManager;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.SystemClock;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

// Background weather for the home-screen widgets and notifications: every ~30 minutes the app fetches the forecast for
// the city chosen in the app (Open-Meteo, no key), refreshes the widgets, and warns about rain soon and severe weather.
// Once a day, at the time the user picked, it posts a short morning summary.
public class WxJob {
    static final String CH = "aw_wx";

    static PendingIntent pi(Context c, String action, int rq) {
        Intent i = new Intent(c, WxReceiver.class).setAction(action);
        return PendingIntent.getBroadcast(c, rq, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    static JSONObject cfg(Context c) {
        try {
            return new JSONObject(c.getSharedPreferences("mg", Context.MODE_PRIVATE).getString("wxcfg", "{}"));
        } catch (Exception e) {
            return new JSONObject();
        }
    }

    static void schedule(Context c) {
        try {
            AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
            am.setInexactRepeating(AlarmManager.ELAPSED_REALTIME, SystemClock.elapsedRealtime() + 60000L, AlarmManager.INTERVAL_HALF_HOUR, pi(c, "aw.tick", 31));
            JSONObject o = cfg(c);
            PendingIntent mp = pi(c, "aw.morning", 32);
            am.cancel(mp);
            if (o.optBoolean("morning", false)) {
                String[] hm = o.optString("mtime", "07:30").split(":");
                Calendar k = Calendar.getInstance();
                k.set(Calendar.HOUR_OF_DAY, Integer.parseInt(hm[0]));
                k.set(Calendar.MINUTE, Integer.parseInt(hm[1]));
                k.set(Calendar.SECOND, 0);
                if (k.getTimeInMillis() <= System.currentTimeMillis() + 30000L) k.add(Calendar.DAY_OF_MONTH, 1);
                if (Build.VERSION.SDK_INT >= 23) am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, k.getTimeInMillis(), mp);
                else am.set(AlarmManager.RTC_WAKEUP, k.getTimeInMillis(), mp);
            }
            PendingIntent ep = pi(c, "aw.evening", 33);
            am.cancel(ep);
            if (o.optBoolean("eve", false)) {
                String[] hm = o.optString("etime", "21:00").split(":");
                Calendar k = Calendar.getInstance();
                k.set(Calendar.HOUR_OF_DAY, Integer.parseInt(hm[0]));
                k.set(Calendar.MINUTE, Integer.parseInt(hm[1]));
                k.set(Calendar.SECOND, 0);
                if (k.getTimeInMillis() <= System.currentTimeMillis() + 30000L) k.add(Calendar.DAY_OF_MONTH, 1);
                if (Build.VERSION.SDK_INT >= 23) am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, k.getTimeInMillis(), ep);
                else am.set(AlarmManager.RTC_WAKEUP, k.getTimeInMillis(), ep);
            }
        } catch (Exception ignored) {
        }
    }

    static String get(String u) throws Exception {
        HttpURLConnection h = (HttpURLConnection) new URL(u).openConnection();
        h.setConnectTimeout(12000);
        h.setReadTimeout(15000);
        try (InputStream in = h.getInputStream(); BufferedReader r = new BufferedReader(new InputStreamReader(in, "UTF-8"))) {
            StringBuilder sb = new StringBuilder();
            String l;
            while ((l = r.readLine()) != null) sb.append(l);
            return sb.toString();
        } finally {
            h.disconnect();
        }
    }

    static String fa(String s) {
        StringBuilder b = new StringBuilder();
        for (char ch : s.toCharArray()) b.append(ch >= '0' && ch <= '9' ? (char) ('۰' + (ch - '0')) : ch == '-' ? '−' : ch);
        return b.toString();
    }

    static String deg(double t, boolean f) {
        return fa(String.valueOf(Math.round(f ? t * 9 / 5 + 32 : t))) + "°";
    }

    static String emo(int c, boolean day) {
        if (c == 0) return day ? "☀️" : "🌙";
        if (c <= 2) return day ? "⛅" : "☁️";
        if (c == 3) return "☁️";
        if (c <= 48) return "🌫️";
        if (c <= 67 || (c >= 80 && c <= 82)) return "🌧️";
        if (c <= 77 || c == 85 || c == 86) return "🌨️";
        return "⛈️";
    }

    static String txt(int c) {
        switch (c) {
            case 0: return "آسمان صاف";
            case 1: return "عمدتاً صاف";
            case 2: return "نیمه‌ابری";
            case 3: return "ابری";
            case 45: case 48: return "مه";
            case 51: case 53: case 55: return "نم‌نم باران";
            case 56: case 57: return "نم‌نم یخ‌زن";
            case 61: return "باران سبک";
            case 63: return "باران";
            case 65: return "باران شدید";
            case 66: case 67: return "باران یخ‌زن";
            case 71: return "برف سبک";
            case 73: return "برف";
            case 75: return "برف سنگین";
            case 77: return "دانه‌های برف";
            case 80: return "رگبار سبک";
            case 81: return "رگبار باران";
            case 82: return "رگبار شدید";
            case 85: case 86: return "رگبار برف";
            case 95: return "رعد و برق";
            default: return c >= 96 ? "رعد و برق و تگرگ" : "";
        }
    }

    static boolean wet(int c) {
        return c >= 51 && c != 77 ? c <= 99 : false;
    }

    static void notify(Context c, int id, String title, String body) {
        try {
            if (Build.VERSION.SDK_INT >= 26) {
                NotificationChannel ch = new NotificationChannel(CH, "هشدارهای هوا", NotificationManager.IMPORTANCE_HIGH);
                ((NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE)).createNotificationChannel(ch);
            }
            Intent open = new Intent(c, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            PendingIntent p = PendingIntent.getActivity(c, id, open, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
            NotificationCompat.Builder b = new NotificationCompat.Builder(c, CH)
                    .setSmallIcon(android.R.drawable.ic_dialog_info)
                    .setContentTitle(title)
                    .setContentText(body)
                    .setStyle(new NotificationCompat.BigTextStyle().bigText(body))
                    .setPriority(NotificationCompat.PRIORITY_HIGH)
                    .setAutoCancel(true)
                    .setContentIntent(p);
            NotificationManagerCompat.from(c).notify(id, b.build());
        } catch (SecurityException ignored) {
        } catch (Exception ignored) {
        }
    }

    // once per key: a warning is not repeated within «hours»
    static boolean once(SharedPreferences sp, String key, int hours) {
        long last = sp.getLong("n_" + key, 0);
        if (System.currentTimeMillis() - last < hours * 3600000L) return false;
        sp.edit().putLong("n_" + key, System.currentTimeMillis()).apply();
        return true;
    }

    static synchronized void run(Context c, boolean morning) {
        run(c, morning ? 1 : 0);
    }

    // mode: 0 = regular check, 1 = morning summary, 2 = tomorrow's summary in the evening
    static synchronized void run(Context c, int mode) {
        boolean morning = mode == 1;
        SharedPreferences sp = c.getSharedPreferences("mg", Context.MODE_PRIVATE);
        JSONObject o = cfg(c);
        if (!o.has("lat")) return;
        boolean F = "f".equals(o.optString("t", "c"));
        String name = o.optString("name", "");
        try {
            String u = "https://api.open-meteo.com/v1/forecast?latitude=" + o.getDouble("lat") + "&longitude=" + o.getDouble("lon")
                    + "&current=temperature_2m,apparent_temperature,weather_code,is_day,wind_speed_10m,relative_humidity_2m"
                    + "&hourly=temperature_2m,weather_code,precipitation_probability,wind_gusts_10m,is_day"
                    + "&daily=temperature_2m_max,temperature_2m_min,precipitation_probability_max,precipitation_sum,weather_code,sunrise,sunset,uv_index_max"
                    + "&minutely_15=precipitation&forecast_days=3&forecast_hours=50&forecast_minutely_15=8&timezone=auto";
            String key = o.optString("key", "");
            if (!key.isEmpty()) u = u.replace("https://api.", "https://customer-api.") + "&apikey=" + key;
            JSONObject d = new JSONObject(get(u));
            JSONObject cur = d.getJSONObject("current");
            JSONObject dl = d.getJSONObject("daily");
            JSONObject hr = d.getJSONObject("hourly");
            int code = cur.optInt("weather_code", 0);
            boolean day = cur.optInt("is_day", 1) == 1;
            double t = cur.optDouble("temperature_2m", 0);
            JSONObject w = new JSONObject();
            w.put("name", name).put("t", deg(t, F)).put("code", code).put("day", day).put("txt", txt(code))
                    .put("hi", deg(dl.getJSONArray("temperature_2m_max").optDouble(0), F))
                    .put("lo", deg(dl.getJSONArray("temperature_2m_min").optDouble(0), F))
                    .put("pp", dl.getJSONArray("precipitation_probability_max").optInt(0, 0))
                    .put("feels", deg(cur.optDouble("apparent_temperature", t), F))
                    .put("upd", System.currentTimeMillis());
            JSONArray hs = new JSONArray();
            JSONArray ht = hr.getJSONArray("time"), htmp = hr.getJSONArray("temperature_2m"), hc = hr.getJSONArray("weather_code"), hd = hr.optJSONArray("is_day");
            String nowH = cur.optString("time", "").substring(0, 13);
            int start = 0;
            for (int i = 0; i < ht.length(); i++) if (ht.getString(i).substring(0, 13).compareTo(nowH) > 0) { start = i; break; }
            for (int i = start; i < Math.min(ht.length(), start + 5); i++) {
                JSONArray x = new JSONArray();
                x.put(fa(ht.getString(i).substring(11, 13))).put(emo(hc.optInt(i), hd == null || hd.optInt(i, 1) == 1)).put(deg(htmp.optDouble(i), F));
                hs.put(x);
            }
            w.put("hours", hs);
            sp.edit().putString("wx", w.toString()).apply();
            WxWidget.updateAll(c);
            statusBar(c, o, w);
            String where = name.isEmpty() ? "" : " " + name;
            if (mode == 2) {
                JSONArray dc = dl.getJSONArray("weather_code");
                notify(c, 708, "🌙 هوای فردا" + where,
                        txt(dc.optInt(1)) + " · کمینه " + deg(dl.getJSONArray("temperature_2m_min").optDouble(1), F) + " · بیشینه " + deg(dl.getJSONArray("temperature_2m_max").optDouble(1), F)
                                + " · احتمال بارش " + fa(String.valueOf(dl.getJSONArray("precipitation_probability_max").optInt(1, 0))) + "٪"
                                + (dl.getJSONArray("precipitation_sum").optDouble(1, 0) >= 1 ? "\n☂️ فردا چتر همراهت باشه" : ""));
                return;
            }
            if (morning) {
                notify(c, 701, "☀️ هوای امروز" + where,
                        txt(dl.getJSONArray("weather_code").optInt(0)) + " · کمینه " + w.getString("lo") + " · بیشینه " + w.getString("hi")
                                + " · احتمال بارش " + fa(String.valueOf(w.getInt("pp"))) + "٪" + "\nالان " + w.getString("t") + " (" + txt(code) + ")"
                                + (dl.optJSONArray("uv_index_max") != null && dl.getJSONArray("uv_index_max").optDouble(0) >= 8 ? "\n🧴 UV بالا؛ ضدآفتاب فراموش نشه" : ""));
                return;
            }
            // rain or snow in the next ~2 hours while it is dry now
            if (o.optBoolean("rain", true) && !wet(code)) {
                JSONObject m = d.optJSONObject("minutely_15");
                JSONArray mp = m == null ? null : m.optJSONArray("precipitation");
                if (mp != null) for (int i = 1; i < mp.length(); i++) {
                    if (mp.optDouble(i, 0) >= 0.1) {
                        if (once(sp, "rain", 3)) notify(c, 702, "🌧️ بارش نزدیک است" + where, "حدود " + fa(String.valueOf(i * 15)) + " دقیقه‌ی دیگر بارش شروع می‌شود. چتر یادت نره ☂️");
                        break;
                    }
                }
            }
            // severe weather in the next 24 hours: one warning per kind per day
            if (o.optBoolean("sev", true)) {
                JSONArray hg = hr.getJSONArray("wind_gusts_10m");
                double gust = 0, tmax = -99, tmin = 99;
                boolean storm = false, snow = false;
                String stormAt = "";
                for (int i = start; i < Math.min(ht.length(), start + 24); i++) {
                    gust = Math.max(gust, hg.optDouble(i, 0));
                    tmax = Math.max(tmax, htmp.optDouble(i, 0));
                    tmin = Math.min(tmin, htmp.optDouble(i, 0));
                    int cc = hc.optInt(i);
                    if (cc >= 95 && !storm) { storm = true; stormAt = fa(ht.getString(i).substring(11, 13)); }
                    if (cc == 75 || cc == 86) snow = true;
                }
                String today = new SimpleDateFormat("yyyyMMdd", Locale.US).format(new Date());
                if (storm && once(sp, "storm" + today, 20)) notify(c, 703, "⛈️ هشدار رعد و برق" + where, "از حدود ساعت " + stormAt + " احتمال رعد و برق هست؛ در فضای باز و زیر درخت نمان.");
                if (gust >= 60 && once(sp, "wind" + today, 20)) notify(c, 704, "💨 هشدار باد شدید" + where, "تندباد تا " + fa(String.valueOf(Math.round(gust))) + " کیلومتر بر ساعت در ۲۴ ساعت آینده. اشیای روی بالکن را جمع کن.");
                if (tmax >= 40 && once(sp, "heat" + today, 20)) notify(c, 705, "🌡️ هشدار گرمای شدید" + where, "دما تا " + deg(tmax, F) + " می‌رسد. آب زیاد بنوش و ساعت ۱۱ تا ۱۶ در آفتاب نمان.");
                if (tmin <= 0 && t > 2 && once(sp, "frost" + today, 20)) notify(c, 706, "❄️ هشدار یخبندان" + where, "دما تا " + deg(tmin, F) + " پایین می‌آید. مراقب لوله‌ها، گیاهان و جاده‌ی لغزنده باش.");
                if (snow && once(sp, "snow" + today, 20)) notify(c, 707, "🌨️ هشدار برف سنگین" + where, "در ۲۴ ساعت آینده بارش برف سنگین پیش‌بینی می‌شود. زنجیر چرخ و لباس گرم همراه داشته باش.");
            }
            String today2 = new SimpleDateFormat("yyyyMMdd", Locale.US).format(new Date());
            // it is raining now and stops within ~1.5 hours
            if (o.optBoolean("stop", true) && wet(code)) {
                JSONObject m = d.optJSONObject("minutely_15");
                JSONArray mp = m == null ? null : m.optJSONArray("precipitation");
                if (mp != null) for (int i = 1; i < Math.min(mp.length(), 7); i++) {
                    boolean dry = true;
                    for (int j = i; j < mp.length(); j++) if (mp.optDouble(j, 0) >= 0.1) { dry = false; break; }
                    if (dry) {
                        if (once(sp, "stop", 3)) notify(c, 709, "🌤️ بارش بند می‌آید" + where, "طبق پیش‌بینی، حدود " + fa(String.valueOf(i * 15)) + " دقیقه‌ی دیگر بارش قطع می‌شود.");
                        break;
                    }
                }
            }
            // air quality (US AQI) above 150
            Double aqi = null;
            if (o.optBoolean("aqi", true) || hasRule(o, "aqi")) {
                try {
                    JSONObject a = new JSONObject(get("https://air-quality-api.open-meteo.com/v1/air-quality?latitude=" + o.getDouble("lat") + "&longitude=" + o.getDouble("lon") + "&current=us_aqi&timezone=auto"));
                    aqi = a.getJSONObject("current").optDouble("us_aqi");
                    if (o.optBoolean("aqi", true) && aqi > 150 && once(sp, "aqi" + today2, 20))
                        notify(c, 710, "😷 هوای ناسالم" + where, "شاخص آلودگی (AQI) الان " + fa(String.valueOf(Math.round(aqi))) + " است. فعالیت بیرون را کم کن و برای بیرون رفتن ماسک بزن.");
                } catch (Exception ignored) {
                }
            }
            // the user's own rules («هشدارهای من»): one notification per rule per day
            JSONArray rules = o.optJSONArray("rules");
            if (rules != null) {
                JSONArray hg2 = hr.optJSONArray("wind_gusts_10m");
                JSONArray ps = dl.optJSONArray("precipitation_sum");
                for (int r = 0; r < rules.length(); r++) {
                    JSONObject ru = rules.optJSONObject(r);
                    if (ru == null) continue;
                    String k = ru.optString("k");
                    double v = ru.optDouble("v", 0);
                    String hit = null;
                    for (int i = start; i < Math.min(ht.length(), start + 48) && hit == null; i++) {
                        double T = htmp.optDouble(i, Double.NaN), Tu = F ? T * 9 / 5 + 32 : T;
                        String when = "ساعت " + fa(ht.getString(i).substring(11, 13)) + (ht.getString(i).substring(0, 10).equals(ht.getString(start).substring(0, 10)) ? "" : " (روز بعد)");
                        if (k.equals("tlo") && Tu < v) hit = "دما " + deg(T, F) + " · " + when;
                        else if (k.equals("thi") && Tu > v) hit = "دما " + deg(T, F) + " · " + when;
                        else if (k.equals("wind") && hg2 != null && hg2.optDouble(i, 0) > v) hit = "تندباد " + fa(String.valueOf(Math.round(hg2.optDouble(i)))) + " km/h · " + when;
                        else if (k.equals("snow")) { int cc = hc.optInt(i); if ((cc >= 71 && cc <= 77) || cc == 85 || cc == 86) hit = "برف · " + when; }
                    }
                    if (k.equals("rain") && ps != null) for (int i = 0; i < Math.min(3, ps.length()) && hit == null; i++) if (ps.optDouble(i, 0) > v) hit = "بارش " + fa(String.valueOf(Math.round(ps.optDouble(i) * 10) / 10.0)) + " میلی‌متر " + (i == 0 ? "امروز" : i == 1 ? "فردا" : "پس‌فردا");
                    if (k.equals("aqi") && aqi != null && aqi > v) hit = "AQI " + fa(String.valueOf(Math.round(aqi)));
                    if (k.equals("uv")) { JSONArray uv = dl.optJSONArray("uv_index_max"); if (uv != null && uv.optDouble(0, 0) > v) hit = "UV امروز تا " + fa(String.valueOf(Math.round(uv.optDouble(0)))); }
                    if (hit != null && once(sp, "rule" + k + v + today2, 20)) notify(c, 720 + r, "🎯 هشدار من" + where, hit);
                }
            }
            // a nearby earthquake (M4+, within 250 km, in the last 3 hours), once per quake
            if (o.optBoolean("quake", true)) {
                try {
                    JSONArray fs = new JSONObject(get("https://earthquake.usgs.gov/earthquakes/feed/v1.0/summary/2.5_day.geojson")).getJSONArray("features");
                    double la0 = o.getDouble("lat"), lo0 = o.getDouble("lon");
                    for (int i = 0; i < fs.length(); i++) {
                        JSONObject f = fs.getJSONObject(i), pr = f.getJSONObject("properties");
                        JSONArray g = f.getJSONObject("geometry").getJSONArray("coordinates");
                        double mag = pr.optDouble("mag", 0), km = hav(la0, lo0, g.getDouble(1), g.getDouble(0));
                        long tm = pr.optLong("time", 0);
                        if (mag >= 4 && km <= 250 && System.currentTimeMillis() - tm < 3 * 3600000L && once(sp, "eq" + f.optString("id"), 72)) {
                            long min = Math.max(1, (System.currentTimeMillis() - tm) / 60000L);
                            notify(c, 730 + (i % 10), "🌍 زلزله‌ی " + fa(String.valueOf(Math.round(mag * 10) / 10.0)) + " ریشتری",
                                    "حدود " + fa(String.valueOf(Math.round(km))) + " کیلومتری" + where + " · " + fa(String.valueOf(min)) + " دقیقه پیش · عمق " + fa(String.valueOf(Math.round(g.optDouble(2, 0)))) + " کیلومتر\nپس‌لرزه‌ها را جدی بگیر؛ کیف اضطراری را دم دست بگذار.");
                        }
                    }
                } catch (Exception ignored) {
                }
            }
            sp.edit().putString("wxlog", new Date().toString() + " ok").apply();
        } catch (Exception e) {
            sp.edit().putString("wxlog", new Date().toString() + " " + e).apply();
        }
    }

    // the temperature as an ongoing, silent notification: the number shows in the status bar
    static void statusBar(Context c, JSONObject o, JSONObject w) {
        try {
            NotificationManagerCompat nm = NotificationManagerCompat.from(c);
            if (!o.optBoolean("bar", false)) { nm.cancel(799); return; }
            if (Build.VERSION.SDK_INT >= 26) {
                NotificationChannel ch = new NotificationChannel("aw_bar", "دما در نوار وضعیت", NotificationManager.IMPORTANCE_LOW);
                ch.setShowBadge(false);
                ((NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE)).createNotificationChannel(ch);
            }
            String t = w.optString("t", "");
            String num = t.replace("°", "").replace("−", "-");
            android.graphics.Bitmap bm = android.graphics.Bitmap.createBitmap(96, 96, android.graphics.Bitmap.Config.ARGB_8888);
            android.graphics.Canvas cv = new android.graphics.Canvas(bm);
            android.graphics.Paint pt = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
            pt.setColor(0xFFFFFFFF);
            pt.setTextAlign(android.graphics.Paint.Align.CENTER);
            pt.setFakeBoldText(true);
            pt.setTextSize(num.length() >= 3 ? 52f : 70f);
            android.graphics.Rect r = new android.graphics.Rect();
            pt.getTextBounds(num, 0, num.length(), r);
            cv.drawText(num, 48f, 48f + r.height() / 2f, pt);
            Intent open = new Intent(c, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            PendingIntent p = PendingIntent.getActivity(c, 798, open, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
            NotificationCompat.Builder b = new NotificationCompat.Builder(c, "aw_bar")
                    .setSmallIcon(androidx.core.graphics.drawable.IconCompat.createWithBitmap(bm))
                    .setContentTitle(t + " · " + w.optString("txt", "") + (w.optString("name", "").isEmpty() ? "" : " · " + w.optString("name")))
                    .setContentText("↑" + w.optString("hi") + "  ↓" + w.optString("lo") + "  · احساس " + w.optString("feels"))
                    .setOngoing(true).setOnlyAlertOnce(true).setSilent(true).setShowWhen(false)
                    .setPriority(NotificationCompat.PRIORITY_LOW)
                    .setContentIntent(p);
            nm.notify(799, b.build());
        } catch (SecurityException ignored) {
        } catch (Exception ignored) {
        }
    }

    static double hav(double a, double b, double c, double d) {
        double t = Math.PI / 180, dl = (c - a) * t, dn = (d - b) * t;
        double q = Math.sin(dl / 2) * Math.sin(dl / 2) + Math.cos(a * t) * Math.cos(c * t) * Math.sin(dn / 2) * Math.sin(dn / 2);
        return 2 * 6371 * Math.asin(Math.sqrt(q));
    }

    static boolean hasRule(JSONObject o, String k) {
        JSONArray r = o.optJSONArray("rules");
        if (r != null) for (int i = 0; i < r.length(); i++) if (r.optJSONObject(i) != null && k.equals(r.optJSONObject(i).optString("k"))) return true;
        return false;
    }

    // the app pushes its own fresher numbers (same format) when it has loaded a forecast
    static void saveFromApp(Context c, String json) {
        try {
            JSONObject w = new JSONObject(json);
            w.put("upd", System.currentTimeMillis());
            c.getSharedPreferences("mg", Context.MODE_PRIVATE).edit().putString("wx", w.toString()).apply();
            WxWidget.updateAll(c);
            statusBar(c, cfg(c), w);
        } catch (Exception ignored) {
        }
    }
}
