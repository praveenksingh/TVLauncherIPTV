package com.gathin.tvhome;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Subtitles for films and episodes that have none, from OpenSubtitles (opensubtitles.com, REST API v1). The viewer
 * types their own API key, and if they like their username and password, into IPTV Settings on the TV; they are kept
 * only in this app's private storage on the stick and sent only to OpenSubtitles. A subtitle downloaded once is
 * kept on the stick for that film or episode, so it never costs a second download (free accounts get about 20 a day,
 * 5 without signing in).
 */
final class OpenSubs {
    private OpenSubs() {
    }

    private static final String TAG = "OpenSubs";
    private static final String BASE = "https://api.opensubtitles.com/api/v1";
    /** OpenSubtitles asks every app to name itself. */
    private static final String AGENT = "TVHome v1.0";

    private static SharedPreferences prefs(Context c) {
        return c.getApplicationContext().getSharedPreferences("opensubs", Context.MODE_PRIVATE);
    }

    static boolean ready(Context c) {
        return !prefs(c).getString("key", "").trim().isEmpty();
    }

    static boolean signedIn(Context c) {
        return !prefs(c).getString("user", "").isEmpty() && !prefs(c).getString("pass", "").isEmpty();
    }

    /** Saves what the viewer typed; an empty username or password leaves the account out (5 downloads a day). */
    static void save(Context c, String key, String user, String pass) {
        prefs(c).edit().putString("key", key.trim()).putString("user", user.trim()).putString("pass", pass)
                .remove("token").remove("token_at").apply();
    }

    /** As typed on the settings page: an empty box keeps what was saved (the key and password are never shown again). */
    static void saveTyped(Context c, String key, String user, String pass) {
        SharedPreferences p = prefs(c);
        save(c, key.isEmpty() ? p.getString("key", "") : key, user.isEmpty() ? p.getString("user", "") : user,
                pass.isEmpty() ? p.getString("pass", "") : pass);
    }

    static void forget(Context c) {
        prefs(c).edit().clear().apply();
    }

    /** One subtitle that matched: {file id, its name, how many downloaded it, "hi" when it is for the hard of hearing}. */
    static List<String[]> search(Context c, String title, String year, int season, int episode, String lang) throws Exception {
        StringBuilder q = new StringBuilder(BASE + "/subtitles?order_by=download_count&languages=")
                .append(URLEncoder.encode(lang.isEmpty() ? "en" : lang, "UTF-8"))
                .append("&query=").append(URLEncoder.encode(title, "UTF-8"));
        if (season > 0 && episode > 0) q.append("&type=episode&season_number=").append(season).append("&episode_number=").append(episode);
        else {
            q.append("&type=movie");
            if (year != null && year.matches("\\d{4}")) q.append("&year=").append(year);
        }
        JSONArray data = new JSONObject(call(c, "GET", q.toString(), null, false)).optJSONArray("data");
        List<String[]> out = new ArrayList<>();
        for (int i = 0; data != null && i < data.length() && out.size() < 12; i++) {
            JSONObject at = data.getJSONObject(i).optJSONObject("attributes");
            if (at == null) continue;
            JSONArray files = at.optJSONArray("files");
            JSONObject f = files == null || files.length() == 0 ? null : files.optJSONObject(0);
            if (f == null) continue;
            String name = at.optString("release", "");
            if (name.isEmpty()) name = f.optString("file_name", "Subtitle");
            out.add(new String[]{String.valueOf(f.optLong("file_id")), name, String.valueOf(at.optInt("download_count")),
                    at.optBoolean("hearing_impaired") ? "hi" : ""});
        }
        return out;
    }

    /** The subtitle kept on the stick for a film or episode (by its key), or null. */
    static File saved(Context c, String itemKey) {
        File f = file(c, itemKey);
        return f.exists() && f.length() > 0 ? f : null;
    }

    private static File file(Context c, String itemKey) {
        File dir = new File(c.getFilesDir(), "subs");
        if (!dir.exists()) dir.mkdirs();
        return new File(dir, itemKey.replaceAll("[^A-Za-z0-9._-]", "_") + ".srt");
    }

    /**
     * Downloads one subtitle and keeps it for `itemKey`. Returns the file, or throws with words for the viewer (the
     * day's downloads used up, the key refused). Network: off the main thread.
     */
    static File download(Context c, String fileId, String itemKey) throws Exception {
        JSONObject r = new JSONObject(call(c, "POST", BASE + "/download", new JSONObject().put("file_id", Long.parseLong(fileId)).toString(), true));
        String link = r.optString("link", "");
        if (link.isEmpty()) {
            String why = r.optString("message", "");
            throw new Exception(why.isEmpty() ? "OpenSubtitles gave no file" : why);
        }
        byte[] body = get(link);
        if (body.length == 0) throw new Exception("The subtitle file was empty");
        File out = file(c, itemKey);
        try (OutputStream o = new FileOutputStream(out)) {
            o.write(body);
        }
        Log.i(TAG, "subtitle kept; downloads left today: " + r.optInt("remaining", -1));
        return out;
    }

