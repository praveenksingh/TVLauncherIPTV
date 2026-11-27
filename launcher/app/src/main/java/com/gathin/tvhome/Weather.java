package com.gathin.tvhome;

import android.app.Activity;
import android.app.ActivityManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import android.os.Environment;
import android.os.StatFs;
import android.util.Log;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

/**
 * Weather, place and clocks: the data behind the line under the home clock, the Control Center's weather card
 * and footer, and the Today page.
 *
 * Place: either automatic (the approximate city of this internet connection, looked up at ipwho.is) or one the
 * owner picked (searched by name through Open-Meteo's geocoder). Weather: Open-Meteo, free and keyless; only the
 * latitude and longitude are sent. Everything is fetched when the home screen comes to the front and the last
 * copy is older than 30 minutes, kept in preferences, and shown from there meanwhile.
 */
final class Weather {

    private static final String TAG = "Weather";
    private static final String PREFS = "tvhome";
    private static final long MAX_AGE_MS = 30 * 60_000;
    private static final String SEP = "   ·   ";

    /** One slot of forecast: a label ("3 PM", "Thu"), a WeatherIcon kind, and one or two temperatures. */
    static final class Slot {
        final String label;
        final int kind, hi, lo;

        Slot(String label, int kind, int hi, int lo) {
            this.label = label;
            this.kind = kind;
            this.hi = hi;
            this.lo = lo;
        }
    }

    /** A place offered by the location search: the short name that is saved, and a fuller one for the list. */
    static final class Place {
        final String name, full;
        final double lat, lon;

        Place(String name, String full, double lat, double lon) {
            this.name = name;
            this.full = full;
            this.lat = lat;
            this.lon = lon;
        }
    }

    private final Activity activity;
    private final float dp;
    private final ImageView nowIcon;
    private final TextView now, alert;
    private final LinearLayout homeLine;
    private final List<TextView> inks = new ArrayList<>();
    private volatile boolean fetching;
    private Runnable onUpdate;

