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

    static volatile boolean EN = false;

    static String fa(String s) {
        if (EN) return s.replace('-', '−');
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
        if (EN) {
            if (c == 0) return "Clear sky"; if (c == 1) return "Mostly clear"; if (c == 2) return "Partly cloudy"; if (c == 3) return "Cloudy";
            if (c == 45 || c == 48) return "Fog"; if (c >= 51 && c <= 55) return "Drizzle"; if (c == 56 || c == 57) return "Freezing drizzle";
            if (c == 61) return "Light rain"; if (c == 63) return "Rain"; if (c == 65) return "Heavy rain"; if (c == 66 || c == 67) return "Freezing rain";
            if (c == 71) return "Light snow"; if (c == 73) return "Snow"; if (c == 75) return "Heavy snow"; if (c == 77) return "Snow grains";
            if (c == 80) return "Light showers"; if (c == 81) return "Rain showers"; if (c == 82) return "Heavy showers"; if (c == 85 || c == 86) return "Snow showers";
            if (c == 95) return "Thunderstorm"; return c >= 96 ? "Thunderstorm with hail" : "";
        }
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

    static final String[][] TR = {
            {"پیش‌بینی فردا عوض شد", "Tomorrow's forecast changed"}, {"هشدار تگرگ", "Hail warning"}, {"رعد و برق همراه تگرگ پیش‌بینی می‌شود. ماشین را زیر سقف ببر.", "thunderstorms with hail expected. Park under cover."}, {"هشدار مه", "Fog warning"}, {"مه غلیظ محتمل است. با احتیاط و چراغ مه‌شکن رانندگی کن.", "dense fog likely. Drive carefully with fog lights."}, {"افت ناگهانی دما", "Sudden temperature drop"}, {"دما ظرف ۶ ساعت", "temperature falls within 6 h by"}, {"درجه پایین می‌آید (احتمالاً عبور جبهه‌ی سرد). لباس گرم همراه داشته باش.", "degrees (likely a cold front). Take warm clothes."},
            {"احتمال بارش حدود ساعت", "Rain chance around"}, {"در ۲۴ ساعت آینده احتمال رعد و برق هست.", "Thunderstorms possible in the next 24 hours."}, {"مسیر رفت", "Commute out"}, {"مسیر برگشت", "Commute home"}, {"چتر یادت نره", "take an umbrella"},
            {"چتر همراهت باشه", "take an umbrella"}, {"ضدآفتاب فراموش نشه", "don't forget sunscreen"}, {"UV بالا؛", "High UV;"},
            {"هوای فردا", "Tomorrow's weather"}, {"هوای امروز", "Today's weather"}, {"احتمال بارش", "rain chance"}, {"کمینه", "low"}, {"بیشینه", "high"},
            {"فردا", "tomorrow"}, {"الان", "now"}, {"بارش نزدیک است", "Rain is coming"}, {"دقیقه‌ی دیگر بارش شروع می‌شود. چتر یادت نره ☂️", "minutes until rain starts. Take an umbrella ☂️"},
            {"هشدار رعد و برق", "Thunderstorm warning"}, {"احتمال رعد و برق هست؛ در فضای باز و زیر درخت نمان.", "thunderstorms possible; avoid open areas and trees."},
            {"از حدود ساعت", "From around"}, {"هشدار باد شدید", "Strong wind warning"}, {"تندباد تا", "Gusts up to"}, {"کیلومتر بر ساعت در ۲۴ ساعت آینده. اشیای روی بالکن را جمع کن.", "km/h in the next 24 hours. Secure balcony items."},
            {"هشدار گرمای شدید", "Extreme heat warning"}, {"می‌رسد. آب زیاد بنوش و ساعت ۱۱ تا ۱۶ در آفتاب نمان.", "expected. Drink water and avoid the sun 11–16."},
            {"هشدار یخبندان", "Frost warning"}, {"پایین می‌آید. مراقب لوله‌ها، گیاهان و جاده‌ی لغزنده باش.", "expected. Protect pipes, plants and watch for icy roads."}, {"دما تا", "Temperature to"},
            {"هشدار برف سنگین", "Heavy snow warning"}, {"در ۲۴ ساعت آینده بارش برف سنگین پیش‌بینی می‌شود. زنجیر چرخ و لباس گرم همراه داشته باش.", "Heavy snow expected in the next 24 hours. Carry snow chains and warm clothes."},
            {"بارش بند می‌آید", "Rain stopping"}, {"طبق پیش‌بینی، حدود", "Forecast: in about"}, {"دقیقه‌ی دیگر بارش قطع می‌شود.", "minutes the rain stops."},
            {"هوای ناسالم", "Unhealthy air"}, {"شاخص آلودگی (AQI) الان", "Air quality index (AQI) is now"}, {"است. فعالیت بیرون را کم کن و برای بیرون رفتن ماسک بزن.", ". Reduce outdoor activity and wear a mask."},
            {"هشدار من", "My alert"}, {"(روز بعد)", "(next day)"}, {"میلی‌متر", "mm"}, {"پس‌فردا", "the day after"}, {"امروز", "today"}, {"UV امروز تا", "UV today up to"},
            {"ریشتری", "magnitude"}, {"زلزله‌ی", "Earthquake"}, {"کیلومتری", "km from"}, {"دقیقه پیش", "min ago"}, {"عمق", "depth"}, {"کیلومتر", "km"},
            {"پس‌لرزه‌ها را جدی بگیر؛ کیف اضطراری را دم دست بگذار.", "Take aftershocks seriously; keep an emergency bag ready."},
            {"احساس", "feels"}, {"دما", "Temp"}, {"تندباد", "Gust"}, {"بارش", "Rain"}, {"برف", "Snow"}, {"ساعت", "at"}, {"حدود", "About"}};

    static String tr(String s) {
        if (!EN || s == null) return s;
        for (String[] p : TR) s = s.replace(p[0], p[1]);
        StringBuilder b = new StringBuilder();
        for (char ch : s.toCharArray()) b.append(ch >= '۰' && ch <= '۹' ? (char) ('0' + (ch - '۰')) : ch == '٪' ? '%' : ch == '،' ? ',' : ch == '؛' ? ';' : ch);
        return b.toString();
    }

    static void log(Context c, String title, String body) {
        try {
            SharedPreferences sp = c.getSharedPreferences("mg", Context.MODE_PRIVATE);
            JSONArray a = new JSONArray(sp.getString("nlog", "[]"));
            a.put(new JSONObject().put("t", title).put("b", body).put("w", System.currentTimeMillis()));
            JSONArray o = new JSONArray();
            for (int i = Math.max(0, a.length() - 60); i < a.length(); i++) o.put(a.get(i));
            sp.edit().putString("nlog", o.toString()).apply();
        } catch (Exception ignored) {
        }
    }

    static void notify(Context c, int id, String title, String body) {
        title = tr(title);
        body = tr(body);
        log(c, title, body);
        try {
            if (Build.VERSION.SDK_INT >= 26) {
                NotificationChannel ch = new NotificationChannel(CH, EN ? "Weather alerts" : "هشدارهای هوا", NotificationManager.IMPORTANCE_HIGH);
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

    // a coloured warning: 1 yellow, 2 orange, 3 red
    static void lvl(Context c, SharedPreferences sp, String day, String kind, int level, int id, String emo, String fa, String en, String where, String bodyFa, String bodyEn) {
        String k = "lv_" + kind + day;
        if (sp.getInt(k, 0) >= level) return;
        sp.edit().putInt(k, level).apply();
        String[][] L = {{"", ""}, {"🟡 هشدار زرد", "🟡 Yellow warning"}, {"🟠 هشدار نارنجی", "🟠 Orange warning"}, {"🔴 هشدار قرمز", "🔴 Red warning"}};
        String title = (EN ? L[level][1] + " · " + emo + " " + en : L[level][0] + " · " + emo + " " + fa) + where;
        notify(c, id, title, EN ? bodyEn : bodyFa);
        try {
            JSONObject w = new JSONObject().put("k", kind).put("l", level).put("t", title).put("b", EN ? bodyEn : bodyFa).put("w", System.currentTimeMillis());
            sp.edit().putString("warn_" + kind, w.toString()).apply();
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
        EN = "en".equals(o.optString("lang", "fa"));
        boolean F = "f".equals(o.optString("t", "c"));
        String name = o.optString("name", "");
        try {
            String u = "https://api.open-meteo.com/v1/forecast?latitude=" + o.getDouble("lat") + "&longitude=" + o.getDouble("lon")
                    + "&current=temperature_2m,apparent_temperature,weather_code,is_day,wind_speed_10m,relative_humidity_2m"
                    + "&hourly=temperature_2m,weather_code,precipitation_probability,wind_gusts_10m,is_day,relative_humidity_2m,wind_speed_10m,snowfall,precipitation"
                    + "&daily=temperature_2m_max,temperature_2m_min,precipitation_probability_max,precipitation_sum,weather_code,sunrise,sunset,uv_index_max"
                    + "&minutely_15=precipitation&forecast_days=5&forecast_hours=50&forecast_minutely_15=8&timezone=auto";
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
                    .put("hum", cur.optInt("relative_humidity_2m", -1)).put("wind", (int) Math.round(cur.optDouble("wind_speed_10m", -1)))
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
            JSONArray ds = new JSONArray(), dt = dl.getJSONArray("time"), dcd = dl.getJSONArray("weather_code");
            String[] FW = {"یکشنبه", "دوشنبه", "سه‌شنبه", "چهارشنبه", "پنجشنبه", "جمعه", "شنبه"}, EW = {"Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat"};
            for (int i = 0; i < Math.min(5, dt.length()); i++) {
                String lb;
                if (i == 0) lb = EN ? "Today" : "امروز";
                else {
                    Calendar k = Calendar.getInstance();
                    k.setTime(new SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(dt.getString(i)));
                    lb = (EN ? EW : FW)[k.get(Calendar.DAY_OF_WEEK) - 1];
                }
                ds.put(new JSONArray().put(lb).put(emo(dcd.optInt(i), true)).put(deg(dl.getJSONArray("temperature_2m_max").optDouble(i), F)).put(deg(dl.getJSONArray("temperature_2m_min").optDouble(i), F)));
            }
            w.put("days", ds);
            // 28 Dec (1.91): the next 2 hours of rain for the rain widget — mm/h per quarter; when the 15-minute numbers are the
            // hourly total spread evenly, the hourly forecast (amount × chance) gives each quarter its shape, like the app's bars
            try {
                JSONObject m15 = d.optJSONObject("minutely_15");
                JSONArray q = m15 == null ? null : m15.optJSONArray("precipitation"), hp = hr.optJSONArray("precipitation"), hpp2 = hr.optJSONArray("precipitation_probability");
                JSONArray rq = new JSONArray();
                double mn = 99, mx = 0;
                if (q != null) for (int i = 0; i < Math.min(8, q.length()); i++) { double v = q.optDouble(i, 0) * 4; mn = Math.min(mn, v); mx = Math.max(mx, v); rq.put(v); }
                if (rq.length() > 0 && mx > 0 && mx - mn < 0.06 * mx && hp != null) {
                    JSONArray r2 = new JSONArray();
                    for (int i = 0; i < rq.length(); i++) {
                        double f = (i * 15 + 45) / 60.0; int h0 = Math.max(0, start - 1 + (int) Math.floor(f)); double a = f - Math.floor(f);
                        double mm = hp.optDouble(h0, 0) * (1 - a) + hp.optDouble(Math.min(h0 + 1, hp.length() - 1), 0) * a;
                        double pp = hpp2 == null ? 100 : hpp2.optDouble(h0, 100) * (1 - a) + hpp2.optDouble(Math.min(h0 + 1, hpp2.length() - 1), 100) * a;
                        r2.put(rq.optDouble(i) > 0 ? Math.max(0.05, mm * Math.min(1, pp / 85)) : 0);
                    }
                    rq = r2;
                }
                w.put("rq", rq);
            } catch (Exception ignored) {
            }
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
            if (morning && o.optBoolean("voice", false)) {
                String say = (EN ? "Good morning. Today in " + name + ": " : "صبح بخیر. هوای امروز " + name + ": ") + txt(dl.getJSONArray("weather_code").optInt(0))
                        + (EN ? ", high " : "، بیشینه ") + w.getString("hi") + (EN ? ", low " : "، کمینه ") + w.getString("lo")
                        + (w.getInt("pp") >= 40 ? (EN ? ". Take an umbrella." : ". چتر یادت نره.") : ".");
                WxVoice.say(c, say.replace("°", EN ? " degrees" : " درجه"), EN);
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
                // 28 Dec: outside Europe the 15-minute rain is the hourly total spread evenly (0.2 mm/h → 0.05 a quarter), so light
                // rain never reached 0.1 — a quarter counts from 0.05 when that hour's chance is 55% or more
                JSONArray hpp = hr.optJSONArray("precipitation_probability");
                boolean modelRain = false;
                if (mp != null) for (int i = 1; i < mp.length(); i++) {
                    int hi = Math.max(0, Math.min(start - 1 + (i * 15) / 60, ht.length() - 1));
                    if (mp.optDouble(i, 0) >= 0.1 || (mp.optDouble(i, 0) >= 0.05 && hpp != null && hpp.optInt(hi, 0) >= 55)) {
                        modelRain = true;
                        if (once(sp, "rain", 3)) notify(c, 702, "🌧️ بارش نزدیک است" + where, "حدود " + fa(String.valueOf(i * 15)) + " دقیقه‌ی دیگر بارش شروع می‌شود. چتر یادت نره ☂️");
                        break;
                    }
                }
                // 28 Dec (1.91): the models see nothing, but most people within ~30 km said «rain» or «snow» in the last 2 hours
                if (!modelRain) try {
                    JSONObject cr = new JSONObject(get("https://dl.v2fall.com/aw/rep?lat=" + String.format(Locale.US, "%.2f", o.getDouble("lat")) + "&lon=" + String.format(Locale.US, "%.2f", o.getDouble("lon"))));
                    JSONObject by = cr.optJSONObject("by"); int n = cr.optInt("n", 0);
                    int wetN = by == null ? 0 : by.optInt("rain", 0) + by.optInt("storm", 0) + by.optInt("snow", 0);
                    if (wetN >= 2 && wetN >= n * 0.6 && once(sp, "crowd", 3)) {
                        boolean sn = by.optInt("snow", 0) > by.optInt("rain", 0) + by.optInt("storm", 0);
                        notify(c, 711, (sn ? "❄️ مردم اطراف برف گزارش داده‌اند" : "🌧️ مردم اطراف باران گزارش داده‌اند") + where, fa(String.valueOf(wetN)) + " نفر در نزدیکی تو در ۲ ساعت اخیر گفته‌اند " + (sn ? "برف" : "باران") + " می‌آید، با اینکه مدل‌ها هنوز نشان نمی‌دهند. شاید به تو هم برسد.");
                    }
                } catch (Exception ignored) {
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
                // colour levels like the official warnings: yellow = be aware, orange = be prepared, red = take action.
                // one notice per hazard and level a day; a higher level later the same day is sent again
                String today = new SimpleDateFormat("yyyyMMdd", Locale.US).format(new Date());
                JSONArray hsn = hr.optJSONArray("snowfall"), hpr = hr.optJSONArray("precipitation");
                double snowSum = 0, rainMax = 0, rainSum = 0;
                boolean hail = false;
                for (int i = start; i < Math.min(ht.length(), start + 24); i++) {
                    if (hsn != null) snowSum += hsn.optDouble(i, 0);
                    if (hpr != null) { rainMax = Math.max(rainMax, hpr.optDouble(i, 0)); rainSum += hpr.optDouble(i, 0); }
                    int cc = hc.optInt(i); if (cc == 96 || cc == 99) hail = true;
                }
                int lw = gust >= 90 ? 3 : gust >= 70 ? 2 : gust >= 50 ? 1 : 0;
                int lh = tmax >= 46 ? 3 : tmax >= 42 ? 2 : tmax >= 38 ? 1 : 0;
                int lf = tmin <= -12 ? 3 : tmin <= -5 ? 2 : tmin <= 0 && t > 2 ? 1 : 0;
                int ls = snowSum >= 25 ? 3 : snowSum >= 10 ? 2 : (snowSum >= 2 || snow) ? 1 : 0;
                int lr = rainSum >= 50 || rainMax >= 20 ? 3 : rainSum >= 25 || rainMax >= 10 ? 2 : rainSum >= 10 ? 1 : 0;
                int lt = storm ? (hail ? 2 : 1) : 0;
                if (lt > 0) lvl(c, sp, today, "storm", lt, 703, "⛈️", "طوفان تندری" + (hail ? " و تگرگ" : ""), "Thunderstorm" + (hail ? " and hail" : ""), where,
                        "از حدود ساعت " + stormAt + " رعد و برق" + (hail ? " و تگرگ" : "") + "؛ در فضای باز و زیر درخت نمان.", "Thunder" + (hail ? " and hail" : "") + " from about " + stormAt + ":00; stay away from open ground and trees.");
                if (lw > 0) lvl(c, sp, today, "wind", lw, 704, "💨", "باد شدید", "Strong wind", where,
                        "تندباد تا " + fa(String.valueOf(Math.round(gust))) + " کیلومتر بر ساعت در ۲۴ ساعت آینده." + (lw >= 2 ? " از کنار درخت، داربست و تابلو دور بمان." : " اشیای روی بالکن را جمع کن."), "Gusts up to " + Math.round(gust) + " km/h in the next 24 h.");
                if (lh > 0) lvl(c, sp, today, "heat", lh, 705, "🌡️", "گرمای شدید", "Extreme heat", where,
                        "دما تا " + deg(tmax, F) + " می‌رسد. آب زیاد بنوش و ساعت ۱۱ تا ۱۶ در آفتاب نمان.", "Up to " + deg(tmax, F) + ". Drink plenty and avoid the sun 11:00–16:00.");
                if (lf > 0) lvl(c, sp, today, "frost", lf, 706, "❄️", "یخبندان", "Frost", where,
                        "دما تا " + deg(tmin, F) + " پایین می‌آید. مراقب لوله‌ها، گیاهان و جاده‌ی لغزنده باش.", "Down to " + deg(tmin, F) + ". Protect pipes and plants; roads may be icy.");
                if (ls > 0) lvl(c, sp, today, "snow", ls, 707, "🌨️", "برف", "Snow", where,
                        "حدود " + fa(String.valueOf(Math.round(snowSum))) + " سانتی‌متر برف در ۲۴ ساعت آینده." + (ls >= 2 ? " فقط در صورت ضرورت سفر کن؛ زنجیر چرخ همراه داشته باش." : " لباس گرم و زنجیر چرخ همراه داشته باش."), "About " + Math.round(snowSum) + " cm of snow in the next 24 h.");
                if (lr > 0) lvl(c, sp, today, "flood", lr, 708, "🌊", "بارش سنگین و سیلاب", "Heavy rain and floods", where,
                        "حدود " + fa(String.valueOf(Math.round(rainSum))) + " میلی‌متر بارش در ۲۴ ساعت آینده." + (lr >= 2 ? " از مسیل و رودخانه دور بمان." : ""), "About " + Math.round(rainSum) + " mm of rain in the next 24 h.");
            }
            // dust: the air-quality forecast for the next 24 hours (µg/m³)
            if (o.optBoolean("sev", true)) {
                try {
                    JSONObject dq = new JSONObject(get("https://air-quality-api.open-meteo.com/v1/air-quality?latitude=" + o.getDouble("lat") + "&longitude=" + o.getDouble("lon") + "&hourly=dust&forecast_days=2&timezone=auto"));
                    JSONArray du = dq.getJSONObject("hourly").getJSONArray("dust"), dtt = dq.getJSONObject("hourly").getJSONArray("time");
                    String nowD = new SimpleDateFormat("yyyy-MM-dd'T'HH", Locale.US).format(new Date());
                    double dmax = 0; String dAt = "";
                    for (int i = 0, n = 0; i < du.length() && n < 24; i++) { if (dtt.getString(i).compareTo(nowD) < 0) continue; n++; double v = du.optDouble(i, 0); if (v > dmax) { dmax = v; dAt = dtt.getString(i).substring(11, 13); } }
                    int ld = dmax >= 1000 ? 3 : dmax >= 500 ? 2 : dmax >= 200 ? 1 : 0;
                    String td = new SimpleDateFormat("yyyyMMdd", Locale.US).format(new Date());
                    if (ld > 0) lvl(c, sp, td, "dust", ld, 711, "🌪️", "گرد و خاک", "Dust storm", where,
                            "غلظت گرد و خاک تا " + fa(String.valueOf(Math.round(dmax))) + " میکروگرم (حدود ساعت " + fa(dAt) + "). پنجره‌ها را ببند و بیرون ماسک بزن." + (ld >= 2 ? " بیماران تنفسی بیرون نروند." : ""), "Dust up to " + Math.round(dmax) + " µg/m³ around " + dAt + ":00. Close windows and wear a mask outside.");
                } catch (Exception ignored) {
                }
            }
            String today2 = new SimpleDateFormat("yyyyMMdd", Locale.US).format(new Date());
            // it is raining now and stops within ~1.5 hours
            if (o.optBoolean("stop", true) && wet(code)) {
                JSONObject m = d.optJSONObject("minutely_15");
                JSONArray mp = m == null ? null : m.optJSONArray("precipitation");
                if (mp != null) for (int i = 1; i < Math.min(mp.length(), 7); i++) {
                    boolean dry = true;
                    for (int j = i; j < mp.length(); j++) if (mp.optDouble(j, 0) >= 0.03) { dry = false; break; } // 28 Dec: light rain (0.05 a quarter) is not «stopped»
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
            if (mode == 0 && o.optBoolean("sev", true)) {
                // tomorrow's forecast changed a lot since we last looked
                try {
                    String tk = dl.getJSONArray("time").getString(1);
                    double tmx = dl.getJSONArray("temperature_2m_max").optDouble(1);
                    int tpp = dl.getJSONArray("precipitation_probability_max").optInt(1, 0);
                    String mem = sp.getString("fcm_" + tk, "");
                    if (mem.isEmpty()) sp.edit().putString("fcm_" + tk, tmx + "," + tpp).apply();
                    else {
                        String[] pq = mem.split(",");
                        double d0 = tmx - Double.parseDouble(pq[0]);
                        int p0 = Integer.parseInt(pq[1]);
                        if ((Math.abs(d0) >= 4 || tpp - p0 >= 40) && once(sp, "fch" + tk, 30)) {
                            notify(c, 760, "🔄 پیش‌بینی فردا عوض شد" + where, (Math.abs(d0) >= 4 ? "بیشینه " + deg(Double.parseDouble(pq[0]), F) + " ← " + deg(tmx, F) + " " : "") + (tpp - p0 >= 40 ? "احتمال بارش " + fa(String.valueOf(p0)) + "٪ ← " + fa(String.valueOf(tpp)) + "٪" : ""));
                            sp.edit().putString("fcm_" + tk, tmx + "," + tpp).apply();
                        }
                    }
                } catch (Exception ignored) {
                }
                JSONArray hrh = hr.optJSONArray("relative_humidity_2m"), hws = hr.optJSONArray("wind_speed_10m");
                int hail = -1, fog = -1, drop = -1;
                for (int i = start; i < Math.min(ht.length(), start + 24); i++) {
                    int cc = hc.optInt(i);
                    if (hail < 0 && (cc == 96 || cc == 99)) hail = i;
                    int H = Integer.parseInt(ht.getString(i).substring(11, 13));
                    if (fog < 0 && hrh != null && hws != null && (H >= 21 || H <= 8) && hrh.optDouble(i, 0) >= 97 && hws.optDouble(i, 99) < 8) fog = i;
                    if (drop < 0 && i + 6 < ht.length() && htmp.optDouble(i, 0) - htmp.optDouble(i + 6, 0) >= 8) drop = i;
                }
                if (hail >= 0 && once(sp, "hail" + today2, 20)) notify(c, 761, "🧊 هشدار تگرگ" + where, "از حدود ساعت " + fa(ht.getString(hail).substring(11, 13)) + " رعد و برق همراه تگرگ پیش‌بینی می‌شود. ماشین را زیر سقف ببر.");
                if (fog >= 0 && once(sp, "fog" + today2, 20)) notify(c, 762, "🌫️ هشدار مه" + where, "از حدود ساعت " + fa(ht.getString(fog).substring(11, 13)) + " مه غلیظ محتمل است. با احتیاط و چراغ مه‌شکن رانندگی کن.");
                if (drop >= 0 && once(sp, "drop" + today2, 20)) notify(c, 763, "📉 افت ناگهانی دما" + where, "از حدود ساعت " + fa(ht.getString(drop).substring(11, 13)) + " دما ظرف ۶ ساعت " + fa(String.valueOf(Math.round(htmp.optDouble(drop) - htmp.optDouble(drop + 6)))) + " درجه پایین می‌آید (احتمالاً عبور جبهه‌ی سرد). لباس گرم همراه داشته باش.");
            }
            // commute: an hour before leaving / returning, warn if rain is likely around that time
            JSONArray cm = o.optJSONArray("cm");
            if (mode == 0 && cm != null) {
                JSONArray hp = hr.optJSONArray("precipitation_probability");
                Calendar now = Calendar.getInstance();
                for (int q = 0; q < cm.length() && hp != null; q++) {
                    String[] hm = cm.optString(q, "").split(":");
                    if (hm.length < 2) continue;
                    Calendar k = Calendar.getInstance();
                    k.set(Calendar.HOUR_OF_DAY, Integer.parseInt(hm[0]));
                    k.set(Calendar.MINUTE, Integer.parseInt(hm[1]));
                    long lead = k.getTimeInMillis() - now.getTimeInMillis();
                    if (lead < 20 * 60000L || lead > 100 * 60000L) continue;
                    String ck = new SimpleDateFormat("yyyy-MM-dd'T'HH", Locale.US).format(k.getTime());
                    int pp = 0;
                    for (int i = 0; i < ht.length(); i++) {
                        String hs2 = ht.getString(i).substring(0, 13);
                        if (hs2.compareTo(ck) >= 0 && pp == 0) { pp = Math.max(hp.optInt(i, 0), i + 1 < hp.length() ? hp.optInt(i + 1, 0) : 0); break; }
                    }
                    if (pp >= 50 && once(sp, "cm" + q + today2, 20))
                        notify(c, 740 + q, (q == 0 ? "🚌 مسیر رفت" : "🏠 مسیر برگشت") + where, "احتمال بارش حدود ساعت " + fa(cm.optString(q)) + " · " + fa(String.valueOf(pp)) + "٪ · چتر یادت نره ☂️");
                }
            }
            // severe weather for the user's other cities (one request each, once per kind per day)
            JSONArray more = o.optJSONArray("more");
            if (mode == 0 && more != null && o.optBoolean("sev", true)) for (int m = 0; m < Math.min(4, more.length()); m++) {
                JSONObject mc = more.optJSONObject(m);
                if (mc == null) continue;
                try {
                    String mu = "https://api.open-meteo.com/v1/forecast?latitude=" + mc.getDouble("lat") + "&longitude=" + mc.getDouble("lon") + "&hourly=temperature_2m,weather_code,wind_gusts_10m&forecast_hours=24&timezone=auto";
                    if (!key.isEmpty()) mu = mu.replace("https://api.", "https://customer-api.") + "&apikey=" + key;
                    JSONObject md = new JSONObject(get(mu)).getJSONObject("hourly");
                    JSONArray mt = md.getJSONArray("temperature_2m"), mw = md.getJSONArray("weather_code"), mg = md.getJSONArray("wind_gusts_10m");
                    double g = 0, tx = -99, tn = 99;
                    boolean st = false, sn = false;
                    for (int i = 0; i < mt.length(); i++) {
                        g = Math.max(g, mg.optDouble(i, 0)); tx = Math.max(tx, mt.optDouble(i, 0)); tn = Math.min(tn, mt.optDouble(i, 0));
                        int cc = mw.optInt(i); if (cc >= 95) st = true; if (cc == 75 || cc == 86) sn = true;
                    }
                    String nm = " " + mc.optString("n", ""), kk = "m" + m + mc.optString("n") + today2;
                    if (st && once(sp, "st" + kk, 20)) notify(c, 750 + m * 5, "⛈️ هشدار رعد و برق" + nm, "در ۲۴ ساعت آینده احتمال رعد و برق هست.");
                    if (g >= 60 && once(sp, "wi" + kk, 20)) notify(c, 751 + m * 5, "💨 هشدار باد شدید" + nm, "تندباد تا " + fa(String.valueOf(Math.round(g))) + " کیلومتر بر ساعت در ۲۴ ساعت آینده. اشیای روی بالکن را جمع کن.");
                    if (tx >= 40 && once(sp, "he" + kk, 20)) notify(c, 752 + m * 5, "🌡️ هشدار گرمای شدید" + nm, "دما تا " + deg(tx, F) + " می‌رسد. آب زیاد بنوش و ساعت ۱۱ تا ۱۶ در آفتاب نمان.");
                    if (tn <= 0 && once(sp, "fr" + kk, 20)) notify(c, 753 + m * 5, "❄️ هشدار یخبندان" + nm, "دما تا " + deg(tn, F) + " پایین می‌آید. مراقب لوله‌ها، گیاهان و جاده‌ی لغزنده باش.");
                    if (sn && once(sp, "sn" + kk, 20)) notify(c, 754 + m * 5, "🌨️ هشدار برف سنگین" + nm, "در ۲۴ ساعت آینده بارش برف سنگین پیش‌بینی می‌شود. زنجیر چرخ و لباس گرم همراه داشته باش.");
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
                NotificationChannel ch = new NotificationChannel("aw_bar", EN ? "Temperature in status bar" : "دما در نوار وضعیت", NotificationManager.IMPORTANCE_LOW);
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
                    .setContentText("↑" + w.optString("hi") + "  ↓" + w.optString("lo") + (EN ? "  · feels " : "  · احساس ") + w.optString("feels"))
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
    static void saveDays(Context c, String json) {
        try {
            SharedPreferences sp = c.getSharedPreferences("mg", Context.MODE_PRIVATE);
            JSONObject w = new JSONObject(sp.getString("wx", "{}"));
            w.put("days", new JSONArray(json));
            sp.edit().putString("wx", w.toString()).apply();
            WxWidget.updateAll(c);
        } catch (Exception ignored) {
        }
    }

    static void saveFromApp(Context c, String json) {
        try {
            JSONObject w = new JSONObject(json);
            w.put("upd", System.currentTimeMillis());
            try { JSONObject old = new JSONObject(c.getSharedPreferences("mg", Context.MODE_PRIVATE).getString("wx", "{}")); if (!w.has("days") && old.has("days")) w.put("days", old.get("days")); } catch (Exception ignored) { }
            c.getSharedPreferences("mg", Context.MODE_PRIVATE).edit().putString("wx", w.toString()).apply();
            WxWidget.updateAll(c);
            statusBar(c, cfg(c), w);
        } catch (Exception ignored) {
        }
    }
}
