package com.gathin.tvhome;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TimeZone;
import java.util.TreeMap;

/**
 * What the YOURS pages say, worked out from what the stick already keeps: the viewer's marks (Library), IPTV's
 * watch history (where each film and episode was left, and when), the people followed, the threads and the
 * recommendations already fetched. No Android and no network here, so all of it is tested on the computer; Yours
 * reads the stick into an Input and draws the pages from the Data.
 *
 * Honest numbers: nothing here is invented. Hours are an estimate (films by their running time where it is known,
 * IPTV by where playback stopped), the time of day comes from IPTV's history only, and each page says so.
 */
final class YoursData {

    private YoursData() {
    }

    // ---- what is read from the stick ------------------------------------------------------------------

    /** One marked title, as Library keeps it. */
    static final class Entry {
        String title = "", id = "", country = "";
        int year, rt = -1, flags, minutes;
        double imdb;
        String[] genres = new String[0], people = new String[0];
        long watchedAt, addedAt;

        boolean series() {
            return id.startsWith("ts");
        }

        boolean has(int flag) {
            return (flags & flag) != 0;
        }

        /** When it counts for a year: when it was marked watched, else when it was first marked. */
        long when() {
            return watchedAt > 0 ? watchedAt : addedAt;
        }

        /** As a list item {title, year, Tomatometer, id, country, IMDb}, so OK opens its page. */
        String[] item() {
            return new String[]{title, year > 0 ? String.valueOf(year) : "", rt >= 0 ? String.valueOf(rt) : "", id, country,
                    imdb > 0 ? String.format(Locale.US, "%.1f", imdb) : ""};
        }
    }

    /** One thing IPTV played: a channel ("0:"), a film (its own key), or an episode ("e:"). */
    static final class Play {
        String key = "", itemKey = "", name = "";
        long pos, dur, at;

        boolean live() {
            return key.startsWith("0:");
        }

        boolean episode() {
            return key.startsWith("e:");
        }

        /** How long of it was seen, as far as the history can tell: where it was left, at most its length. */
        long seenMs() {
            return dur <= 0 || pos <= 0 ? 0 : Math.min(pos, dur);
        }
    }

    /** Everything the pages are worked out from. */
    static final class Input {
        List<Entry> entries = new ArrayList<>();
        List<Play> plays = new ArrayList<>();
        /** People followed: {name, person id}. */
        List<String[]> followed = new ArrayList<>();
        /** The recommendations already fetched (list items), or empty. */
        List<String[]> picks = new ArrayList<>();
        /** The viewer's threads, and the title ids known to be in each (by the thread's key). */
        List<Connections.Connection> threads = new ArrayList<>();
        Map<String, Set<String>> threadIds = new HashMap<>();
        /** Running time words of recommended titles where known ("1h 38m"), by id. */
        Map<String, String> runtimes = new HashMap<>();
        boolean kid;
        long now = System.currentTimeMillis();
        TimeZone zone = TimeZone.getDefault();
    }

    // ---- what the pages show ---------------------------------------------------------------------------

    /** One genre's part of the viewer's taste. */
    static final class Slice {
        final String code, name;
        final int color, weight;
        final float share;

        Slice(String code, String name, int color, int weight, float share) {
            this.code = code;
            this.name = name;
            this.color = color;
            this.weight = weight;
            this.share = share;
        }
    }

    /** Someone in what the viewer watched or liked, or someone they follow. */
    static final class Person {
        String name = "", id = "";
        int count;
        boolean followed;
        final List<String> titles = new ArrayList<>();
    }

    /** A badge: `key` is what earlier versions called it (kept, so none is announced twice), `name` what it says now. */
    static final class Badge {
        String key, name, what, mark, shelf, hint = "";
        int have, need, tint;

        boolean earned() {
            return have >= need;
        }

        float done() {
            return need <= 0 ? 1f : Math.min(1f, have / (float) need);
        }
    }

    /** A recommendation and the one reason it is here. */
    static final class Pick {
        final String[] item;
        final String reason;

        Pick(String[] item, String reason) {
            this.item = item;
            this.reason = reason;
        }
    }

    /** One card of the year's story. `chart` is "", "months" (values = 12 counts) or "genres" (a balance bar). */
    static final class Card {
        String chapter = "", kicker = "", big = "", line = "", foot = "", chart = "";
        int color = Ui.BLUE;
        int[] values, colors;
        String[] labels;
        String[] item;
        /** For the genre card: how many titles `values` count in (its legend says the share of those), or 0. */
        int of;
    }

    static final class Data {
        Input input;
        boolean kid;
        int watchlist, liked, watched, disliked, marked, films, series;
        /** The taste in one sentence, and what it was worked out from. */
        String sentence = "", basis = "";
        List<Slice> genres = new ArrayList<>();
        final Map<Integer, Integer> decades = new TreeMap<>();
        /** IPTV plays by the hour they were last played (0 to 23), and how many in all. */
        final int[] hours = new int[24];
        int plays;
        String when = "";
        int agree, rated;
        /** The biggest disagreements: a title liked that critics scored low, one disliked that they scored high. */
        Entry lovedPanned, pannedLoved;
        List<String> usual = new ArrayList<>(), blindSpots = new ArrayList<>();
        List<Person> people = new ArrayList<>();
        List<Pick> picks = new ArrayList<>();
        List<Badge> badges = new ArrayList<>();
        /** The badge nearest to being earned, or null when all are. */
        Badge next;
        int earned;
        /** Years with anything marked, newest first (this year always). */
        List<Integer> years = new ArrayList<>();
    }

