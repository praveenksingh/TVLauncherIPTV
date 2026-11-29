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
        dropped.clear();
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
     * A title already in the lists keeps its place (the Watchlist is in the order titles were added, and a mark
     * on the 5th title no longer moves it to the front). A mark that knows no genres (Menu on a picture, IPTV)
     * takes them from the title's details when they are known, else looks them up in the background (fill).
     */
    static synchronized void toggle(SharedPreferences p, String[] item, String genres, int flag, String people, int minutes) {
        try {
            JSONObject lib = load(p);
            String key = System.identityHashCode(store(p)) + ":" + item[3];
            JSONArray was = lib.optJSONArray(item[3]);
            int before = was == null ? 0 : was.optInt(6), place = -1;
            if (was == null) {
                // Taken off every list a moment ago and marked again (an undo): it comes back as it was.
                Object[] d = dropped.remove(key);
                if (d != null) {
                    was = (JSONArray) d[0];
                    place = (Integer) d[1];
                }
            }
            int now = marked(before, flag);
            long at = System.currentTimeMillis();
            long watchedAt = (now & WATCHED) == 0 ? 0 : (before & WATCHED) != 0 && was.optLong(7) > 0 ? was.optLong(7) : at;
            long addedAt = was != null && was.optLong(8) > 0 ? was.optLong(8) : at;
            if (genres == null || genres.isEmpty()) genres = was == null ? "" : was.optString(5);
            if (people == null || people.isEmpty()) people = was == null ? "" : was.optString(9);
            if (minutes <= 0) minutes = was == null ? 0 : was.optInt(10);
            if (genres.isEmpty()) {
                Charts.Info known = Charts.knownInfo(item[3]);
                if (known != null) {
                    genres = known.genreCodes;
                    if (people.isEmpty()) people = peopleOf(known);
                    if (minutes <= 0) minutes = known.minutes;
                }
            }
            String imdb = item.length > 5 && item[5] != null && !item[5].isEmpty() ? item[5] : was == null ? "" : was.optString(11);
            if (now == 0) {
                if (lib.has(item[3])) dropped.put(key, new Object[]{was, keys(lib).indexOf(item[3])});
                lib.remove(item[3]);
            } else {
                JSONArray entry = new JSONArray().put(item[0]).put(item[1]).put(item[2]).put(item[3]).put(item[4])
                        .put(genres).put(now).put(watchedAt).put(addedAt).put(people).put(minutes).put(imdb);
                if (place >= 0) putAt(lib, item[3], entry, place);
                else lib.put(item[3], entry);    // an entry already there keeps its place; a new one goes last
            }
            store(p).edit().putString("library", lib.toString()).apply();
            if (now != 0 && genres.isEmpty()) lookUp(p, item);
        } catch (Exception ignored) {
        }
    }

    /**
     * Entries taken off every list lately (all their marks off), by settings file and id: {entry, its place}. A few
     * only, for the run: an undo on the dimmed card puts the title back with its genres, people and dates.
     */
    private static final Map<String, Object[]> dropped = new java.util.LinkedHashMap<String, Object[]>(16, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Object[]> eldest) {
            return size() > 24;
        }
    };

    private static List<String> keys(JSONObject lib) {
        List<String> out = new ArrayList<>();
        for (java.util.Iterator<String> it = lib.keys(); it.hasNext(); ) out.add(it.next());
        return out;
    }

    /** The order of `keys` with `id` put at `place` (or last when the list is shorter). */
    static List<String> withAt(List<String> keys, String id, int place) {
        List<String> out = new ArrayList<>(keys);
        out.remove(id);
        out.add(Math.max(0, Math.min(place, out.size())), id);
        return out;
    }

    /** Puts `entry` under `id` at `place` in the lists' order, by laying the (cached) lists out again. */
    private static void putAt(JSONObject lib, String id, JSONArray entry, int place) throws Exception {
        List<String> order = withAt(keys(lib), id, place);
        Map<String, Object> values = new HashMap<>();
        for (String k : order) values.put(k, k.equals(id) ? entry : lib.get(k));
        for (String k : order) lib.remove(k);
        for (String k : order) lib.put(k, values.get(k));
    }

    /** A title's leading people as a mark keeps them: names joined by "|". */
    static String peopleOf(Charts.Info info) {
        StringBuilder out = new StringBuilder();
        for (String[] who : info.people) out.append(out.length() == 0 ? "" : "|").append(who[0]);
        return out.toString();
    }

    /** Titles whose details are being looked up for fill; a few at a time (an import marks many at once). */
    private static final java.util.Set<String> looking = new java.util.HashSet<>();

    /** Fetches the details of a title marked without them, then fills its entry in (main thread). */
    private static void lookUp(final SharedPreferences p, String[] item) {
        if (item.length < 5 || looking.size() >= 4 || !looking.add(item[3])) return;
        final String[] t = item.clone();
        Ui.work(() -> {
            Charts.Info got = null;
            try {
                got = Charts.infoKept(t);
            } catch (Exception e) {
                android.util.Log.w("Library", "details for a mark failed: " + e.getClass().getSimpleName());
            }
            final Charts.Info info = got;
            new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> {
                synchronized (Library.class) {
                    looking.remove(t[3]);
                }
                if (info != null) fill(p, t[3], info.genreCodes, peopleOf(info), info.minutes);
            });
        });
    }

    /** Fills in the genres, people and minutes of an entry that has none (what recommendations and badges count). */
    static synchronized void fill(SharedPreferences p, String id, String genres, String people, int minutes) {
        try {
            JSONArray t = load(p).optJSONArray(id);
            if (t == null) return;
            boolean changed = false;
            if (t.optString(5).isEmpty() && genres != null && !genres.isEmpty()) changed = t.put(5, genres) != null;
            if (t.optString(9).isEmpty() && people != null && !people.isEmpty()) changed = t.put(9, people) != null;
            if (t.optInt(10) <= 0 && minutes > 0) changed = t.put(10, minutes) != null;
            if (changed) store(p).edit().putString("library", load(p).toString()).apply();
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