    Weather(Activity activity, FrameLayout root) {
        this.activity = activity;
        dp = activity.getResources().getDisplayMetrics().density;
        SharedPreferences p = prefs();
        if (!p.getBoolean("loc_pinned", false)) {
            // First run (or first run of this version): the place in config.xml, pinned. Automatic stays a choice
            // in the place picker; on this network it resolved to a neighbouring town.
            p.edit().putBoolean("loc_pinned", true).remove("wx_at2").putString("loc_mode", "manual")
                    .putString("loc_lat", activity.getString(R.string.weather_latitude).trim())
                    .putString("loc_lon", activity.getString(R.string.weather_longitude).trim())
                    .putString("loc_name", activity.getString(R.string.weather_place).trim()).apply();
        }
        if (!p.contains("clocks")) {
            p.edit().putString("clocks", activity.getString(R.string.second_clock_zone).trim()).apply();
        }

        // Under the clock: current conditions, then the warning line.
        homeLine = new LinearLayout(activity);
        homeLine.setOrientation(LinearLayout.VERTICAL);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.START);
        lp.setMargins(px(60), px(108), 0, 0);
        root.addView(homeLine, lp);
        LinearLayout row = new LinearLayout(activity);
        row.setGravity(Gravity.CENTER_VERTICAL);
        nowIcon = new ImageView(activity);
        row.addView(nowIcon, new LinearLayout.LayoutParams(px(24), px(24)));
        now = text(15, 0xF2FFFFFF);
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(-2, -2);
        nlp.setMarginStart(px(8));
        row.addView(now, nlp);
        homeLine.addView(row);
        alert = text(12, 0xFFFFC857);
        alert.setPadding(px(2), px(4), 0, 0);
        homeLine.addView(alert);
        showSaved();
    }

    /** Called (on the main thread) after new data arrives, so open cards can redraw. */
    void setOnUpdate(Runnable r) {
        onUpdate = r;
    }

    /** The line under the clock fades with the rest of the home screen (quiet mode, side pages). */
    void setHidden(boolean hidden, long ms) {
        homeLine.animate().alpha(hidden ? 0f : 1f).setDuration(ms).start();
    }

    /** Call from onResume. `force` ignores the 30-minute age (after the place changes). */
    /** Lite mode: the weather line is removed from the home screen and nothing is fetched. */
    void setLite(boolean lite) {
        homeLine.setVisibility(lite ? android.view.View.GONE : android.view.View.VISIBLE);
    }

    void refresh(boolean force) {
        if (fetching || MainActivity.lite(prefs())) return;
        if (!force && System.currentTimeMillis() - prefs().getLong("wx_at2", 0) < MAX_AGE_MS) return;
        fetching = true;
        Ui.work(() -> {
            try {
                if ("auto".equals(prefs().getString("loc_mode", "auto"))) locate();
                SharedPreferences.Editor e = prefs().edit();
                fetchWeather(e);
                e.putLong("wx_at2", System.currentTimeMillis()).apply();
            } catch (Exception ex) {
                Log.w(TAG, "weather fetch failed: " + ex);
            } finally {
                fetching = false;
                activity.runOnUiThread(() -> {
                    showSaved();
                    if (onUpdate != null) onUpdate.run();
                });
            }
        });
    }

    // ---- place -----------------------------------------------------------------------------------

    /** Automatic place: the approximate city of this internet connection. Keeps the saved place on failure. */
    private void locate() {
        try {
            JSONObject j = new JSONObject(get("https://ipwho.is/"));
            if (!j.optBoolean("success", false)) return;
            prefs().edit().putString("loc_lat", String.valueOf(j.getDouble("latitude")))
                    .putString("loc_lon", String.valueOf(j.getDouble("longitude")))
                    .putString("loc_name", j.optString("city", "Here")).commit();
        } catch (Exception ex) {
            Log.w(TAG, "automatic place failed: " + ex);
        }
    }

    static boolean isAutomatic(Context c) {
        return "auto".equals(Profiles.prefs(c).getString("loc_mode", "auto"));
    }

    static void useAutomatic(Context c) {
        Profiles.prefs(c).edit().putString("loc_mode", "auto").apply();
    }

    static void usePlace(Context c, Place p) {
        Profiles.prefs(c).edit().putString("loc_mode", "manual")
                .putString("loc_lat", String.valueOf(p.lat)).putString("loc_lon", String.valueOf(p.lon))
                .putString("loc_name", p.name).apply();
    }

    /** Up to five places matching a name. Network call: run it off the main thread. */
    static List<Place> search(String name) throws Exception {
        List<Place> out = new ArrayList<>();
        JSONObject j = new JSONObject(get("https://geocoding-api.open-meteo.com/v1/search?count=5&name="
                + URLEncoder.encode(name.trim(), "UTF-8")));
        JSONArray r = j.optJSONArray("results");
        for (int i = 0; r != null && i < r.length(); i++) {
            JSONObject o = r.getJSONObject(i);
            String label = o.getString("name"), region = o.optString("admin1", ""), country = o.optString("country_code", "");
            out.add(new Place(label, label + (region.isEmpty() ? "" : ", " + region) + (country.isEmpty() ? "" : ", " + country),
                    o.getDouble("latitude"), o.getDouble("longitude")));
        }
        return out;
    }

    // ---- weather ---------------------------------------------------------------------------------

    private boolean fahrenheit() {
        return !"celsius".equalsIgnoreCase(activity.getString(R.string.weather_unit).trim());
    }

    private void fetchWeather(SharedPreferences.Editor e) throws Exception {
        SharedPreferences p = prefs();
        JSONObject j = new JSONObject(get("https://api.open-meteo.com/v1/forecast?latitude=" + p.getString("loc_lat", "0")
                + "&longitude=" + p.getString("loc_lon", "0")
                + "&current=temperature_2m,weather_code,is_day"
                + "&daily=temperature_2m_max,temperature_2m_min,weather_code,sunrise,sunset"
                + "&hourly=temperature_2m,precipitation_probability,weather_code,is_day"
                + "&forecast_days=5&timezone=auto&temperature_unit=" + (fahrenheit() ? "fahrenheit" : "celsius")));
        JSONObject cur = j.getJSONObject("current"), daily = j.getJSONObject("daily"), hourly = j.getJSONObject("hourly");
        JSONArray times = hourly.getJSONArray("time"), codes = hourly.getJSONArray("weather_code"),
                prob = hourly.getJSONArray("precipitation_probability"), temps = hourly.getJSONArray("temperature_2m"),
                light = hourly.getJSONArray("is_day");
        JSONArray days = daily.getJSONArray("time"), hi = daily.getJSONArray("temperature_2m_max"),
                lo = daily.getJSONArray("temperature_2m_min"), dcodes = daily.getJSONArray("weather_code");

        e.putInt("wx_temp", (int) Math.round(cur.getDouble("temperature_2m")))
                .putInt("wx_kind", WeatherIcon.kindOf(cur.getInt("weather_code")) + (cur.optInt("is_day", 1) == 0 ? WeatherIcon.NIGHT : 0))
                .putInt("wx_hi", (int) Math.round(hi.getDouble(0))).putInt("wx_lo", (int) Math.round(lo.getDouble(0)));

        String hourNow = cur.getString("time").substring(0, 13), warn = "";
        StringBuilder hs = new StringBuilder();
        int bestProb = 0;
        for (int i = 0; i < times.length(); i++) {
            if (!times.getString(i).startsWith(hourNow)) continue;
            // The coming hours, starting with the next full hour.
            for (int k = i + 1; k < Math.min(i + 9, times.length()); k++) {
                if (hs.length() > 0) hs.append(';');
                hs.append(clock(times.getString(k))).append(',')
                        .append(WeatherIcon.kindOf(codes.getInt(k)) + (light.optInt(k, 1) == 0 ? WeatherIcon.NIGHT : 0))
                        .append(',').append(Math.round(temps.getDouble(k))).append(",0");
            }
            // Rain, snow or storms in the next 6 hours.
            for (int k = i; k < Math.min(i + 6, times.length()); k++) {
                int kind = WeatherIcon.kindOf(codes.getInt(k)), pr = prob.isNull(k) ? 0 : prob.getInt(k);
                if (kind == WeatherIcon.STORM) {
                    warn = "Storms possible around " + clock(times.getString(k));
                    break;
                }
                if (pr >= 50 && pr > bestProb) {
                    bestProb = pr;
                    warn = (kind == WeatherIcon.SNOW ? "Snow" : "Rain") + " likely around " + clock(times.getString(k))
                            + " (" + pr + "%)";
                }
            }
            break;
        }
        e.putString("wx_hours", hs.toString()).putString("wx_alert", warn);

        // The coming days. Each day's icon is its most common weather between 7 AM and 7 PM.
        SimpleDateFormat in = new SimpleDateFormat("yyyy-MM-dd", Locale.US), out = new SimpleDateFormat("EEE", Locale.US);
        StringBuilder ds = new StringBuilder();
        for (int d = 1; d < days.length(); d++) {
            String day = days.getString(d);
            int[] count = new int[7];
            for (int i = 0; i < times.length(); i++) {
                String t = times.getString(i);
                if (!t.startsWith(day)) continue;
                int hour = Integer.parseInt(t.substring(11, 13));
                if (hour >= 7 && hour <= 19) count[WeatherIcon.kindOf(codes.getInt(i))]++;
            }
            int best = WeatherIcon.kindOf(dcodes.getInt(d));
            for (int k = 0; k < count.length; k++) if (count[k] > count[best]) best = k;
            if (ds.length() > 0) ds.append(';');
            ds.append(d == 1 ? "Tomorrow" : out.format(in.parse(day))).append(',').append(best).append(',')
                    .append(Math.round(hi.getDouble(d))).append(',').append(Math.round(lo.getDouble(d)));
        }
        e.putString("wx_days", ds.toString());
        e.putString("wx_sun", "Sun  " + clock(daily.getJSONArray("sunrise").getString(0)) + "  –  "
                + clock(daily.getJSONArray("sunset").getString(0)));
    }

    /** "2026-11-25T17:32" -> "5:32 PM" (":00" dropped). */
    private static String clock(String iso) {
        int h = Integer.parseInt(iso.substring(11, 13)), m = Integer.parseInt(iso.substring(14, 16));
        String ap = h < 12 ? "AM" : "PM";
        int h12 = h % 12 == 0 ? 12 : h % 12;
        return m == 0 ? h12 + " " + ap : String.format(Locale.US, "%d:%02d %s", h12, m, ap);
    }

    // ---- what the cards read ---------------------------------------------------------------------

    boolean hasData() {
        return prefs().contains("wx_temp");
    }

    int temp() {
        return prefs().getInt("wx_temp", 0);
    }

    int kind() {
        return prefs().getInt("wx_kind", 0);
    }

    int high() {
        return prefs().getInt("wx_hi", 0);
    }

    int low() {
        return prefs().getInt("wx_lo", 0);
    }

    String place() {
        return prefs().getString("loc_name", "");
    }

    String warning() {
        return prefs().getString("wx_alert", "");
    }

    List<Slot> hours() {
        return slots(prefs().getString("wx_hours", ""));
    }

    List<Slot> days() {
        return slots(prefs().getString("wx_days", ""));
    }

    private static List<Slot> slots(String saved) {
        List<Slot> out = new ArrayList<>();
        for (String s : saved.split(";")) {
            String[] f = s.split(",");
            if (f.length != 4) continue;
            try {
                out.add(new Slot(f[0], Integer.parseInt(f[1]), Integer.parseInt(f[2]), Integer.parseInt(f[3])));
            } catch (NumberFormatException ignored) {
            }
        }
        return out;
    }

    // ---- clocks ----------------------------------------------------------------------------------

    /** World clocks the owner can switch on: a short label and a tz database name. */
    static final String[][] CLOCKS = {
            {"India", "Asia/Kolkata"}, {"London", "Europe/London"}, {"New York", "America/New_York"},
            {"Chicago", "America/Chicago"}, {"Los Angeles", "America/Los_Angeles"}, {"Toronto", "America/Toronto"},
            {"Paris", "Europe/Paris"}, {"Dubai", "Asia/Dubai"}, {"Singapore", "Asia/Singapore"},
            {"Hong Kong", "Asia/Hong_Kong"}, {"Tokyo", "Asia/Tokyo"}, {"Sydney", "Australia/Sydney"}};

    static List<String> clockZones(Context c) {
        String saved = Profiles.prefs(c).getString("clocks", "");
        List<String> out = new ArrayList<>();
        for (String z : saved.split(",")) if (!z.trim().isEmpty()) out.add(z.trim());
        return out;
    }

    /** As many clocks as fit on one line at the foot of the Control Center. */
    static final int MAX_CLOCKS = 3;

    static void toggleClock(Context c, String zone) {
        List<String> z = clockZones(c);
        if (!z.remove(zone) && z.size() < MAX_CLOCKS) z.add(zone);
        Profiles.prefs(c).edit().putString("clocks", String.join(",", z)).apply();
    }

    /** "India 3:18 AM Thu   ·   London 9:48 PM Wed" for the clocks that are switched on. */
    String clocksLine() {
        StringBuilder sb = new StringBuilder();
        List<String> zones = clockZones(activity);
        String today = new SimpleDateFormat("EEE", Locale.US).format(new Date());
        for (String zone : zones.subList(0, Math.min(MAX_CLOCKS, zones.size()))) {
            String label = zone;
            for (String[] c : CLOCKS) if (c[1].equals(zone)) label = c[0];
            SimpleDateFormat f = new SimpleDateFormat("h:mm a EEE", Locale.US);
            f.setTimeZone(TimeZone.getTimeZone(zone));
            if (sb.length() > 0) sb.append(SEP);
            // The weekday only when it differs from the day here, which keeps three clocks on one line.
            String t = f.format(new Date());
            sb.append(label).append("  ").append(t.endsWith(today) ? t.substring(0, t.length() - 4) : t);
        }
        return sb.toString();
    }

    /** Clocks, sun times and device status as lines of text, for the Control Center's footer. */
    String deviceStatus() {
        StringBuilder sb = new StringBuilder();
        try {
            ConnectivityManager cm = (ConnectivityManager) activity.getSystemService(Context.CONNECTIVITY_SERVICE);
            NetworkInfo ni = cm.getActiveNetworkInfo();
            boolean online = ni != null && ni.isConnected();
            if (ni != null && ni.getType() == ConnectivityManager.TYPE_WIFI) {
                WifiInfo wi = ((WifiManager) activity.getApplicationContext().getSystemService(Context.WIFI_SERVICE))
                        .getConnectionInfo();
                String ssid = wi == null ? "" : String.valueOf(wi.getSSID()).replace("\"", "");
                sb.append("Wi-Fi").append(ssid.isEmpty() || ssid.contains("unknown") ? "" : " " + ssid);
            } else {
                sb.append(ni != null ? "Ethernet" : "No network");
            }
            if (!online) sb.append("  ·  Offline");          // being online is the normal case and goes unsaid
            StatFs fs = new StatFs(Environment.getDataDirectory().getPath());
            sb.append("  ·  ").append(String.format(Locale.US, "%.1f GB free", fs.getAvailableBytes() / 1e9));
            ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
            ((ActivityManager) activity.getSystemService(Context.ACTIVITY_SERVICE)).getMemoryInfo(mi);
            sb.append("  ·  ").append("RAM ").append(mi.availMem / (1024 * 1024)).append(" MB free");
        } catch (Exception e) {
            Log.w(TAG, "status failed: " + e);
        }
        return sb.toString();
    }

    // ---- the line under the home clock -----------------------------------------------------------

    private void showSaved() {
        boolean has = hasData();
        String line = has ? temp() + "°   " + WeatherIcon.name(kind()) + (place().isEmpty() ? "" : SEP + place()) : "";
        now.setText(line);
        nowIcon.setImageDrawable(has ? new WeatherIcon(kind()) : null);
        ((View) now.getParent()).setVisibility(has ? View.VISIBLE : View.GONE);
        String warn = warning();
        alert.setText(warn);
        alert.setVisibility(warn.isEmpty() ? View.GONE : View.VISIBLE);
    }

    /**
     * Picks each text's colour from the wallpaper behind it (white on dark areas, near-black on bright ones).
     * `small` is the wallpaper scaled down; `extra` are other home-screen texts to treat the same way.
     */
    void applyContrast(android.graphics.Bitmap small, View root, TextView... extra) {
        List<TextView> all = new ArrayList<>(inks);
        all.addAll(Arrays.asList(extra));
        int[] rootAt = new int[2], at = new int[2];
        root.getLocationOnScreen(rootAt);
        float rw = Math.max(1, root.getWidth()), rh = Math.max(1, root.getHeight());
        for (TextView v : all) {
            if (v == alert || v.getWidth() == 0) continue;      // the warning keeps its amber
            v.getLocationOnScreen(at);
            int x0 = clamp((int) ((at[0] - rootAt[0]) / rw * small.getWidth()), small.getWidth());
            int x1 = clamp((int) ((at[0] - rootAt[0] + v.getWidth()) / rw * small.getWidth()), small.getWidth());
            int y0 = clamp((int) ((at[1] - rootAt[1]) / rh * small.getHeight()), small.getHeight());
            int y1 = clamp((int) ((at[1] - rootAt[1] + v.getHeight()) / rh * small.getHeight()), small.getHeight());
            double sum = 0;
            int n = 0;
            for (int y = y0; y <= y1; y++) {
                for (int x = x0; x <= x1; x++) {
                    int c = small.getPixel(x, y);
                    sum += (0.2126 * (c >> 16 & 0xff) + 0.7152 * (c >> 8 & 0xff) + 0.0722 * (c & 0xff)) / 255.0;
                    n++;
                }
            }
            // The home screen darkens the photo: about 70% at the top, 20% in the middle, 40% at the bottom.
            float fy = (y0 + y1) / 2f / small.getHeight();
            float scrim = fy < 0.5f ? 0.70f - fy * 1.0f : 0.20f + (fy - 0.5f) * 0.40f;
            boolean bright = sum / Math.max(1, n) * (1 - scrim) > 0.52;
            int alpha = v.getCurrentTextColor() & 0xFF000000;
            v.setTextColor(alpha | (bright ? 0x101216 : 0xFFFFFF));
            v.setShadowLayer(bright ? 6f : 8f, 0f, 1f, bright ? 0x59FFFFFF : 0x99000000);
        }
    }

    private static int clamp(int v, int size) {
        return Math.max(0, Math.min(size - 1, v));
    }

    // ---- plumbing --------------------------------------------------------------------------------

    private TextView text(int sp, int color) {
        TextView v = new TextView(activity);
        v.setTextColor(color);
        v.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        v.setLetterSpacing(0.04f);
        v.setShadowLayer(8f, 0f, 1f, 0x99000000);
        inks.add(v);
        return v;
    }

    private int px(int d) {
        return (int) (d * dp);
    }

    static String get(String address) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(address).openConnection();
        c.setConnectTimeout(10_000);
        c.setReadTimeout(10_000);
        c.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android TV) tvhome");
        try (InputStream in = c.getInputStream()) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n);
            return out.toString("UTF-8");
        } finally {
            c.disconnect();
        }
    }

    private SharedPreferences prefs() {
        return Profiles.prefs(activity);
    }
}
