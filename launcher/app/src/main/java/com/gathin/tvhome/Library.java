package com.gathin.tvhome;

import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The viewer's own lists: titles on the watchlist, liked, and watched. Kept on the stick only. Each title is
 * stored with its genres, which is what recommendations are drawn from.
 */
final class Library {

    static final int WATCHLIST = 1, LIKED = 2, WATCHED = 4, DISLIKED = 8;

    /**
     * The lists read so far, by the settings file they were read from (the one that holds them: see store):
     * id -> {title, year, Tomatometer, id, country, genre codes (comma separated), flags, when watched (ms, 0 if
     * not), when first marked (ms), leading people (names joined by "|"), minutes, IMDb score}. Newest last.
     * Each profile has its own file, so a caller with another profile's settings (a refresh begun before a
     * profile switch) gets, and saves to, that profile's lists. Two are kept, the most recently used: an old
     * background worker reading the profile that was left no longer makes the active one be read again.
     */
    private static final Map<SharedPreferences, JSONObject> cache = new java.util.LinkedHashMap<SharedPreferences, JSONObject>(4, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<SharedPreferences, JSONObject> eldest) {
            return size() > 2;
        }
    };
    /**
     * Profiles that share the main profile's lists: their own settings -> the main profile's settings. Set by
     * Profiles.prefs, so every caller (whatever settings it was handed) reads and writes the shared lists, while
     * settings such as "Hide what I've watched" stay the profile's own.
     */
    private static final Map<SharedPreferences, SharedPreferences> sharedWith = new java.util.IdentityHashMap<>();

    private Library() {
    }

    /** Another profile is now active: its lists are read afresh. */
    static synchronized void reset() {
        cache.clear();
    }

    /** `own` uses the lists kept in `lists` from now on; null (or the same settings) gives it its own again. */
    static synchronized void share(SharedPreferences own, SharedPreferences lists) {
        if (lists == null || lists == own) sharedWith.remove(own);
        else sharedWith.put(own, lists);
    }

    /** The settings file that holds the lists for a profile with these settings. */
    static synchronized SharedPreferences store(SharedPreferences p) {
        SharedPreferences s = sharedWith.get(p);
        return s == null ? p : s;
    }

    private static synchronized JSONObject load(SharedPreferences own) {
        SharedPreferences p = store(own);
        JSONObject all = cache.get(p);
        if (all == null) {
            try {
                all = new JSONObject(p.getString("library", "{}"));
            } catch (Exception e) {
                all = new JSONObject();
            }
            // Entries from before marks were dated are dated now, once.
            boolean changed = false;
            long now = System.currentTimeMillis();
            for (java.util.Iterator<String> it = all.keys(); it.hasNext(); ) {
                JSONArray t = all.optJSONArray(it.next());
                if (t == null || t.length() > 7) continue;
                try {
                    t.put(7, (t.optInt(6) & WATCHED) != 0 ? now : 0L).put(8, now).put(9, "").put(10, 0).put(11, "");
                    changed = true;
                } catch (Exception ignored) {
                }
            }
            if (changed) p.edit().putString("library", all.toString()).apply();
            cache.put(p, all);
        }
        return all;
    }

    /** Every entry as stored: see `cache` for the fields. */
    static List<JSONArray> raw(SharedPreferences p) {
        List<JSONArray> out = new ArrayList<>();
        JSONObject lib = load(p);
        for (java.util.Iterator<String> it = lib.keys(); it.hasNext(); ) {
            JSONArray t = lib.optJSONArray(it.next());
            if (t != null) out.add(t);
        }
        return out;
    }

    static int flags(SharedPreferences p, String id) {
        JSONArray t = load(p).optJSONArray(id);
        return t == null ? 0 : t.optInt(6);
    }

    static boolean isEmpty(SharedPreferences p) {
        return load(p).length() == 0;
    }

    /** Switches one flag for a title on or off. `genres` are its genre codes, comma separated. */
    static void toggle(SharedPreferences p, String[] item, String genres, int flag) {
        toggle(p, item, genres, flag, "", 0);
    }

    /**
     * As above, also keeping what the year in review draws on: the title's leading people (names joined by
     * "|") and its length in minutes, when known. What an earlier mark recorded is kept if this one knows less.
     */
    static void toggle(SharedPreferences p, String[] item, String genres, int flag, String people, int minutes) {
        try {
            JSONObject lib = load(p);
            JSONArray was = lib.optJSONArray(item[3]);
            int before = was == null ? 0 : was.optInt(6), now = marked(before, flag);
            long at = System.currentTimeMillis();
            long watchedAt = (now & WATCHED) == 0 ? 0 : (before & WATCHED) != 0 && was.optLong(7) > 0 ? was.optLong(7) : at;
            long addedAt = was != null && was.optLong(8) > 0 ? was.optLong(8) : at;
            if (genres == null || genres.isEmpty()) genres = was == null ? "" : was.optString(5);
            if (people == null || people.isEmpty()) people = was == null ? "" : was.optString(9);
            if (minutes <= 0) minutes = was == null ? 0 : was.optInt(10);
            String imdb = item.length > 5 && item[5] != null && !item[5].isEmpty() ? item[5] : was == null ? "" : was.optString(11);
            lib.remove(item[3]);                 // re-added below, so the newest change is last
            if (now != 0) {
                lib.put(item[3], new JSONArray().put(item[0]).put(item[1]).put(item[2]).put(item[3]).put(item[4])
                        .put(genres).put(now).put(watchedAt).put(addedAt).put(people).put(minutes).put(imdb));
            }
            store(p).edit().putString("library", lib.toString()).apply();
        } catch (Exception ignored) {
        }
    }

    /**
     * The flags after switching `flag` on or off. Liked and disliked cannot both be set: the newer one wins. A
     * title liked or disliked has been seen, so it is marked watched too; taking the like away keeps it watched.
     */
    static int marked(int before, int flag) {
        int now = before ^ flag;
        if (flag == LIKED && (now & LIKED) != 0) now = (now & ~DISLIKED) | WATCHED;
        if (flag == DISLIKED && (now & DISLIKED) != 0) now = (now & ~LIKED) | WATCHED;
        return now;
    }

    /** Whether "Hide what I've watched" is on: watched titles leave the recommendation and chart grids. */
    static boolean hidesWatched(SharedPreferences p) {
        return p.getBoolean("hide_watched", true);
    }

    /**
     * True for a title that is left out of the lists because it has been watched. One that is also liked stays:
     * it is worth watching again. Nothing is left out when "Hide what I've watched" is off.
     */
    static boolean hidden(SharedPreferences p, int flags) {
        return (flags & WATCHED) != 0 && (flags & LIKED) == 0 && hidesWatched(p);
    }

    /** The list without the watched titles that are left out (see hidden). */
    static List<String[]> unwatched(SharedPreferences p, List<String[]> titles) {
        if (titles == null || !hidesWatched(p)) return titles;
        List<String[]> out = new ArrayList<>();
        for (String[] t : titles) if (t == null || t.length < 4 || !hidden(p, flags(p, t[3]))) out.add(t);
        return out;
    }

    /** Titles carrying a flag, newest first, as list items {title, year, Tomatometer, id, country}. */
    static List<String[]> list(SharedPreferences p, int flag) {
        List<String[]> out = new ArrayList<>();
        JSONObject lib = load(p);
        for (java.util.Iterator<String> it = lib.keys(); it.hasNext(); ) {
            JSONArray t = lib.optJSONArray(it.next());
            if (t == null || (t.optInt(6) & flag) == 0) continue;
            out.add(0, new String[]{t.optString(0), t.optString(1), t.optString(2), t.optString(3), t.optString(4)});
        }
        return out;
    }

    /**
     * How much the viewer favours each genre: a liked title counts 3 for each of its genres, a watchlisted one
     * 2, a watched one 1, and a disliked one minus 3.
     */
    static Map<String, Integer> tastes(SharedPreferences p) {
        Map<String, Integer> out = new HashMap<>();
        JSONObject lib = load(p);
        for (java.util.Iterator<String> it = lib.keys(); it.hasNext(); ) {
            JSONArray t = lib.optJSONArray(it.next());
            if (t == null) continue;
            // A dislike counts against each of the title's genres.
            int f = t.optInt(6), w = (f & DISLIKED) != 0 ? -3 : (f & LIKED) != 0 ? 3 : (f & WATCHLIST) != 0 ? 2 : 1;
            for (String g : t.optString(5).split(",")) {
                if (g.isEmpty()) continue;
                Integer had = out.get(g);
                out.put(g, (had == null ? 0 : had) + w);
            }
        }
        return out;
    }
}