    // ---- the working out ----------------------------------------------------------------------------------

    static Data compute(Input in) {
        Data d = new Data();
        d.input = in;
        d.kid = in.kid;
        Map<String, Integer> tastes = new HashMap<>(), watchedGenres = new HashMap<>();
        Set<Integer> years = new HashSet<>();
        Calendar cal = calendar(in);
        years.add(cal.get(Calendar.YEAR));
        for (Entry e : in.entries) {
            d.marked++;
            if (e.has(Library.WATCHLIST)) d.watchlist++;
            if (e.has(Library.LIKED)) d.liked++;
            if (e.has(Library.DISLIKED)) d.disliked++;
            // As Library.tastes: a like counts 3 for each genre, a save 2, a watch 1, a dislike minus 3.
            int w = e.has(Library.DISLIKED) ? -3 : e.has(Library.LIKED) ? 3 : e.has(Library.WATCHLIST) ? 2 : 1;
            for (String g : e.genres) if (!g.isEmpty()) add(tastes, g, w);
            if (e.when() > 0) {
                cal.setTimeInMillis(e.when());
                years.add(cal.get(Calendar.YEAR));
            }
            if (!e.has(Library.WATCHED)) continue;
            d.watched++;
            if (e.series()) d.series++;
            else d.films++;
            for (String g : e.genres) if (!g.isEmpty()) add(watchedGenres, g, 1);
            if (e.year > 1900) add(d.decades, e.year / 10 * 10, 1);
        }
        d.years.addAll(years);
        Collections.sort(d.years, Collections.reverseOrder());
        d.genres = slices(tastes, 6);
        for (Play p : in.plays) {
            if (p.at <= 0) continue;
            cal.setTimeInMillis(p.at);
            d.hours[cal.get(Calendar.HOUR_OF_DAY)]++;
            d.plays++;
        }
        d.when = whenWords(d.hours, d.plays);
        critics(d, in.entries);
        for (Slice s : d.genres) if (d.usual.size() < 3) d.usual.add(s.name);
        d.blindSpots = blindSpots(tastes, watchedGenres, in.kid);
        d.people = people(in);
        d.badges = badges(in, d, watchedGenres);
        for (Badge b : d.badges) {
            if (b.earned()) d.earned++;
            else if (d.next == null || b.done() > d.next.done()) d.next = b;
        }
        d.sentence = sentence(d);
        d.basis = basis(d);
        d.picks = picks(in, d, 6);
        return d;
    }

    private static Calendar calendar(Input in) {
        Calendar cal = Calendar.getInstance(in.zone, Locale.US);
        cal.setTimeInMillis(in.now);
        return cal;
    }

    static <K> void add(Map<K, Integer> m, K key, int by) {
        Integer had = m.get(key);
        m.put(key, (had == null ? 0 : had) + by);
    }

    /** The genres liked on balance, largest first, at most `most`, each with its share of all that is liked. */
    static List<Slice> slices(Map<String, Integer> tastes, int most) {
        int total = 0;
        for (Map.Entry<String, Integer> e : tastes.entrySet()) if (e.getValue() > 0 && !Taste.genreName(e.getKey()).isEmpty()) total += e.getValue();
        List<Slice> out = new ArrayList<>();
        if (total == 0) return out;
        for (String g : Taste.top(tastes, 99)) {
            int w = tastes.get(g);
            if (w <= 0 || Taste.genreName(g).isEmpty()) continue;
            out.add(new Slice(g, Taste.genreName(g), Taste.genreColor(g), w, w / (float) total));
            if (out.size() >= most) break;
        }
        return out;
    }

    /** "late at night" when most plays begin then (at least eight plays, and 45% in one part of the day). */
    static String whenWords(int[] hours, int plays) {
        if (plays < 8) return "";
        // Night 22-4, evening 17-21, afternoon 12-16, morning 5-11.
        int[] parts = new int[4];
        for (int h = 0; h < 24; h++) parts[h >= 22 || h < 5 ? 0 : h >= 17 ? 1 : h >= 12 ? 2 : 3] += hours[h];
        String[] words = {"late at night", "in the evening", "in the afternoon", "in the morning"};
        int best = 0;
        for (int i = 1; i < 4; i++) if (parts[i] > parts[best]) best = i;
        return parts[best] >= plays * 0.45f ? words[best] : "";
    }

    /** How often the viewer and the critics (Tomatometer, 60% and up is a yes) agree; and the biggest disagreements. */
    private static void critics(Data d, List<Entry> entries) {
        for (Entry e : entries) {
            if (e.rt < 0 || !(e.has(Library.LIKED) || e.has(Library.DISLIKED))) continue;
            boolean liked = e.has(Library.LIKED), fresh = e.rt >= 60;
            d.rated++;
            if (liked == fresh) d.agree++;
            if (liked && !fresh && (d.lovedPanned == null || e.rt < d.lovedPanned.rt)) d.lovedPanned = e;
            if (!liked && e.rt >= 75 && (d.pannedLoved == null || e.rt > d.pannedLoved.rt)) d.pannedLoved = e;
        }
    }

