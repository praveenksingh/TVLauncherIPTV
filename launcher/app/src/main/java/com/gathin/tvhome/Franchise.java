package com.gathin.tvhome;

import android.content.SharedPreferences;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Collections in Encore: film series and franchises (Dune, Star Wars, the Marvel Cinematic Universe) and studios
 * (Pixar, A24, Studio Ghibli). Encore's catalogue (JustWatch) knows nothing of either, so they come from Wikidata's
 * public query service, matched to the catalogue by each title's IMDb id.
 *
 * A collection is {kind (SERIES or STUDIO), Wikidata id, name}. What a title belongs to and the titles of each
 * collection are kept for the run and on the stick (a few hundred titles' links, a couple of dozen collections), so
 * a title's page shows its series at once the second time. Every network call here is slow: off the main thread.
 */
final class Franchise {

    private static final String TAG = "Franchise";
    static final String SERIES = "series", STUDIO = "studio";
    /** How long what Wikidata said is trusted before it is asked again. */
    private static final long MAX_AGE_MS = 14L * 24 * 3600_000;
    /** How many collections can be followed. */
    static final int MAX_FOLLOWED = 30;
    /** The most titles a collection's page shows (a big studio has made over a thousand). */
    static final int MOST = 60;

    /**
     * The studios worth naming, most specific first: a Pixar film is also a Walt Disney Pictures film, and Pixar is
     * what says something about it. {Wikidata id, name, "1" when its films are for children}. A title names the
     * first two of these it has; other production companies are left out.
     */
    static final String[][] STUDIOS = {
            {"Q127552", "Pixar", "1"}, {"Q182950", "Studio Ghibli", "1"}, {"Q367466", "Marvel Studios", ""},
            {"Q242446", "Lucasfilm", ""}, {"Q500088", "DreamWorks Animation", "1"}, {"Q1047410", "Walt Disney Animation Studios", "1"},
            {"Q1189512", "Illumination", "1"}, {"Q1416835", "Sony Pictures Animation", "1"}, {"Q301092", "Aardman Animations", "1"},
            {"Q2940649", "Cartoon Saloon", "1"}, {"Q885885", "Blue Sky Studios", "1"}, {"Q730179", "Toei Animation", "1"},
            {"Q877325", "Kyoto Animation", ""}, {"Q11231001", "MAPPA", ""}, {"Q182361", "Studio 4°C", ""},
            {"Q16248298", "A24", ""}, {"Q30603559", "Neon", ""}, {"Q16984664", "Blumhouse", ""}, {"Q219135", "Eon Productions", ""},
            {"Q2415769", "Heyday Films", ""}, {"Q621364", "Legendary Pictures", ""}, {"Q984047", "Syncopy", ""},
            {"Q28252", "Plan B Entertainment", ""}, {"Q457893", "Amblin Entertainment", ""}, {"Q798768", "Bad Robot", ""},
            {"Q16242963", "Annapurna Pictures", ""}, {"Q2060840", "Working Title Films", ""}, {"Q3486445", "Skydance", ""},
            {"Q3569323", "WingNut Films", ""}, {"Q511731", "Imagine Entertainment", ""}, {"Q31197934", "DC Studios", ""},
            {"Q1696916", "Yash Raj Films", ""}, {"Q1207592", "Dharma Productions", ""}, {"Q3349794", "Red Chillies Entertainment", ""},
            {"Q875920", "Toho", ""}, {"Q649649", "Focus Features", ""}, {"Q953040", "Searchlight Pictures", ""},
            {"Q79202", "New Line Cinema", ""}, {"Q192557", "DreamWorks Pictures", ""}, {"Q465449", "Miramax", ""},
            {"Q497155", "Touchstone Pictures", ""}, {"Q191224", "Walt Disney Pictures", "1"}, {"Q515869", "Lionsgate", ""},
            {"Q8016302", "Warner Bros. Pictures", ""}, {"Q126399", "Warner Bros.", ""}, {"Q168383", "Universal Pictures", ""},
            {"Q159846", "Paramount Pictures", ""}, {"Q186941", "Columbia Pictures", ""}, {"Q434841", "20th Century Studios", ""},
            {"Q179200", "Metro-Goldwyn-Mayer", ""}, {"Q4740868", "Amazon MGM Studios", ""}, {"Q108570460", "Apple Studios", ""},
            {"Q907311", "Netflix", ""}, {"Q23633", "HBO", ""}};

    /**
     * Well-known film series, so the search finds them before any of their titles has been opened, and so a title
     * in several names the famous one: {Wikidata id, name, other words it is searched by, "1" when for children}.
     */
    static final String[][] FRANCHISES = {
            {"Q642878", "Marvel Cinematic Universe", "mcu marvel avengers", ""}, {"Q22092344", "Star Wars", "", ""},
            {"Q109300883", "Dune", "", ""}, {"Q216930", "Harry Potter", "wizarding world", ""}, {"Q2484680", "James Bond", "007 bond", ""},
            {"Q190214", "The Lord of the Rings", "lotr", ""}, {"Q26214973", "Middle-earth", "tolkien", ""}, {"Q74331", "The Hobbit", "", ""},
            {"Q1576873", "Fast & Furious", "fast and furious", ""}, {"Q1356213", "Mission: Impossible", "", ""},
            {"Q17862144", "Jurassic Park", "jurassic world", ""}, {"Q2316015", "Toy Story", "", "1"}, {"Q61946928", "Shrek", "", "1"},
            {"Q194318", "Pirates of the Caribbean", "", ""}, {"Q98018448", "Indiana Jones", "", ""}, {"Q1210827", "The Matrix", "", ""},
            {"Q2111133", "Batman", "", ""}, {"Q12859908", "The Dark Knight Trilogy", "batman", ""}, {"Q2006869", "X-Men", "", ""},
            {"Q2307877", "Spider-Man", "spiderman", ""}, {"Q2073466", "Transformers", "", ""}, {"Q98114628", "Despicable Me", "minions", "1"},
            {"Q943532", "Ice Age", "", "1"}, {"Q11885031", "The Hunger Games", "", ""}, {"Q652599", "The Twilight Saga", "twilight", ""},
            {"Q1990792", "Alien", "", ""}, {"Q98063049", "Terminator", "", ""}, {"Q1078084", "Rocky", "", ""},
            {"Q106544377", "John Wick", "", ""}, {"Q91558", "Back to the Future", "", ""}, {"Q3225260", "The Godfather", "", ""},
            {"Q29387886", "Avatar", "", ""}, {"Q2081372", "Kung Fu Panda", "", "1"}, {"Q98120630", "How to Train Your Dragon", "", "1"},
            {"Q18148065", "Frozen", "", "1"}, {"Q21527684", "MonsterVerse", "godzilla kong", ""}, {"Q868683", "Bourne", "", ""},
            {"Q20021634", "Avengers", "", ""}, {"Q63405798", "The Infinity Saga", "", ""}, {"Q6902872", "Monsters, Inc.", "", "1"}};

    /** The certificates a child's profile is shown (the same as its search and its own lists, see Charts.search). */
    private static final java.util.Set<String> KID_AGES = new java.util.HashSet<>(java.util.Arrays.asList("TV-Y", "TV-G", "G", "TV-Y7"));

    private Franchise() {
    }

    // ---- pure pieces (unit-tested) ---------------------------------------------------------------------------

    /** What a title belongs to: its series (the one for its row first) and its well-known studios. */
    static final class Links {
        /** {SERIES, id, name, how many titles it has}; the first is the one shown as "In this series". */
        final List<String[]> series = new ArrayList<>();
        /** {STUDIO, id, name}, at most two. */
        final List<String[]> studios = new ArrayList<>();

        /** The series whose titles are shown on the title's page, or null. */
        String[] row() {
            return series.isEmpty() ? null : series.get(0);
        }

        /** Everything to show as round entries beside the cast: at most two series, then at most two studios. */
        List<String[]> all() {
            List<String[]> out = new ArrayList<>(series);
            out.addAll(studios);
            return out;
        }
    }

    /**
     * Rows of a Wikidata answer in CSV (the first row is the header). Fields in quotes may hold commas, line
     * breaks and doubled quotes. Lines end in CRLF.
     */
    static List<String[]> csv(String text) {
        List<String[]> rows = new ArrayList<>();
        List<String> row = new ArrayList<>();
        StringBuilder field = new StringBuilder();
        boolean quoted = false, any = false;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (quoted) {
                if (c == '"' && i + 1 < text.length() && text.charAt(i + 1) == '"') {
                    field.append('"');
                    i++;
                } else if (c == '"') quoted = false;
                else field.append(c);
            } else if (c == '"') {
                quoted = true;
                any = true;
            } else if (c == ',') {
                row.add(field.toString());
                field.setLength(0);
                any = true;
            } else if (c == '\n' || c == '\r') {
                if (c == '\r' && i + 1 < text.length() && text.charAt(i + 1) == '\n') i++;
                if (any || field.length() > 0) {
                    row.add(field.toString());
                    rows.add(row.toArray(new String[0]));
                }
                row = new ArrayList<>();
                field.setLength(0);
                any = false;
            } else {
                field.append(c);
                any = true;
            }
        }
        if (any || field.length() > 0) {
            row.add(field.toString());
            rows.add(row.toArray(new String[0]));
        }
        return rows;
    }

    /** "http://www.wikidata.org/entity/Q123" as "Q123". */
    static String qid(String uri) {
        if (uri == null) return "";
        int slash = uri.lastIndexOf('/');
        return slash < 0 ? uri : uri.substring(slash + 1);
    }

    private static String[] curated(String[][] list, String id) {
        for (String[] s : list) if (s[0].equals(id)) return s;
        return null;
    }

    private static int rank(String[][] list, String id) {
        for (int i = 0; i < list.length; i++) if (list[i][0].equals(id)) return i;
        return -1;
    }

    /**
     * A series that is really a list of everything a studio or a phase made ("Walt Disney Animation Studios
     * feature film", "Marvel Cinematic Universe Phase Three", "list of Pixar films"): not a series to show.
     */
    static boolean listLike(String name) {
        String n = name.toLowerCase(Locale.US);
        return n.startsWith("list of") || n.contains("feature film") || n.matches(".*\\bphase (one|two|three|four|five|six)\\b.*");
    }

    /**
     * What a title belongs to, from the rows {kind, item address, name, titles in it} of the links question (see
     * linksQuery). The row's series is the smallest real one with another title in it (Spider-Man: Homecoming is in
     * "Spider-Man" before it is in the Marvel Cinematic Universe); a famous one it is also in comes second. Studios
     * are only the well-known ones, most specific first, two at most.
     */
    static Links links(List<String[]> rows) {
        Links out = new Links();
        List<String[]> series = new ArrayList<>();
        List<String> seen = new ArrayList<>();
        for (int i = 1; i < rows.size(); i++) {
            String[] r = rows.get(i);
            if (r.length < 3) continue;
            String id = qid(r[1]);
            if (id.isEmpty() || seen.contains(r[0] + id)) continue;
            seen.add(r[0] + id);
            if (SERIES.equals(r[0])) {
                String[] known = curated(FRANCHISES, id);
                String name = known != null ? known[1] : r[2].trim();
                int n = r.length > 3 ? parseInt(r[3]) : 0;
                if (name.isEmpty() || n < 2 || (known == null && listLike(name))) continue;
                series.add(new String[]{SERIES, id, name, String.valueOf(n)});
            } else if (STUDIO.equals(r[0])) {
                String[] known = curated(STUDIOS, id);
                if (known != null) out.studios.add(new String[]{STUDIO, id, known[1]});
            }
        }
        java.util.Collections.sort(series, (x, y) -> {
            int d = parseInt(x[3]) - parseInt(y[3]);
            return d != 0 ? d : x[2].compareTo(y[2]);
        });
        if (!series.isEmpty()) {
            out.series.add(series.get(0));
            String[] second = null;
            for (int i = 1; i < series.size(); i++) {
                String[] s = series.get(i);
                if (rank(FRANCHISES, s[1]) >= 0 && (second == null || rank(FRANCHISES, s[1]) < rank(FRANCHISES, second[1]))) second = s;
            }
            if (second == null && series.size() > 1) second = series.get(1);
            if (second != null) out.series.add(second);
        }
        java.util.Collections.sort(out.studios, (x, y) -> rank(STUDIOS, x[1]) - rank(STUDIOS, y[1]));
        while (out.studios.size() > 2) out.studios.remove(out.studios.size() - 1);
        return out;
    }

    /**
     * The titles of a collection from the rows {item address, IMDb id, name, date} of the members question:
     * {IMDb id, name, date "yyyy-mm-dd" or ""}, each IMDb id once (with its earliest date), in release order (the
     * newest first when `newestFirst`). Titles with no date go last either way; "untitled" plans are left out.
     */
    static List<String[]> members(List<String[]> rows, boolean newestFirst) {
        Map<String, String[]> byImdb = new LinkedHashMap<>();
        for (int i = 1; i < rows.size(); i++) {
            String[] r = rows.get(i);
            if (r.length < 3) continue;
            String imdb = r[1].trim(), name = r[2].trim(), date = r.length > 3 && r[3].length() >= 10 ? r[3].substring(0, 10) : "";
            if (!imdb.matches("tt\\d+") || name.isEmpty() || name.toLowerCase(Locale.US).startsWith("untitled")) continue;
            String[] had = byImdb.get(imdb);
            if (had == null) byImdb.put(imdb, new String[]{imdb, name, date});
            else if (!date.isEmpty() && (had[2].isEmpty() || date.compareTo(had[2]) < 0)) had[2] = date;
        }
        List<String[]> out = new ArrayList<>(byImdb.values());
        java.util.Collections.sort(out, (x, y) -> {
            if (x[2].isEmpty() != y[2].isEmpty()) return x[2].isEmpty() ? 1 : -1;
            return newestFirst ? y[2].compareTo(x[2]) : x[2].compareTo(y[2]);
        });
        return out;
    }

    /** A name as compared: lower case, letters and digits only ("Spider-Man: Far from Home" = "spidermanfarfromhome"). */
    static String plain(String s) {
        return s == null ? "" : s.toLowerCase(Locale.US).replace("&", "and").replaceAll("[^\\p{L}\\p{N}]", "");
    }

    /**
     * Which of the catalogue's answers {IMDb id, title, year} is the Wikidata title `imdb` named `name` from `date`:
     * the one with the same IMDb id; else one with the same name from the same year or the next (the two sometimes
     * hold different ids for one film). -1 when none is.
     */
    static int match(String imdb, String name, String date, List<String[]> found) {
        for (int i = 0; i < found.size(); i++) if (imdb.equals(found.get(i)[0])) return i;
        String want = plain(name), year = date.length() >= 4 ? date.substring(0, 4) : "";
        if (want.isEmpty() || year.isEmpty()) return -1;
        for (int i = 0; i < found.size(); i++) {
            String[] f = found.get(i);
            if (!plain(f[1]).equals(want) || f[2].isEmpty()) continue;
            int gap = parseInt(f[2]) - parseInt(year);
            if (gap == 0 || gap == 1 || gap == -1) return i;
        }
        return -1;
    }

    /** A certificate a child's profile may see. */
    static boolean kidOk(String age) {
        return age != null && KID_AGES.contains(age.trim());
    }

    /** The titles of a collection the viewer may see: all, or in a child's profile only those for children. */
    static List<String[]> forViewer(List<String[]> titles, boolean kid) {
        if (titles == null || !kid) return titles;
        List<String[]> out = new ArrayList<>();
        for (String[] t : titles) if (t.length > 6 && kidOk(t[6])) out.add(t);
        return out;
    }

    /**
     * The collections whose name (or one of its other words) starts with what was typed, or has a word that does:
     * "dune", "star w", "pixar", "007". Exact names first. `known` rows are {kind, id, name, other words}; four at most.
     */
    static List<String[]> find(String words, List<String[]> known) {
        String want = words.trim().toLowerCase(Locale.US);
        List<String[]> exact = new ArrayList<>(), rest = new ArrayList<>();
        if (want.length() < 2) return exact;
        List<String> ids = new ArrayList<>();
        for (String[] k : known) {
            if (ids.contains(k[1])) continue;
            String name = k[2].toLowerCase(Locale.US), more = k.length > 3 ? k[3].toLowerCase(Locale.US) : "";
            boolean hit = name.startsWith(want) || name.contains(" " + want) || (" " + more).contains(" " + want);
            if (!hit) continue;
            ids.add(k[1]);
            (name.equals(want) || name.equals("the " + want) ? exact : rest).add(k);
        }
        exact.addAll(rest);
        return exact.size() > 4 ? new ArrayList<>(exact.subList(0, 4)) : exact;
    }

    private static int parseInt(String s) {
        try {
            return Integer.parseInt(s.trim());
        } catch (Exception e) {
            return 0;
        }
    }

    // ---- the questions asked of Wikidata ---------------------------------------------------------------------

    /** The series a title (by IMDb id) is part of, with how many titles each has, and its production companies. */
    static String linksQuery(String imdb) {
        return "SELECT ?p ?s (SAMPLE(COALESCE(?le, ?lm)) AS ?name) (COUNT(DISTINCT ?m) AS ?n) WHERE {"
                + " ?f wdt:P345 \"" + imdb + "\"."
                + " { ?f wdt:P179 ?s. BIND(\"" + SERIES + "\" AS ?p) FILTER NOT EXISTS { ?s wdt:P31 wd:Q13406463 } ?m wdt:P179 ?s; wdt:P345 ?mi. }"
                + " UNION { ?f wdt:P272 ?s. BIND(\"" + STUDIO + "\" AS ?p) }"
                + " OPTIONAL { ?s rdfs:label ?le FILTER(lang(?le) = \"en\") } OPTIONAL { ?s rdfs:label ?lm FILTER(lang(?lm) = \"mul\") }"
                + " } GROUP BY ?p ?s";
    }

    /** The titles of a series (every one), or of a studio (its newest released ones), with names and dates. */
    static String membersQuery(String[] c) {
        boolean studio = STUDIO.equals(c[0]);
        return "SELECT ?m ?imdb (SAMPLE(COALESCE(?le, ?lm, ?t)) AS ?name) (MIN(?d) AS ?date) WHERE {"
                + " ?m wdt:" + (studio ? "P272" : "P179") + " wd:" + c[1] + "; wdt:P345 ?imdb."
                + (studio ? " ?m wdt:P577 ?d." : " OPTIONAL { ?m wdt:P577|wdt:P580 ?d. }")
                + " OPTIONAL { ?m rdfs:label ?le FILTER(lang(?le) = \"en\") } OPTIONAL { ?m rdfs:label ?lm FILTER(lang(?lm) = \"mul\") }"
                + " OPTIONAL { ?m wdt:P1476 ?t }"
                + " } GROUP BY ?m ?imdb" + (studio ? " HAVING (MIN(?d) <= NOW()) ORDER BY DESC(?date) LIMIT " + MOST : " LIMIT " + (MOST * 2));
    }

    private static String ask(String sparql) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL("https://query.wikidata.org/sparql?query="
                + URLEncoder.encode(sparql, "UTF-8")).openConnection();
        try {
            c.setConnectTimeout(8000);
            c.setReadTimeout(12000);
            c.setRequestProperty("Accept", "text/csv");
            // Wikidata asks every program to say what it is; nothing about the viewer is sent.
            c.setRequestProperty("User-Agent", "tvhome-launcher/2.0 (Android TV home screen; looks up film series and studios)");
            try (InputStream in = c.getInputStream()) {
                return new String(Kit.readAll(in, 2_000_000), "UTF-8");
            }
        } finally {
            c.disconnect();
        }
    }

    // ---- kept answers -----------------------------------------------------------------------------------------

    /** What each title (by IMDb id) belongs to, with when it was asked: {Links, Long}. The newest 300. */
    private static final Map<String, Object[]> links = new LinkedHashMap<String, Object[]>(64, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Object[]> eldest) {
            return size() > 300;
        }
    };
    /** Each collection's titles (by Wikidata id), with when they were asked: {List, Long}. The newest 24. */
    private static final Map<String, Object[]> titles = new LinkedHashMap<String, Object[]>(16, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Object[]> eldest) {
            return size() > 24;
        }
    };
    /** Questions that failed, by what was asked, and when: not asked again for ten minutes. */
    private static final Map<String, Long> failed = new HashMap<>();
    private static boolean restored;

    /** What a title belongs to if it is known now (no network; null when it must be asked). Main thread is fine. */
    static synchronized Links knownLinks(String imdb) {
        Object[] l = links.get(imdb);
        return l == null || System.currentTimeMillis() - (Long) l[1] > MAX_AGE_MS ? null : (Links) l[0];
    }

    /** A collection's titles if known now (no network), else null. */
    static synchronized List<String[]> knownTitles(String id) {
        Object[] t = titles.get(id);
        return t == null || System.currentTimeMillis() - (Long) t[1] > MAX_AGE_MS ? null : (List<String[]>) t[0];
    }

    private static synchronized boolean recentlyFailed(String key) {
        Long at = failed.get(key);
        return at != null && System.currentTimeMillis() - at < 10 * 60_000;
    }

    private static synchronized void fail(String key) {
        failed.put(key, System.currentTimeMillis());
    }

    /** What a title belongs to, asked of Wikidata when not known; null when that failed. Off the main thread. */
    static Links linksFor(SharedPreferences p, String imdb) {
        if (imdb == null || !imdb.matches("tt\\d+")) return null;
        restore(p);
        Links have = knownLinks(imdb);
        if (have != null || recentlyFailed("l" + imdb)) return have;
        try {
            Links got = links(csv(ask(linksQuery(imdb))));
            synchronized (Franchise.class) {
                links.put(imdb, new Object[]{got, System.currentTimeMillis()});
            }
            save(p);
            return got;
        } catch (Exception e) {
            Log.w(TAG, "links failed: " + e.getClass().getSimpleName());
            fail("l" + imdb);
            return null;
        }
    }

    /**
     * A collection's titles as Encore's list items (with a seventh field, the certificate), in release order for
     * a series and newest first for a studio; null when they could not be fetched. Off the main thread.
     */
    static List<String[]> titlesOf(SharedPreferences p, String[] c) {
        restore(p);
        List<String[]> have = knownTitles(c[1]);
        if (have != null || recentlyFailed("t" + c[1])) return have;
        try {
            List<String[]> wanted = members(csv(ask(membersQuery(c))), STUDIO.equals(c[0]));
            if (wanted.size() > MOST) wanted = wanted.subList(0, MOST);
            List<String[]> got = Charts.byImdb(p, wanted);
            synchronized (Franchise.class) {
                titles.put(c[1], new Object[]{got, System.currentTimeMillis()});
            }
            remember(p, c);
            save(p);
            return got;
        } catch (Exception e) {
            Log.w(TAG, "titles failed: " + e.getClass().getSimpleName());
            fail("t" + c[1]);
            return null;
        }
    }

    /** Lite mode: everything kept is forgotten. */
    static synchronized void purge(SharedPreferences p) {
        links.clear();
        titles.clear();
        p.edit().remove("sets_links1").remove("sets_titles1").remove("sets_seen1").apply();
    }

    private static void save(SharedPreferences p) {
        try {
            JSONObject l = new JSONObject(), t = new JSONObject();
            synchronized (Franchise.class) {
                for (Map.Entry<String, Object[]> e : links.entrySet()) {
                    JSONArray arr = new JSONArray().put((Long) e.getValue()[1]);
                    for (String[] c : ((Links) e.getValue()[0]).all()) arr.put(new JSONArray().put(c[0]).put(c[1]).put(c[2]).put(c.length > 3 ? c[3] : ""));
                    l.put(e.getKey(), arr);
                }
                for (Map.Entry<String, Object[]> e : titles.entrySet()) {
                    JSONArray arr = new JSONArray().put((Long) e.getValue()[1]);
                    for (String[] x : (List<String[]>) e.getValue()[0]) {
                        JSONArray one = new JSONArray();
                        for (String f : x) one.put(f);
                        arr.put(one);
                    }
                    t.put(e.getKey(), arr);
                }
            }
            p.edit().putString("sets_links1", l.toString()).putString("sets_titles1", t.toString()).apply();
        } catch (Exception e) {
            Log.w(TAG, "save failed: " + e.getClass().getSimpleName());
        }
    }

    /** Reads what was kept on the stick, once a run (off the main thread: it can be a hundred kilobytes). */
    private static void restore(SharedPreferences p) {
        synchronized (Franchise.class) {
            if (restored) return;
            restored = true;
        }
        try {
            JSONObject l = new JSONObject(p.getString("sets_links1", "{}")), t = new JSONObject(p.getString("sets_titles1", "{}"));
            synchronized (Franchise.class) {
                for (java.util.Iterator<String> it = l.keys(); it.hasNext(); ) {
                    String k = it.next();
                    JSONArray arr = l.getJSONArray(k);
                    Links one = new Links();
                    for (int i = 1; i < arr.length(); i++) {
                        JSONArray c = arr.getJSONArray(i);
                        String[] row = {c.getString(0), c.getString(1), c.getString(2), c.optString(3)};
                        if (SERIES.equals(row[0])) one.series.add(row);
                        else one.studios.add(new String[]{row[0], row[1], row[2]});
                    }
                    if (!links.containsKey(k)) links.put(k, new Object[]{one, arr.getLong(0)});
                }
                for (java.util.Iterator<String> it = t.keys(); it.hasNext(); ) {
                    String k = it.next();
                    JSONArray arr = t.getJSONArray(k);
                    List<String[]> list = new ArrayList<>();
                    for (int i = 1; i < arr.length(); i++) {
                        JSONArray x = arr.getJSONArray(i);
                        String[] one = new String[x.length()];
                        for (int f = 0; f < one.length; f++) one[f] = x.getString(f);
                        list.add(one);
                    }
                    if (!titles.containsKey(k)) titles.put(k, new Object[]{list, arr.getLong(0)});
                }
            }
        } catch (Exception e) {
            Log.w(TAG, "restore failed: " + e.getClass().getSimpleName());
        }
    }

    // ---- following, and the names the search knows ------------------------------------------------------------

    /** The collections the viewer follows: {kind, id, name}, in the order followed. */
    static List<String[]> followed(SharedPreferences p) {
        return read(p, "sets_followed");
    }

    static boolean follows(SharedPreferences p, String id) {
        for (String[] c : followed(p)) if (c[1].equals(id)) return true;
        return false;
    }

    /** Follows a collection, or stops following it. False when it is not followed and the most already are. */
    static boolean toggleFollow(SharedPreferences p, String[] c) {
        List<String[]> all = followed(p);
        boolean had = false;
        for (java.util.Iterator<String[]> it = all.iterator(); it.hasNext(); ) {
            if (it.next()[1].equals(c[1])) {
                it.remove();
                had = true;
            }
        }
        if (!had && all.size() >= MAX_FOLLOWED) return false;
        if (!had) all.add(new String[]{c[0], c[1], c[2]});
        write(p, "sets_followed", all);
        return true;
    }

    /** A collection whose page was opened: the search knows it from then on (the newest 60). */
    private static void remember(SharedPreferences p, String[] c) {
        List<String[]> seen = read(p, "sets_seen1");
        for (java.util.Iterator<String[]> it = seen.iterator(); it.hasNext(); ) if (it.next()[1].equals(c[1])) it.remove();
        seen.add(0, new String[]{c[0], c[1], c[2]});
        while (seen.size() > 60) seen.remove(seen.size() - 1);
        write(p, "sets_seen1", seen);
    }

    /**
     * Every collection the search can find, as {kind, id, name, other words}: the ones followed, the famous series
     * and studios, then any opened before. In a child's profile only those for children (and followed ones).
     */
    static List<String[]> known(SharedPreferences p, boolean kid) {
        List<String[]> out = new ArrayList<>();
        for (String[] c : followed(p)) out.add(new String[]{c[0], c[1], c[2], ""});
        for (String[] f : FRANCHISES) if (!kid || "1".equals(f[3])) out.add(new String[]{SERIES, f[0], f[1], f[2]});
        for (String[] s : STUDIOS) if (!kid || "1".equals(s[2])) out.add(new String[]{STUDIO, s[0], s[1], ""});
        if (!kid) for (String[] c : read(p, "sets_seen1")) out.add(new String[]{c[0], c[1], c[2], ""});
        return out;
    }

    private static List<String[]> read(SharedPreferences p, String key) {
        List<String[]> out = new ArrayList<>();
        try {
            JSONArray arr = new JSONArray(p.getString(key, "[]"));
            for (int i = 0; i < arr.length(); i++) {
                JSONArray c = arr.getJSONArray(i);
                out.add(new String[]{c.getString(0), c.getString(1), c.getString(2)});
            }
        } catch (Exception ignored) {
        }
        return out;
    }

    private static void write(SharedPreferences p, String key, List<String[]> all) {
        JSONArray arr = new JSONArray();
        for (String[] c : all) arr.put(new JSONArray().put(c[0]).put(c[1]).put(c[2]));
        p.edit().putString(key, arr.toString()).apply();
    }
}