    /** Checks the key (and the account) and says how it stands: "Signed in · 20 downloads a day" or what is wrong. */
    static String check(Context c) {
        try {
            if (!signedIn(c)) {
                call(c, "GET", BASE + "/infos/formats", null, false);
                return "Key works   ·   about 5 downloads a day without an account";
            }
            String token = token(c, true);
            JSONObject u = new JSONObject(call(c, "GET", BASE + "/infos/user", null, true)).optJSONObject("data");
            int allowed = u == null ? -1 : u.optInt("allowed_downloads", -1), left = u == null ? -1 : u.optInt("remaining_downloads", -1);
            return token.isEmpty() ? "Signed in" : "Signed in   ·   " + (left >= 0 ? left + " of " + allowed + " downloads left today" : "ready");
        } catch (Exception e) {
            return e.getMessage() == null ? "Could not reach OpenSubtitles" : e.getMessage();
        }
    }

    /** The account's token, signing in again when there is none or it is over 12 hours old. "" without an account. */
    private static String token(Context c, boolean fresh) throws Exception {
        SharedPreferences p = prefs(c);
        if (!signedIn(c)) return "";
        String have = p.getString("token", "");
        if (!fresh && !have.isEmpty() && System.currentTimeMillis() - p.getLong("token_at", 0) < 12 * 3600_000L) return have;
        JSONObject r = new JSONObject(call(c, "POST", BASE + "/login",
                new JSONObject().put("username", p.getString("user", "")).put("password", p.getString("pass", "")).toString(), false));
        String t = r.optString("token", "");
        if (t.isEmpty()) throw new Exception("OpenSubtitles did not accept the username or password");
        p.edit().putString("token", t).putLong("token_at", System.currentTimeMillis()).apply();
        return t;
    }

    private static String call(Context c, String method, String address, String json, boolean withToken) throws Exception {
        HttpURLConnection h = (HttpURLConnection) new URL(address).openConnection();
        h.setConnectTimeout(10_000);
        h.setReadTimeout(15_000);
        h.setRequestMethod(method);
        h.setRequestProperty("Api-Key", prefs(c).getString("key", "").trim());
        h.setRequestProperty("User-Agent", AGENT);
        h.setRequestProperty("Accept", "application/json");
        if (withToken) {
            String t = token(c, false);
            if (!t.isEmpty()) h.setRequestProperty("Authorization", "Bearer " + t);
        }
        if (json != null) {
            h.setDoOutput(true);
            h.setRequestProperty("Content-Type", "application/json");
            try (OutputStream o = h.getOutputStream()) {
                o.write(json.getBytes("UTF-8"));
            }
        }
        int code = h.getResponseCode();
        InputStream in = code >= 400 ? h.getErrorStream() : h.getInputStream();
        String body = in == null ? "" : new String(read(in), "UTF-8");
        h.disconnect();
        if (code == 401 || code == 403) throw new Exception("OpenSubtitles refused the key or the account");
        if (code == 406 || code == 429) {
            String why = "";
            try {
                why = new JSONObject(body).optString("message", "");
            } catch (Exception ignored) {
            }
            throw new Exception(why.isEmpty() ? "Today's subtitle downloads are used up" : why);
        }
        if (code >= 400) throw new Exception("OpenSubtitles answered " + code);
        return body;
    }

    private static byte[] get(String address) throws Exception {
        HttpURLConnection h = (HttpURLConnection) new URL(address).openConnection();
        h.setConnectTimeout(10_000);
        h.setReadTimeout(20_000);
        h.setRequestProperty("User-Agent", AGENT);
        try (InputStream in = h.getInputStream()) {
            return read(in);
        } finally {
            h.disconnect();
        }
    }

    private static byte[] read(InputStream in) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] b = new byte[16384];
        for (int n; (n = in.read(b)) > 0 && out.size() < 5_000_000; ) out.write(b, 0, n);
        return out.toByteArray();
    }

    /** The two-letter code OpenSubtitles uses for a language name or code ("english" → "en"). */
    static String code(String lang) {
        if (lang == null || lang.isEmpty()) return "en";
        String l = lang.toLowerCase(Locale.US);
        if (l.length() == 2) return l;
        for (Locale loc : Locale.getAvailableLocales())
            if (loc.getDisplayLanguage(Locale.US).equalsIgnoreCase(l) || l.equals(loc.getISO3Language())) return loc.getLanguage();
        return "en";
    }
}