    /** Genres never watched and never disliked: what "Surprise me" draws from. A child's list leaves out the grim ones. */
    static List<String> blindSpots(Map<String, Integer> tastes, Map<String, Integer> watched, boolean kid) {
        String[] order = kid ? new String[]{"ani", "fml", "cmy", "fnt", "msc", "spt", "doc", "scf"}
                : new String[]{"wsn", "war", "msc", "hst", "doc", "spt", "rma", "hrr", "ani", "fnt", "scf", "cmy", "act", "crm", "trl", "drm", "fml", "rly"};
        List<String> out = new ArrayList<>();
        for (String g : order) {
            Integer t = tastes.get(g), w = watched.get(g);
            if ((w == null || w == 0) && (t == null || t >= 0) && out.size() < 4) out.add(Taste.genreName(g));
        }
        return out;
    }

    /** The people in what was watched or liked (most often first), then those followed; eight at most. */
    static List<Person> people(Input in) {
        Map<String, Person> by = new LinkedHashMap<>();
        for (Entry e : in.entries) {
            if (!e.has(Library.WATCHED) && !e.has(Library.LIKED)) continue;
            for (String who : e.people) {
                if (who.isEmpty()) continue;
                Person p = by.get(who);
                if (p == null) {
                    p = new Person();
                    p.name = who;
                    by.put(who, p);
                }
                p.count++;
                if (!p.titles.contains(e.title)) p.titles.add(e.title);
            }
        }
        for (String[] f : in.followed) {
            Person p = by.get(f[0]);
            if (p == null) {
                p = new Person();
                p.name = f[0];
                by.put(f[0], p);
            }
            p.followed = true;
            p.id = f[1];
        }
        List<Person> all = new ArrayList<>(by.values());
        // Seen in two or more first (most often first), then the followed; someone seen once only fills the end.
        Collections.sort(all, (x, y) -> {
            int rx = x.count >= 2 ? 0 : x.followed ? 1 : 2, ry = y.count >= 2 ? 0 : y.followed ? 1 : 2;
            if (rx != ry) return rx - ry;
            if (x.count != y.count) return y.count - x.count;
            return x.name.compareTo(y.name);
        });
        return all.size() > 8 ? new ArrayList<>(all.subList(0, 8)) : all;
    }

    // ---- the sentence -------------------------------------------------------------------------------------

    /**
     * The taste in one sentence: "Acclaimed crime and drama films, mostly from the 2010s, usually late at night."
     * Each part is said only when the marks show it clearly; with too little to go on, it says so.
     */
    static String sentence(Data d) {
        if (d.genres.isEmpty()) {
            return d.kid ? "Watch a few things and like them: your page fills up with what you love!"
                    : "Mark a few titles as liked or watched, and your taste takes shape here.";
        }
        List<String> names = new ArrayList<>();
        for (int i = 0; i < Math.min(2, d.genres.size()); i++) names.add(d.genres.get(i).name);
        if (d.kid) return "You love " + Taste.join(names) + "!";
        List<String> lower = new ArrayList<>();
        for (String n : names) lower.add(n.toLowerCase(Locale.US));
        int scored = 0, sum = 0;
        for (Entry e : d.input.entries) if (e.has(Library.LIKED) && e.rt >= 0) {
            scored++;
            sum += e.rt;
        }
        String adj = scored >= 4 && sum / scored >= 85 ? "acclaimed " : scored >= 4 && sum / scored <= 60 ? "crowd-pleasing " : "";
        int seen = d.films + d.series;
        String noun = seen >= 5 && d.series >= seen * 0.6f ? "series" : seen >= 5 && d.films >= seen * 0.6f ? "films" : "films and series";
        StringBuilder s = new StringBuilder(adj + Taste.join(lower) + " " + noun);
        String decade = favouriteDecade(d);
        if (!decade.isEmpty()) s.append(", mostly from ").append(decade);
        if (!d.when.isEmpty()) s.append(", usually ").append(d.when);
        s.append('.');
        return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    /** "the 1990s" when at least 40% of five or more dated titles watched are from one decade, else "". */
    static String favouriteDecade(Data d) {
        int total = 0, best = 0, at = 0;
        for (Map.Entry<Integer, Integer> e : d.decades.entrySet()) {
            total += e.getValue();
            if (e.getValue() > best) {
                best = e.getValue();
                at = e.getKey();
            }
        }
        return total >= 5 && best >= total * 0.4f ? "the " + at + "s" : "";
    }

    static String basis(Data d) {
        if (d.marked == 0) return "";
        String s = "From " + d.marked + (d.marked == 1 ? " title" : " titles") + " you marked";
        if (d.plays > 0) s += " and your last " + d.plays + (d.plays == 1 ? " play" : " plays") + " in IPTV";
        return s;
    }

    // ---- what's next ------------------------------------------------------------------------------------

    /**
     * Up to `most` recommendations, films and series taken in turn, each with the truest reason it fits: one of
     * the viewer's threads, their favourite decade, critics they agree with, a top IMDb score, or their genres.
     */
    static List<Pick> picks(Input in, Data d, int most) {
        List<String[]> films = new ArrayList<>(), shows = new ArrayList<>();
        for (String[] t : in.picks) if (t != null && t.length > 3) (t[3].startsWith("ts") ? shows : films).add(t);
        List<Pick> out = new ArrayList<>();
        for (int i = 0; out.size() < most && (i < films.size() || i < shows.size()); i++) {
            if (i < films.size()) out.add(new Pick(films.get(i), reason(films.get(i), in, d)));
            if (i < shows.size() && out.size() < most) out.add(new Pick(shows.get(i), reason(shows.get(i), in, d)));
        }
        return out;
    }

    static String reason(String[] t, Input in, Data d) {
        for (Connections.Connection c : in.threads) {
            Set<String> ids = in.threadIds.get(c.key);
            if (ids != null && ids.contains(t[3])) return "Another for your thread: " + threadName(c.label);
        }
        int year = parse(t[1]);
        String decade = favouriteDecade(d);
        if (year > 1900 && decade.equals("the " + year / 10 * 10 + "s")) return "From " + decade + ", your favourite decade";
        int rt = parse(t[2]);
        if (rt >= 90 && d.rated >= 5 && d.agree >= d.rated * 0.7f) return "Critics " + rt + "%, and you usually agree with them";
        double imdb = t.length > 5 ? parseD(t[5]) : 0;
        if (imdb >= 8) return "IMDb " + t[5] + ": among the best in your genres";
        String time = in.runtimes.get(t[3]);
        if (time != null && !time.isEmpty() && !t[3].startsWith("ts") && d.when.equals("in the evening")) return time + ": one evening";
        if (d.usual.isEmpty()) return "Popular, and well rated";
        List<String> two = new ArrayList<>();
        for (String u : d.usual) if (two.size() < 2) two.add(u.toLowerCase(Locale.US));
        return "Your kind of " + Taste.join(two);
    }

    /** "revenge stories" from "You keep watching: revenge stories". */
    static String threadName(String label) {
        return label.startsWith(Connections.THREAD_WORDS) ? label.substring(Connections.THREAD_WORDS.length()) : label;
    }

    static int parse(String s) {
        try {
            return s == null || s.isEmpty() ? -1 : Integer.parseInt(s.trim());
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    static double parseD(String s) {
        try {
            return s == null || s.isEmpty() ? 0 : Double.parseDouble(s.trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    // ---- badges -----------------------------------------------------------------------------------------

    /** The shelves badges stand on, in page order. */
    static final String[] SHELVES = {"Milestones", "Explorer", "Taste", "Habits", "Together"};

    /** Badges a child's profile shows: counting and kinds, nothing about critics or late nights. */
    private static final Set<String> KID_BADGES = new HashSet<>(java.util.Arrays.asList(
            "First mark", "Ten down", "Fifty", "Century", "Binger", "Explorer", "Light heart", "Good company"));

    static List<Badge> badges(Input in, Data d, Map<String, Integer> genres) {
        Calendar cal = calendar(in);
        int thisYear = cal.get(Calendar.YEAR), fresh = 0, classics = 0, inSync = 0, against = 0;
        for (Entry e : in.entries) {
            if (e.has(Library.WATCHED) && e.year >= thisYear) fresh++;
            if (e.has(Library.WATCHED) && e.year > 1900 && e.year < 1980) classics++;
            if (e.has(Library.LIKED) && e.rt >= 90) inSync++;
            if (e.has(Library.LIKED) && e.rt >= 0 && e.rt < 50) against++;
        }
        int night = 0;
        for (Play p : in.plays) {
            if (p.at <= 0) continue;
            cal.setTimeInMillis(p.at);
            int h = cal.get(Calendar.HOUR_OF_DAY);
            if (h >= 23 || h < 4) night++;
        }
        List<Badge> out = new ArrayList<>();
        int[] tints = {Ui.YELLOW, Ui.ORANGE, Ui.PINK, Ui.PURPLE, Ui.INDIGO, Ui.BLUE, Ui.TEAL, Ui.GREEN};
        add(out, "Milestones", "First mark", "First Light", "Mark your first title", "1", d.marked, 1);
        add(out, "Milestones", "Ten down", "Popcorn Regular", "Watch ten titles", "10", d.watched, 10);
        add(out, "Milestones", "Fifty", "Half-Century Club", "Watch fifty titles", "50", d.watched, 50);
        add(out, "Milestones", "Century", "Centurion", "Watch a hundred titles", "100", d.watched, 100);
        add(out, "Milestones", "Binger", "Box-Set Hero", "Watch five series", "TV", d.series, 5);
        add(out, "Explorer", "Explorer", "Genre Hopper", "Watch titles in eight different genres", "✦", count(genres), 8);
        add(out, "Explorer", "Time traveller", "Time Traveller", "Watch titles from four different decades", "∞", d.decades.size(), 4);
        add(out, "Explorer", "Classic", "Old Soul", "Watch something made before 1980", "♛", classics, 1);
        add(out, "Explorer", "Up to date", "Fresh Off the Press", "Watch five titles from this year", "★", fresh, 5);
        add(out, "Explorer", "Truth seeker", "Truth Seeker", "Watch ten documentaries", "DOC", get(genres, "doc"), 10);
        add(out, "Explorer", "Light heart", "Laugh Track", "Watch ten comedies", "HA", get(genres, "cmy"), 10);
        add(out, "Explorer", "Good company", "Family Night", "Watch five family titles", "♡", get(genres, "fml"), 5);
        add(out, "Taste", "Critic", "Tough Crowd", "Like ten titles and dislike five", "✎", Math.min(d.liked, 10) + Math.min(d.disliked, 5), 15);
        add(out, "Taste", "In sync", "In Sync", "Like ten titles the critics scored 90% or more", "90", inSync, 10);
        add(out, "Taste", "Against the grain", "Against the Grain", "Like three titles the critics scored under 50%", "⇄", against, 3);
        add(out, "Habits", "Collector", "Collector", "Keep twenty titles on your watchlist", "+20", d.watchlist, 20);
        add(out, "Habits", "Night owl", "Night Owl", "Start ten things in IPTV after 11 at night", "☾", night, 10);
        add(out, "Habits", "Marathon", "Marathon", "Play four episodes of one series in a day", "4×", marathon(in), 4);
        add(out, "Habits", "Year-rounder", "Year-Rounder", "Watch something in six different months", "◷", months(in), 6);
        add(out, "Together", "Fan", "Fan Club", "Follow five people", "☆", in.followed.size(), 5);
        add(out, "Together", "Thread puller", "Thread Puller", "Have three threads: things your liked titles share", "∿", in.threads.size(), 3);
        List<Badge> kept = new ArrayList<>();
        for (Badge b : out) if (!in.kid || KID_BADGES.contains(b.key)) kept.add(b);
        for (int i = 0; i < kept.size(); i++) kept.get(i).tint = tints[i % tints.length];
        for (Badge b : kept) b.hint = hint(b, d);
        return kept;
    }

    private static void add(List<Badge> out, String shelf, String key, String name, String what, String mark, int have, int need) {
        Badge b = new Badge();
        b.shelf = shelf;
        b.key = key;
        b.name = name;
        b.what = what;
        b.mark = mark;
        b.have = Math.min(have, need);
        b.need = need;
        out.add(b);
    }

    private static int count(Map<String, Integer> genres) {
        int n = 0;
        for (String g : genres.keySet()) if (!Taste.genreName(g).isEmpty()) n++;
        return n;
    }

    private static int get(Map<String, Integer> m, String k) {
        Integer v = m.get(k);
        return v == null ? 0 : v;
    }

    /** How many different months (of any year) have a title marked watched in them. */
    static int months(Input in) {
        Set<Integer> seen = new HashSet<>();
        Calendar cal = calendar(in);
        for (Entry e : in.entries) {
            if (!e.has(Library.WATCHED) || e.watchedAt <= 0) continue;
            cal.setTimeInMillis(e.watchedAt);
            seen.add(cal.get(Calendar.YEAR) * 12 + cal.get(Calendar.MONTH));
        }
        return seen.size();
    }

    /** The most episodes of one series played on one day, from IPTV's history. */
    static int marathon(Input in) {
        Map<String, Integer> perDay = new HashMap<>();
        Calendar cal = calendar(in);
        int best = 0;
        for (Play p : in.plays) {
            if (!p.episode() || p.at <= 0 || p.pos <= 0) continue;
            cal.setTimeInMillis(p.at);
            String k = p.itemKey + "|" + cal.get(Calendar.YEAR) + "|" + cal.get(Calendar.DAY_OF_YEAR);
            add(perDay, k, 1);
            best = Math.max(best, perDay.get(k));
        }
        return best;
    }

    /** What is left to do for a badge, in a few words: "Two more genres: try Western or War." */
    static String hint(Badge b, Data d) {
        if (b.earned()) return "Earned";
        int left = b.need - b.have;
        if (b.key.equals("Explorer") && !d.blindSpots.isEmpty()) {
            List<String> two = d.blindSpots.subList(0, Math.min(2, d.blindSpots.size()));
            return (left == 1 ? "One more genre" : words(left) + " more genres") + ": try " + join(two, " or ");
        }
        return left == 1 ? "One more to go" : words(left) + " more to go";
    }

    private static String words(int n) {
        String[] w = {"No", "One", "Two", "Three", "Four", "Five", "Six", "Seven", "Eight", "Nine", "Ten"};
        return n >= 0 && n < w.length ? w[n] : String.valueOf(n);
    }

    private static String join(List<String> parts, String last) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < parts.size(); i++) b.append(i == 0 ? "" : i == parts.size() - 1 ? last : ", ").append(parts.get(i));
        return b.toString();
    }

    /**
     * Badges earned that `had` (the keys told before, comma separated) does not have: {the keys now, the words to
     * tell} or null. Keys are the old names, so a badge earned before this page was redesigned is not told again.
     */
    static String[] newBadges(List<Badge> badges, String had) {
        String now = had, told = null;
        int more = 0;
        for (Badge b : badges) {
            if (!b.earned() || ("," + had + ",").contains("," + b.key + ",")) continue;
            now += (now.isEmpty() ? "" : ",") + b.key;
            if (told == null) told = b.name;
            else more++;
        }
        return told == null ? null : new String[]{now, told + (more > 0 ? "  and " + more + " more" : "")};
    }

    // ---- the year's story -------------------------------------------------------------------------------

    private static final String[] MONTHS = {"January", "February", "March", "April", "May", "June", "July", "August",
            "September", "October", "November", "December"};

    /** The story of one calendar year, card by card. Cards with nothing true to say are left out. */
    static List<Card> story(Data d, int year) {
        Input in = d.input;
        Calendar cal = calendar(in);
        boolean soFar = year == cal.get(Calendar.YEAR) && cal.get(Calendar.MONTH) < Calendar.DECEMBER;
        List<Entry> seen = new ArrayList<>();
        int[] months = new int[12];
        Map<String, Integer> genres = new HashMap<>(), people = new HashMap<>(), perDay = new HashMap<>();
        Map<Integer, Integer> decades = new TreeMap<>();
        for (Entry e : in.entries) {
            if (!e.has(Library.WATCHED) || e.when() <= 0) continue;
            cal.setTimeInMillis(e.when());
            if (cal.get(Calendar.YEAR) != year) continue;
            seen.add(e);
            months[cal.get(Calendar.MONTH)]++;
            add(perDay, cal.get(Calendar.DAY_OF_YEAR) + "", 1);
            for (String g : e.genres) if (!Taste.genreName(g).isEmpty()) add(genres, g, 1);
            for (String p : e.people) if (!p.isEmpty()) add(people, p, 1);
            if (e.year > 1900) add(decades, e.year / 10 * 10, 1);
        }
        List<Play> plays = new ArrayList<>();
        for (Play p : in.plays) {
            if (p.at <= 0) continue;
            cal.setTimeInMillis(p.at);
            if (cal.get(Calendar.YEAR) == year) plays.add(p);
        }
        List<Card> out = new ArrayList<>();
        Card c = card(out, d.kid ? "Hello" : "Start", (d.kid ? "MY " : "YOUR ") + year, Ui.FOCUS);
        if (seen.isEmpty()) {
            c.big = d.kid ? "Nothing yet!" : "Nothing yet";
            c.line = d.kid ? "Watch something and say you watched it: your year shows up here."
                    : "Mark titles as watched " + (soFar ? "and this year's story writes itself." : "and a year's story is told here.");
            return out;
        }
        c.big = seen.size() + (seen.size() == 1 ? (d.kid ? " show" : " title") : (d.kid ? " shows" : " titles"));
        c.line = d.kid ? "You watched all these" + (soFar ? " so far this year!" : " this year!")
                : "marked as watched" + (soFar ? " so far this year" : " in " + year) + ". Here is what they say.";
        c.foot = "Right: next";

        if (!d.kid) hours(out, seen, plays);
        genreCard(out, genres, seen.size(), d.kid);
        titleCard(out, seen, d.kid);
        if (seen.size() >= 3) monthsCard(out, months, d.kid);
        if (!d.kid) binge(out, plays, perDay, year, in);
        if (!d.kid) criticsCard(out, seen);
        if (!d.kid) peopleCard(out, people);
        if (!d.kid) surprise(out, seen, plays, decades, year, in);

        Card end = card(out, "The end", (d.kid ? "WHAT A YEAR" : "THAT WAS " + year), Ui.FOCUS);
        end.big = soFar ? year + " so far" : "That was " + year;
        int got = 0;
        for (Badge b : d.badges) if (b.earned()) got++;
        end.line = got + (got == 1 ? " badge" : " badges") + " earned" + (d.kid ? "!" : "  ·  " + d.watchlist + " on your watchlist for what's next");
        return out;
    }

    private static Card card(List<Card> out, String chapter, String kicker, int color) {
        Card c = new Card();
        c.chapter = chapter;
        c.kicker = kicker;
        c.color = color;
        out.add(c);
        return c;
    }

    /**
     * About how many hours: films by their running time where it was known when marked, and what IPTV played (to
     * where it stopped). A film both marked and played in IPTV is counted once.
     */
    static long[] hoursOf(List<Entry> seen, List<Play> plays) {
        long filmMin = 0, iptvMs = 0;
        Set<String> counted = new HashSet<>();
        for (Entry e : seen) if (!e.series() && e.minutes > 0) {
            filmMin += e.minutes;
            counted.add(plain(e.title));
        }
        for (Play p : plays) {
            if (p.live() || (!p.episode() && counted.contains(plain(p.name)))) continue;
            iptvMs += p.seenMs();
        }
        return new long[]{filmMin, iptvMs / 60_000};
    }

    /** A name for matching: lower case, letters and digits only. */
    static String plain(String s) {
        return s == null ? "" : s.toLowerCase(Locale.US).replaceAll("[^\\p{L}\\p{N}]", "");
    }

    private static void hours(List<Card> out, List<Entry> seen, List<Play> plays) {
        long[] m = hoursOf(seen, plays);
        long all = m[0] + m[1];
        if (all < 60) return;
        Card c = card(out, "Hours", "TIME WELL SPENT", Ui.INDIGO);
        c.big = "≈ " + Math.round(all / 60.0) + " hours";
        c.line = all >= 24 * 60 ? "That is more than " + all / (24 * 60) + (all >= 48 * 60 ? " whole days" : " whole day") + " of watching." : "of films and episodes.";
        c.foot = "An estimate: " + (m[0] > 0 ? "films by their running time (" + Math.round(m[0] / 60.0) + " h)" : "")
                + (m[0] > 0 && m[1] > 0 ? ", " : "") + (m[1] > 0 ? "IPTV by where you stopped (" + Math.round(m[1] / 60.0) + " h)" : "") + ".";
    }

    /** `n` of `of` as a whole percent (0 when there is nothing to count). */
    static int percentOf(int n, int of) {
        return of <= 0 ? 0 : Math.round(n * 100f / of);
    }

    private static void genreCard(List<Card> out, Map<String, Integer> genres, int titles, boolean kid) {
        List<String> top = Taste.top(genres, 5);
        if (top.isEmpty()) return;
        String g = top.get(0);
        Card c = card(out, "Genre", kid ? "YOUR FAVOURITE KIND" : "YOUR GENRE", Taste.genreColor(g));
        c.big = Taste.genreName(g);
        // The line and the legend under the bar both count titles (57% of them are dramas): the legend used to give
        // each genre's share of all the genre tags (25%), which read as contradicting "49 of your 86 titles".
        c.line = kid ? genres.get(g) + " of your shows were " + Taste.genreName(g) + "!"
                : "In " + genres.get(g) + " of your " + titles + " titles (" + percentOf(genres.get(g), titles) + "%)"
                + (top.size() > 2 ? ". Then " + Taste.genreName(top.get(1)) + " and " + Taste.genreName(top.get(2)) + "." : ".");
        if (!kid) c.foot = "Share of your titles in each genre: a title with several genres counts in each.";
        c.of = titles;
        c.chart = "genres";
        c.values = new int[top.size()];
        c.colors = new int[top.size()];
        c.labels = new String[top.size()];
        for (int i = 0; i < top.size(); i++) {
            c.values[i] = genres.get(top.get(i));
            c.colors[i] = Taste.genreColor(top.get(i));
            c.labels[i] = Taste.genreName(top.get(i));
        }
    }

    /** The title of the year: the best-scored one liked, else the best-scored one watched. */
    private static void titleCard(List<Card> out, List<Entry> seen, boolean kid) {
        Entry best = null;
        for (Entry e : seen) {
            boolean better = best == null || (e.has(Library.LIKED) && !best.has(Library.LIKED))
                    || (e.has(Library.LIKED) == best.has(Library.LIKED) && e.imdb > best.imdb);
            if (better) best = e;
        }
        if (best == null) return;
        Card c = card(out, "Title", kid ? "YOUR STAR SHOW" : "TITLE OF THE YEAR", Ui.YELLOW);
        c.big = best.title;
        c.item = best.item();
        List<String> bits = new ArrayList<>();
        if (best.year > 0) bits.add(String.valueOf(best.year));
        if (best.has(Library.LIKED)) bits.add(kid ? "You loved it!" : "You liked it");
        if (!kid && best.imdb > 0) bits.add(String.format(Locale.US, "IMDb %.1f", best.imdb));
        if (!kid && best.rt >= 0) bits.add("Rotten Tomatoes " + best.rt + "%");
        StringBuilder s = new StringBuilder();
        for (String b : bits) s.append(s.length() == 0 ? "" : "   ·   ").append(b);
        c.line = s.toString();
    }

    private static void monthsCard(List<Card> out, int[] months, boolean kid) {
        int best = 0, quiet = -1;
        for (int i = 1; i < 12; i++) if (months[i] > months[best]) best = i;
        for (int i = 0; i < 12; i++) if (months[i] > 0 && (quiet < 0 || months[i] < months[quiet])) quiet = i;
        Card c = card(out, "Months", kid ? "YOUR BUSIEST MONTH" : "MONTH BY MONTH", Ui.TEAL);
        c.big = MONTHS[best];
        c.line = (kid ? "You watched " + months[best] + " that month!" : "Your busiest month: " + months[best] + (months[best] == 1 ? " title" : " titles"))
                + (!kid && quiet >= 0 && quiet != best ? ". The quietest: " + MONTHS[quiet] + "." : "");
        c.chart = "months";
        c.values = months.clone();
        c.labels = new String[]{"J", "F", "M", "A", "M", "J", "J", "A", "S", "O", "N", "D"};
    }

    /** The binge of the year: the series with most episodes played in IPTV; else the day with most titles marked. */
    private static void binge(List<Card> out, List<Play> plays, Map<String, Integer> perDay, int year, Input in) {
        Map<String, Integer> eps = new HashMap<>(), days = new HashMap<>();
        Map<String, String> names = new HashMap<>();
        Calendar cal = calendar(in);
        for (Play p : plays) {
            if (!p.episode() || p.pos <= 0) continue;
            add(eps, p.itemKey, 1);
            names.put(p.itemKey, p.name);
            cal.setTimeInMillis(p.at);
            add(days, p.itemKey + "|" + cal.get(Calendar.DAY_OF_YEAR), 1);
        }
        List<String> top = Taste.top(eps, 1);
        if (!top.isEmpty() && eps.get(top.get(0)) >= 3) {
            String k = top.get(0);
            int most = 0, day = 0;
            for (Map.Entry<String, Integer> e : days.entrySet()) {
                if (e.getKey().startsWith(k + "|") && e.getValue() > most) {
                    most = e.getValue();
                    day = Integer.parseInt(e.getKey().substring(k.length() + 1));
                }
            }
            Card c = card(out, "Binge", "BINGE OF THE YEAR", Ui.ORANGE);
            c.big = names.get(k);
            c.line = eps.get(k) + " episodes played in IPTV" + (most >= 2 ? ", " + most + " of them on " + dayWords(year, day, in) : "") + ".";
            return;
        }
        List<String> busy = Taste.top(perDay, 1);
        if (busy.isEmpty() || perDay.get(busy.get(0)) < 3) return;
        Card c = card(out, "Binge", "YOUR BIGGEST DAY", Ui.ORANGE);
        c.big = dayWords(year, Integer.parseInt(busy.get(0)), in);
        c.line = perDay.get(busy.get(0)) + " titles marked as watched in one day.";
    }

    /** "14 March" for a day of the year. */
    static String dayWords(int year, int dayOfYear, Input in) {
        Calendar cal = calendar(in);
        cal.set(Calendar.YEAR, year);
        cal.set(Calendar.DAY_OF_YEAR, dayOfYear);
        return cal.get(Calendar.DAY_OF_MONTH) + " " + MONTHS[cal.get(Calendar.MONTH)];
    }

    private static void criticsCard(List<Card> out, List<Entry> seen) {
        int rated = 0, agree = 0;
        Entry loved = null, panned = null;
        for (Entry e : seen) {
            if (e.rt < 0 || !(e.has(Library.LIKED) || e.has(Library.DISLIKED))) continue;
            boolean liked = e.has(Library.LIKED), fresh = e.rt >= 60;
            rated++;
            if (liked == fresh) agree++;
            if (liked && !fresh && (loved == null || e.rt < loved.rt)) loved = e;
            if (!liked && e.rt >= 75 && (panned == null || e.rt > panned.rt)) panned = e;
        }
        if (rated < 4) return;
        Card c = card(out, "Critics", "YOU AND THE CRITICS", Ui.RED);
        int tens = Math.round(agree * 10f / rated);
        c.big = tens + " in 10";
        c.line = tens >= 7 ? "times you agreed with Rotten Tomatoes. Great minds." : tens <= 4 ? "times you agreed with Rotten Tomatoes. You know your own mind."
                : "times you agreed with Rotten Tomatoes.";
        if (loved != null) c.foot = "You liked " + loved.title + ". Critics gave it " + loved.rt + "%.";
        else if (panned != null) c.foot = "Critics gave " + panned.title + " " + panned.rt + "%. You did not like it.";
        c.foot = c.foot.isEmpty() ? "From " + rated + " titles you liked or disliked that critics scored." : c.foot;
    }

    private static void peopleCard(List<Card> out, Map<String, Integer> people) {
        List<String> top = Taste.top(people, 3);
        if (top.isEmpty() || people.get(top.get(0)) < 2) return;
        Card c = card(out, "People", "SEEN MOST", Ui.PURPLE);
        c.big = top.get(0);
        c.line = "in " + people.get(top.get(0)) + " of the titles you watched"
                + (top.size() > 2 && people.get(top.get(1)) >= 2 ? ". Then " + top.get(1) + " and " + top.get(2) + "." : ".");
    }

    /** One surprising thing, the first that is true: the oldest title, a night owl, decades travelled, the longest film. */
    private static void surprise(List<Card> out, List<Entry> seen, List<Play> plays, Map<Integer, Integer> decades, int year, Input in) {
        Entry oldest = null, longest = null;
        for (Entry e : seen) {
            if (e.year > 1900 && (oldest == null || e.year < oldest.year)) oldest = e;
            if (!e.series() && e.minutes > 0 && (longest == null || e.minutes > longest.minutes)) longest = e;
        }
        int night = 0;
        Calendar cal = calendar(in);
        for (Play p : plays) {
            cal.setTimeInMillis(p.at);
            int h = cal.get(Calendar.HOUR_OF_DAY);
            if (h >= 22 || h < 4) night++;
        }
        Card c;
        if (oldest != null && year - oldest.year >= 30) {
            c = card(out, "Surprise", "THE OLDEST THING YOU WATCHED", Ui.MINT);
            c.big = String.valueOf(oldest.year);
            c.line = oldest.title + ": made " + (year - oldest.year) + " years before you saw it.";
            c.item = oldest.item();
        } else if (plays.size() >= 8 && night >= plays.size() * 0.3f) {
            c = card(out, "Surprise", "NIGHT OWL", Ui.INDIGO);
            c.big = Math.round(night * 100f / plays.size()) + "%";
            c.line = "of what you played in IPTV started after 10 at night.";
        } else if (decades.size() >= 4) {
            c = card(out, "Surprise", "TIME TRAVELLER", Ui.MINT);
            Integer first = ((TreeMap<Integer, Integer>) decades).firstKey(), last = ((TreeMap<Integer, Integer>) decades).lastKey();
            c.big = decades.size() + " decades";
            c.line = "From the " + first + "s to the " + last + "s, in one year.";
        } else if (longest != null && longest.minutes >= 140) {
            c = card(out, "Surprise", "YOUR LONGEST SIT", Ui.MINT);
            c.big = longest.minutes / 60 + "h " + longest.minutes % 60 + "m";
            c.line = longest.title + ". Snacks were needed.";
            c.item = longest.item();
        }
    }
}
