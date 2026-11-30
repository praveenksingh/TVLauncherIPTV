package com.gathin.tvhome;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The IPTV home's score line: today's and tomorrow's games of the teams followed, with the live score; and its last
 * row, every game of the big football leagues today and tomorrow and Formula 1's sessions this week (`loadBig`).
 * Fixtures, scores and who shows each game come from ESPN's public team pages (no account). Each game is matched to a channel in the IPTV list by its broadcaster's name; a game only on a
 * streaming service opens that service's app instead (or its Appstore page, if the app is not on the stick).
 */
final class Sports {
    private Sports() {
    }

    private static final String TAG = "Sports";
    private static final String BASE = "https://site.api.espn.com/apis/site/v2/sports/";

    /** Followed until the viewer changes it: Vanderbilt and Tennessee in each college sport, the Titans, Chelsea, the Knicks. path|id|name|league. */
    static final String DEFAULT_TEAMS = "football/college-football|2633|Tennessee|College Football\n"
            + "basketball/mens-college-basketball|2633|Tennessee|Men's College Basketball\n"
            + "basketball/womens-college-basketball|2633|Tennessee|Women's College Basketball\n"
            + "football/college-football|238|Vanderbilt|College Football\n"
            + "basketball/mens-college-basketball|238|Vanderbilt|Men's College Basketball\n"
            + "basketball/womens-college-basketball|238|Vanderbilt|Women's College Basketball\n"
            + "football/nfl|10|Titans|NFL\n"
            + "soccer/eng.1|363|Chelsea|Premier League\n"
            + "basketball/nba|18|Knicks|NBA";

    static final class Team {
        String id = "", name = "", nick = "", abbr = "", logo = "", score = "";
        /** Other names for matching a channel: the full name ("Crystal Palace"), and the looser ones, the city
         *  ("New York") and the nickname ("Eagles"), which other teams can share. */
        String full = "", place = "", also = "";
        int rank = 99;
        boolean fav;
    }

    static final class Game {
        String id = "", path = "", leagueName = "", state = "pre", detail = "";
        long start;
        int period;                                // the quarter, half or period ESPN gives (0 before the start)
        boolean atBreak;                           // between quarters or halves (ESPN: end of period, halftime)
        Team away = new Team(), home = new Team();
        List<String> on = new ArrayList<>();      // broadcasters, as ESPN writes them
        Xtream.Item channel;                       // the IPTV channel showing it, if one was found
        String app = "", appPkg = "";              // else the streaming service showing it

        /**
         * Set when the game was on at the last answer, ESPN has not answered for a few minutes since, and the
         * score shown would be frozen: the game stays, without its score, as "Score unavailable", not as live.
         */
        boolean stale;

        /**
         * Put on Home's last row. A game kept off it (a finished practice, a weekend whose race is over) is still
         * loaded, so a card already on the row while the selector is there gets its Final.
         */
        boolean onRow = true;

        /**
         * ESPN has not set the kick-off time yet (timeValid false: it gives the day at 05:00Z, which read as "Sat
         * 11:00 PM" for a Sunday game). Shown as "Sun · time TBD", and never "about to start".
         */
        boolean timeTbd;

        /** What a game that will not be played as listed says: "Postponed", "Canceled" (state "off"). */
        String offWords = "Postponed";

        /** Stopped and not finished (state "post"): kept for its day like a finished game, reading "Abandoned". */
        boolean abandoned;

        boolean live() {
            return playing() && !stale;
        }

        /** On at the last answer from ESPN, even if that answer is old (see stale). */
        boolean playing() {
            return "in".equals(state);
        }

        boolean done() {
            return "post".equals(state);
        }

        /** A Formula 1 session: `away` holds the Grand Prix, `home` the session ("Race", "Qualifying"). */
        boolean race() {
            return path.startsWith("racing/");
        }
    }

    // ---- what the viewer chose ----------------------------------------------------------------------

    /** The teams followed, each {ESPN path, id, name, league}. */
    static List<String[]> teams(SharedPreferences p) {
        List<String[]> out = new ArrayList<>();
        for (String s : p.getString("sport_teams", DEFAULT_TEAMS).split("\n")) {
            String[] f = s.split("\\|", 4);
            if (f.length == 4) out.add(f);
        }
        return out;
    }

    private static void save(SharedPreferences p, List<String[]> all) {
        StringBuilder b = new StringBuilder();
        for (String[] f : all) {
            if (b.length() > 0) b.append('\n');
            b.append(f[0]).append('|').append(f[1]).append('|').append(f[2].replace("|", " ").replace("\n", " ")).append('|').append(f[3].replace("|", " "));
        }
        p.edit().putString("sport_teams", b.toString()).apply();
    }

    static void add(SharedPreferences p, String[] team) {
        List<String[]> all = teams(p);
        for (String[] f : all) if (f[0].equals(team[0]) && f[1].equals(team[1])) return;
        all.add(team);
        save(p, all);
    }

    static void remove(SharedPreferences p, String[] team) {
        List<String[]> all = teams(p);
        for (java.util.Iterator<String[]> it = all.iterator(); it.hasNext(); ) {
            String[] f = it.next();
            if (f[0].equals(team[0]) && f[1].equals(team[1])) it.remove();
        }
        save(p, all);
    }

    /** A followed team: the same team in the same league (a football club in any competition). */
    private static boolean isFav(SharedPreferences p, String path, String id) {
        for (String[] f : teams(p))
            if (f[1].equals(id) && (f[0].equals(path) || (f[0].startsWith("soccer/") && path.startsWith("soccer/")))) return true;
        return false;
    }

    /** The one game pulled to the top of Home, by its id; "" for none. */
    static String tracked(SharedPreferences p) {
        return p.getString("sport_track", "");
    }

    static void track(SharedPreferences p, Game g) {
        p.edit().putString("sport_track", g == null ? "" : g.id).apply();
    }

    /** Whether live games of the followed teams are tracked by themselves (as if Track had been chosen on each). */
    static boolean autoTrack(SharedPreferences p) {
        return p.getBoolean("sport_auto", false);
    }

    /** The games tracked now: the one chosen with Track; with auto-track on, every followed team's game on now or within 15 minutes. */
    static java.util.Set<String> trackedIds(SharedPreferences p, List<Game> games) {
        java.util.Set<String> out = new java.util.LinkedHashSet<>();
        String chosen = tracked(p);
        long now = System.currentTimeMillis();
        for (Game g : games)
            // playing(), not live(): a game whose score is stale for a few minutes is still on, and stays tracked.
            if (g.id.equals(chosen) || (autoTrack(p) && (g.playing() || aboutToStart(g, now)))) out.add(g.id);
        return out;
    }

    /**
     * A game not begun yet that starts within 15 minutes, or whose listed start has passed (a late kick-off): watched
     * every minute, so its start is told.
     */
    static boolean aboutToStart(String state, long start, long now) {
        return "pre".equals(state) && start - now < 15 * 60_000L;
    }

    /** As above, never for a game whose kick-off time is not set yet (see Game.timeTbd). */
    static boolean aboutToStart(Game g, long now) {
        return !g.timeTbd && aboutToStart(g.state, g.start, now);
    }

    /**
     * The words for a game that will not be played as listed, from ESPN's status name; null for any other. An
     * abandoned match comes with state "post" and its part score, and used to read "Final".
     */
    static String offWords(String status) {
        switch (status == null ? "" : status) {
            case "STATUS_POSTPONED":
                return "Postponed";
            case "STATUS_CANCELED":
                return "Canceled";
            case "STATUS_ABANDONED":
                return "Abandoned";
            default:
                return null;
        }
    }

    /**
     * Puts ESPN's status name on a game. Postponed and canceled games go to state "off" (left off the row). An
     * abandoned one was played in part: it stays "post", so it keeps its card and its tracking for the day like a
     * finished game, and reads "Abandoned" instead of "Final".
     */
    static void markOff(Game g, String status) {
        String off = offWords(status);
        if (off == null) return;
        if ("STATUS_ABANDONED".equals(status)) {
            g.state = "post";
            g.abandoned = true;
        } else {
            g.state = "off";
            g.offWords = off;
        }
    }

    /**
     * What an alert watches in a game. Football, soccer, hockey and baseball: the state and the score, so each score
     * is told. Basketball scores every minute, so there it is the state and the quarter (or half): the alert comes at
     * each break and at the end, with the score as it stands.
     */
    static String alertKey(Game g) {
        return alertKey(g.state, g.period, g.away.score, g.home.score, g.path.startsWith("basketball/"), g.atBreak);
    }

    static String alertKey(String state, int period, String away, String home, boolean basketball) {
        return alertKey(state, period, away, home, basketball, false);
    }

    /**
     * Basketball counts the periods finished: at the break after the first quarter that is 1, and it stays 1 when the
     * second quarter starts, so there is one note per break (at the break, when ESPN says so; else as the next starts).
     */
    static String alertKey(String state, int period, String away, String home, boolean basketball, boolean atBreak) {
        int finished = atBreak ? period : Math.max(0, period - 1);
        return state + "|" + (basketball ? "p" + finished : away + "-" + home);
    }

    /** The alert's heading for a change between two keys: "Started", "Final", "Update" (a new quarter) or "Score". */
    static String alertHead(String was, String now) {
        String a = was.substring(0, was.indexOf('|')), b = now.substring(0, now.indexOf('|'));
        if (!a.equals(b)) return "in".equals(b) ? "Started" : "post".equals(b) ? "Final" : "Update";
        return now.contains("|p") ? "Update" : "Score";
    }

    /** Teams matching words ("arsenal", "lakers"): {path, id, name, league}. Network: off the main thread. */
    /** Teams for a search; null when ESPN could not be reached (not the same as "no teams found"). */
    static List<String[]> search(String words) {
        List<String[]> out = new ArrayList<>();
        try {
            JSONArray items = new JSONObject(Weather.get("https://site.api.espn.com/apis/common/v3/search?type=team&limit=25&query="
                    + java.net.URLEncoder.encode(words, "UTF-8"))).optJSONArray("items");
            List<String> sports = java.util.Arrays.asList("football", "basketball", "soccer", "baseball", "hockey");
            for (int i = 0; items != null && i < items.length(); i++) {
                JSONObject t = items.getJSONObject(i);
                String sport = t.optString("sport"), league = t.optString("defaultLeagueSlug", t.optString("league"));
                if (!sports.contains(sport) || league.isEmpty() || league.matches(".*(friendly|u1\\d|u2\\d|promotion|intercontinental).*")) continue;
                out.add(new String[]{sport + "/" + league, t.optString("id"), t.optString("displayName"), leagueName(sport + "/" + league, t.optString("label"))});
            }
        } catch (Exception e) {
            Log.w(TAG, "team search failed: " + e.getClass().getSimpleName());
            return null;
        }
        return out;
    }

    private static String leagueName(String path, String label) {
        switch (path) {
            case "football/college-football": return "College Football";
            case "basketball/mens-college-basketball": return "Men's College Basketball";
            case "basketball/womens-college-basketball": return "Women's College Basketball";
            case "football/nfl": return "NFL";
            case "basketball/nba": return "NBA";
            case "basketball/wnba": return "WNBA";
            case "baseball/mlb": return "MLB";
            case "hockey/nhl": return "NHL";
            case "soccer/eng.1": return "Premier League";
            case "soccer/esp.1": return "La Liga";
            case "soccer/ita.1": return "Serie A";
            case "soccer/ger.1": return "Bundesliga";
            case "soccer/fra.1": return "Ligue 1";
            case "soccer/usa.1": return "MLS";
            default: return label.replace(" Team", "").replace("Soccer", "Football");
        }
    }

    // ---- fetching -----------------------------------------------------------------------------------

    private static Game game(SharedPreferences p, String path, String leagueName, JSONObject e) throws Exception {
        JSONObject c = e.getJSONArray("competitions").getJSONObject(0);
        Game g = new Game();
        g.id = path + ":" + e.optString("id");
        g.path = path;
        g.leagueName = leagueName;
        g.start = parseTime(e.optString("date"));
        JSONObject st = e.optJSONObject("status");
        if (st == null) st = c.optJSONObject("status");
        JSONObject type = st == null ? null : st.optJSONObject("type");
        if (type != null) {
            g.state = type.optString("state", "pre");
            g.detail = type.optString("shortDetail", "");
            g.period = st.optInt("period", 0);
            String nm = type.optString("name", "");
            g.atBreak = nm.contains("END_PERIOD") || nm.contains("HALFTIME");
            if (type.optBoolean("completed") && "pre".equals(g.state)) g.state = "post";
            markOff(g, type.optString("name"));
        }
        g.timeTbd = !c.optBoolean("timeValid", true);
        JSONArray teams = c.optJSONArray("competitors");
        for (int i = 0; teams != null && i < teams.length(); i++) {
            JSONObject x = teams.getJSONObject(i);
            JSONObject t = x.optJSONObject("team");
            if (t == null) continue;
            Team team = "home".equals(x.optString("homeAway")) ? g.home : g.away;
            team.id = t.optString("id");
            team.name = t.optString("shortDisplayName", t.optString("displayName"));
            team.abbr = t.optString("abbreviation");
            team.nick = t.optString("name", "");
            // A team's own page (nextEvent) has no "name": its full name, city and nickname still match channels.
            team.full = t.optString("displayName", "");
            team.place = t.optString("location", "");
            team.also = t.optString("nickname", "");
            team.logo = t.optString("logo");
            if (team.logo.isEmpty()) {
                JSONArray logos = t.optJSONArray("logos");
                if (logos != null && logos.length() > 0) team.logo = logos.getJSONObject(0).optString("href");
            }
            Object sc = x.opt("score");
            team.score = sc instanceof JSONObject ? ((JSONObject) sc).optString("displayValue", "") : x.optString("score", "");
            JSONObject r = x.optJSONObject("curatedRank");
            if (r != null) team.rank = r.optInt("current", 99);
            team.fav = isFav(p, path, team.id);
        }
        JSONArray bc = c.optJSONArray("broadcasts");
        for (int i = 0; bc != null && i < bc.length(); i++) {
            JSONObject media = bc.getJSONObject(i).optJSONObject("media");
            if (media != null && !media.optString("shortName").isEmpty() && !g.on.contains(media.optString("shortName"))) g.on.add(media.optString("shortName"));
            JSONArray names = bc.getJSONObject(i).optJSONArray("names");
            for (int j = 0; names != null && j < names.length(); j++) {
                String n = names.optString(j).trim();
                if (!n.isEmpty() && !g.on.contains(n)) g.on.add(n);
            }
        }
        return g;
    }

    /** How long a live game's last score is shown while ESPN does not answer. */
    static final long STALE_MS = 5 * 60_000L;

    /**
     * A game kept from an answer read at `readAt` because the newer request failed: once that answer is over a few
     * minutes old, a game that was on loses its live state on screen (its score, and an F1 leader, would be frozen).
     * A fresh answer brings new games, so nothing here needs undoing.
     */
    static void markStale(Game g, long readAt, long now) {
        if (!g.playing() || now - readAt <= STALE_MS) return;
        g.stale = true;
        int leader = g.home.name.indexOf("   ·   Leader");
        if (g.race() && leader > 0) g.home.name = g.home.name.substring(0, leader);
    }

    private static long parseTime(String iso) {
        for (String pat : new String[]{"yyyy-MM-dd'T'HH:mm'Z'", "yyyy-MM-dd'T'HH:mm:ss'Z'"}) {
            try {
                SimpleDateFormat f = new SimpleDateFormat(pat, Locale.US);
                f.setTimeZone(TimeZone.getTimeZone("UTC"));
                return f.parse(iso).getTime();
            } catch (Exception ignored) {
            }
        }
        return 0;
    }

    private static final java.util.concurrent.ExecutorService NET = java.util.concurrent.Executors.newFixedThreadPool(6);

    /** The next (or current) game of one team, from ESPN's page for the team; kept a minute near a game. */
    private static final Map<String, Game> nextOf = new ConcurrentHashMap<>();
    private static final Map<String, Long> nextAt = new ConcurrentHashMap<>();

    private static Game teamNext(SharedPreferences p, String[] team) {
        String key = team[0] + "/" + team[1];
        Game have = nextOf.get(key);
        Long at = nextAt.get(key);
        long fresh = have != null && (have.playing() || have.start - System.currentTimeMillis() < 3600_000L) ? 60_000L : 15 * 60_000L;
        if (at != null && System.currentTimeMillis() - at < fresh) return have;
        try {
            JSONArray ev = new JSONObject(Weather.get(BASE + team[0] + "/teams/" + team[1])).getJSONObject("team").optJSONArray("nextEvent");
            Game g = ev == null || ev.length() == 0 ? null : game(p, team[0], team[3], ev.getJSONObject(0));
            // A canceled or postponed next game hides nothing: the one after it is taken from the team's schedule.
            if (g != null && "off".equals(g.state)) g = fromSchedule(p, team, false);
            noteNext(p, team, g);
            if (g != null) nextOf.put(key, g);
            else nextOf.remove(key);
            nextAt.put(key, System.currentTimeMillis());
            return g;
        } catch (Exception e) {
            Log.w(TAG, "team failed: " + key + " " + e.getClass().getSimpleName());
            if (have != null && at != null) markStale(have, at, System.currentTimeMillis());
            return have;
        }
    }

    // ESPN's page for a team moves its next game on to the following one at kick-off, so the game being played (and
    // its Final) is never on it. The game last seen there as next is remembered in the profile; when the page moves
    // on and that game has begun today, it is the team's game of the day, read by itself (a small answer) every
    // minute while it is on and not again once it is over. Teams that do not play today cost nothing more.
    private static final String NEXT = "sport_next", BEGAN = "sport_began";
    private static final Object MEMO = new Object();

    /** A remembered "event id|start" for a team, from the profile's lines "team=id|start"; null if none. */
    private static String[] memo(SharedPreferences p, String which, String team) {
        synchronized (MEMO) {
            for (String line : p.getString(which, "").split("\n")) {
                int eq = line.lastIndexOf('=');
                if (eq > 0 && line.substring(0, eq).equals(team)) {
                    String[] f = line.substring(eq + 1).split("\\|");
                    if (f.length == 2) return f;
                }
            }
            return null;
        }
    }

    /** Sets (or with null clears) a team's remembered "event id|start"; written only when it changes. */
    private static void memo(SharedPreferences p, String which, String team, String value) {
        synchronized (MEMO) {
            StringBuilder b = new StringBuilder();
            String was = null;
            for (String line : p.getString(which, "").split("\n")) {
                int eq = line.lastIndexOf('=');
                if (eq <= 0) continue;
                if (line.substring(0, eq).equals(team)) was = line.substring(eq + 1);
                else b.append(b.length() > 0 ? "\n" : "").append(line);
            }
            if (value == null ? was == null : value.equals(was)) return;
            if (value != null) b.append(b.length() > 0 ? "\n" : "").append(team).append('=').append(value);
            p.edit().putString(which, b.toString()).apply();
        }
    }

    /**
     * Whether a game the team's page showed as next, and no longer shows, has begun and belongs to today's games:
     * its start has come (ESPN moves on at kick-off), and it began today or late last night (still on after midnight).
     */
    static boolean begunToday(long start, long now, long dayStart) {
        return start > 0 && start <= now + 15 * 60_000L && start >= dayStart - 12 * 3600_000L;
    }

    private static String eventId(String[] team, Game g) {
        return g.id.substring(team[0].length() + 1);
    }

    /** Called with each new answer from the team's page: notes a next game that the page has moved on from. */
    private static void noteNext(SharedPreferences p, String[] team, Game g) {
        String key = team[0] + "/" + team[1];
        String[] was = memo(p, NEXT, key);
        if (was == null) {
            // Never seen before (a team just added, the first start after this update): its game may be on now.
            Game today = fromSchedule(p, team, true);
            if (today != null) memo(p, BEGAN, key, eventId(team, today) + "|" + today.start);
        } else if (g == null || !eventId(team, g).equals(was[0])) {
            long start = 0;
            try {
                start = Long.parseLong(was[1]);
            } catch (NumberFormatException ignored) {
            }
            if (begunToday(start, System.currentTimeMillis(), startOfToday())) memo(p, BEGAN, key, was[0] + "|" + start);
        }
        // "none" when the page has no next game (season over), so a team is not taken for new again.
        memo(p, NEXT, key, g == null || "off".equals(g.state) ? "none|0" : eventId(team, g) + "|" + g.start);
    }

    /** One team's schedule as last read: {when read (Long), its games (List<Game>)}; read at most every three hours. */
    private static final Map<String, Object[]> schedules = new ConcurrentHashMap<>();

    /**
     * From the team's schedule: with `today`, its game on now or finished today; else its next game still to come
     * that is not canceled or postponed. Null if none, or if the schedule cannot be read. Soccer schedules list only
     * the league and not the cups, so for a club this is a best try.
     */
    private static Game fromSchedule(SharedPreferences p, String[] team, boolean today) {
        // A soccer schedule lists results unless asked for fixtures.
        String address = BASE + team[0] + "/teams/" + team[1] + "/schedule" + (today || !team[0].startsWith("soccer/") ? "" : "?fixture=true");
        Object[] have = schedules.get(address);
        long now = System.currentTimeMillis();
        List<Game> all;
        if (have != null && now - (Long) have[0] < 3 * 3600_000L) {
            @SuppressWarnings("unchecked") List<Game> was = (List<Game>) have[1];
            all = was;
        } else {
            all = new ArrayList<>();
            try {
                JSONArray ev = new JSONObject(Weather.get(address)).optJSONArray("events");
                for (int i = 0; ev != null && i < ev.length(); i++) {
                    try {
                        all.add(game(p, team[0], team[3], ev.getJSONObject(i)));
                    } catch (Exception ignored) {
                    }
                }
                schedules.put(address, new Object[]{now, all});
            } catch (Exception e) {
                Log.w(TAG, "schedule failed: " + team[0] + "/" + team[1] + " " + e.getClass().getSimpleName());
                return null;
            }
        }
        Game best = null;
        long dayStart = startOfToday();
        for (Game g : all) {
            boolean fits = today ? g.playing() || (g.done() && g.start >= dayStart) : "pre".equals(g.state) && g.start > now;
            if (fits && (best == null || (today ? g.start > best.start : g.start < best.start))) best = g;
        }
        return best;
    }

    /** Today's game of one team as last read by itself: kept a minute while on, for good once it is over. */
    private static final Map<String, Game> todayOf = new ConcurrentHashMap<>();
    private static final Map<String, Long> todayAt = new ConcurrentHashMap<>();

    /** The team's game that began today (on now or over), with its score; null if it has none. */
    private static Game teamToday(SharedPreferences p, String[] team) {
        String key = team[0] + "/" + team[1];
        String[] b = memo(p, BEGAN, key);
        if (b == null) return null;
        long now = System.currentTimeMillis(), start = 0;
        try {
            start = Long.parseLong(b[1]);
        } catch (NumberFormatException ignored) {
        }
        String id = team[0] + ":" + b[0];
        Game have = todayOf.get(key);
        if (have != null && !have.id.equals(id)) have = null;
        // Over for a day: let go, so a game from days ago is not read again.
        if (start < startOfToday() - 12 * 3600_000L && (have == null || !have.playing())) {
            memo(p, BEGAN, key, null);
            todayOf.remove(key);
            return null;
        }
        Long at = todayAt.get(key);
        if (have != null && (have.done() || "off".equals(have.state))) return have;
        if (have != null && at != null && now - at < 60_000L) return have;
        try {
            // The event by itself, in the scoreboard's form (about 2 KB): its state, score and broadcasters.
            Game g = game(p, team[0], team[3], new JSONObject(Weather.get(BASE + team[0] + "/scoreboard/" + b[0])));
            todayOf.put(key, g);
            todayAt.put(key, now);
            return g;
        } catch (java.io.FileNotFoundException e) {
            // ESPN no longer knows the game (taken off the calendar): nothing to show or to ask again.
            memo(p, BEGAN, key, null);
            todayOf.remove(key);
            return null;
        } catch (Exception e) {
            Log.w(TAG, "today's game failed: " + key + " " + e.getClass().getSimpleName());
            if (have != null && at != null) markStale(have, at, now);
            return have;
        }
    }

    /** The team's game to show: today's while it is on and, once over, for the rest of its day; else its next one. */
    private static Game teamGame(SharedPreferences p, String[] team) {
        Game next = teamNext(p, team);            // first: it notes a game that has just begun
        Game today = teamToday(p, team);
        return today != null && showsToday(today.state, today.start, startOfToday()) ? today : next;
    }

    /** Whether the game that began today still has the card: on (or a late start), or finished today. */
    static boolean showsToday(String state, long start, long dayStart) {
        return "in".equals(state) || "pre".equals(state) || ("post".equals(state) && start >= dayStart);
    }

    /** Each followed team's game on now or next (within a week; a finished one stays for its day), soonest first. */
    static List<Game> load(Context c) {
        final SharedPreferences p = Profiles.prefs(c);
        List<java.util.concurrent.Future<Game>> jobs = new ArrayList<>();
        List<String> keys = new ArrayList<>();
        java.util.Set<String> clubs = new java.util.HashSet<>();
        for (final String[] t : teams(p)) {
            if (t[0].startsWith("soccer/") && !clubs.add(t[1])) continue;     // a club's page lists every competition
            jobs.add(NET.submit(() -> teamGame(p, t)));
            keys.add(t[0] + "/" + t[1]);
        }
        long now = System.currentTimeMillis();
        LinkedHashMap<String, Game> mine = new LinkedHashMap<>();
        // Whether every team asked has been read at least once (and answered in time this load): until then a
        // missing game may only be a failed fetch.
        boolean allKnown = true;
        for (java.util.concurrent.Future<Game> j : jobs) {
            try {
                Game g = j.get(25, java.util.concurrent.TimeUnit.SECONDS);
                if (g == null || "off".equals(g.state) || mine.containsKey(g.id)) continue;
                if (g.playing() || (g.done() && g.start >= startOfToday()) || ("pre".equals(g.state) && g.start > now - 3600_000L && g.start < now + 7 * 86_400_000L))
                    mine.put(g.id, g);
            } catch (Exception e) {
                Log.w(TAG, "team: " + e.getClass().getSimpleName());
                allKnown = false;
            }
        }
        for (String k : keys) allKnown &= nextAt.containsKey(k);
        List<Game> a = new ArrayList<>(mine.values());
        Collections.sort(a, (x, y) -> x.live() != y.live() ? (x.live() ? -1 : 1) : x.done() != y.done() ? (x.done() ? 1 : -1) : Long.compare(sortTime(x), sortTime(y)));
        IptvDb db = IptvDb.get(c);
        for (Game g : a) where(c, db, g);
        // A tracked game that has finished and whose day is over is let go; not while a team's page has never come
        // (a cold start without the network), as its game would only be missing.
        String t = tracked(p);
        if (!t.isEmpty() && allKnown) {
            boolean still = false;
            for (Game g : a) still |= g.id.equals(t);
            if (!still) track(p, null);
        }
        return a;
    }

    // ---- every game of the big leagues, and Formula 1 -----------------------------------------------

    /** The leagues whose every game is on Home's last row: {ESPN path, name}. */
    static final String[][] BIG = {{"soccer/eng.1", "Premier League"}, {"soccer/esp.1", "La Liga"}, {"soccer/ita.1", "Serie A"},
            {"soccer/ger.1", "Bundesliga"}, {"soccer/fra.1", "Ligue 1"}, {"soccer/uefa.champions", "Champions League"},
            {"soccer/uefa.europa", "Europa League"}, {"soccer/usa.1", "MLS"}};
    private static final String F1 = "racing/f1";

    /** One scoreboard as last read: {when read (Long), its games (List<Game>)}. */
    private static final Map<String, Object[]> boards = new ConcurrentHashMap<>();
    /** Where each game is on, found once and kept about half an hour: {kept until, channel, app name, app package}. */
    private static final Map<String, Object[]> placeOf = new ConcurrentHashMap<>();

    /**
     * The games on now, still to come today and tomorrow, or finished today in the big leagues, and the current
     * Formula 1 weekend's sessions (see sessionOnRow), each with where to watch it, in the row's order (see order).
     * Network: off the main thread.
     */
    static List<Game> loadBig(Context c) {
        final SharedPreferences p = Profiles.prefs(c);
        // ESPN's days are US Eastern days; the window itself is the stick's today and tomorrow.
        SimpleDateFormat day = new SimpleDateFormat("yyyyMMdd", Locale.US);
        day.setTimeZone(TimeZone.getTimeZone("America/New_York"));
        long now = System.currentTimeMillis(), today = startOfToday(), endTomorrow = daysLater(today, 2);
        List<String[]> asks = new ArrayList<>();
        for (String[] l : BIG)
            // Yesterday's board too: a late kick-off (10:30 PM Eastern) is filed under the day it began, and is
            // still being played, or just over, after midnight Eastern.
            for (int d = -1; d < 2; d++) {
                Calendar et = Calendar.getInstance(TimeZone.getTimeZone("America/New_York"));
                et.setTimeInMillis(now);
                et.add(Calendar.DAY_OF_MONTH, d);          // a calendar day, also on a 23- or 25-hour day
                asks.add(new String[]{l[0], l[1], BASE + l[0] + "/scoreboard?dates=" + day.format(et.getTime())});
            }
        asks.add(new String[]{F1, "Formula 1", BASE + F1 + "/scoreboard"});
        List<java.util.concurrent.Future<List<Game>>> jobs = new ArrayList<>();
        for (final String[] a : asks) jobs.add(NET.submit(() -> board(p, a[0], a[1], a[2])));
        LinkedHashMap<String, Game> all = new LinkedHashMap<>();
        for (java.util.concurrent.Future<List<Game>> j : jobs) {
            try {
                List<Game> got = j.get(25, java.util.concurrent.TimeUnit.SECONDS);
                java.util.Set<String> over = racesOver(got);
                for (Game g : got) {
                    boolean recent = g.done() && g.start >= today - 6 * 3600_000L;
                    if (g.race()) {
                        g.onRow = sessionOnRow(practice(g), g.state, g.start, now, over.contains(g.away.name));
                        // One just finished stays loaded off the row, so its card (if there) gets its Final.
                        if (g.onRow || recent) all.put(g.id, g);
                    } else if (g.playing() || recent || ("pre".equals(g.state) && g.start > now - 3 * 3600_000L && g.start < endTomorrow)) {
                        // On now, still to come (a kick-off up to three hours late still waits), or finished today.
                        all.put(g.id, g);
                    }
                }
            } catch (Exception e) {
                Log.w(TAG, "board: " + e.getClass().getSimpleName());
            }
        }
        List<Game> a = new ArrayList<>(all.values());
        order(a);
        // Old days' boards and places past their time are let go, so neither grows over weeks.
        for (java.util.Iterator<Object[]> it = boards.values().iterator(); it.hasNext(); ) if (now - (Long) it.next()[0] > 86_400_000L) it.remove();
        for (java.util.Iterator<Object[]> it = placeOf.values().iterator(); it.hasNext(); ) if (now >= (Long) it.next()[0]) it.remove();
        IptvDb db = IptvDb.get(c);
        for (Game g : a) {
            if (g.done()) continue;                         // nothing to watch: no channel looked for
            String key = g.id + "|" + g.on;
            Object[] was = placeOf.get(key);
            if (was != null && now < (Long) was[0]) {
                g.channel = (Xtream.Item) was[1];
                g.app = (String) was[2];
                g.appPkg = (String) was[3];
                continue;
            }
            if (g.race()) whereRace(c, db, g);
            else where(c, db, g);
            // Kept 30 to 40 minutes (spread, so the lookups do not all come again in the same minute); a game with
            // nowhere found is looked at again in three, as the channel list may only have been refreshing.
            boolean found = g.channel != null || !g.app.isEmpty();
            long keep = found ? 30 * 60_000L + (Math.abs(g.id.hashCode()) % 10) * 60_000L : 3 * 60_000L;
            placeOf.put(key, new Object[]{now + keep, g.channel, g.app, g.appPkg});
        }
        return a;
    }

    /** Each league's own logo as its scoreboard last gave it (ESPN path to address): the badge on a channel's tile. */
    private static final Map<String, String> leagueLogos = new ConcurrentHashMap<>();

    /** The league's logo address ("" until its scoreboard has been read). */
    static String leagueLogo(String path) {
        String l = path == null ? null : leagueLogos.get(path);
        return l == null ? "" : l;
    }

    /** One league's scoreboard (one day) or Formula 1's; read again after a minute while a game in it is near or on, else 15. */
    private static List<Game> board(SharedPreferences p, String path, String leagueName, String address) {
        Object[] have = boards.get(address);
        long now = System.currentTimeMillis();
        if (have != null) {
            @SuppressWarnings("unchecked") List<Game> was = (List<Game>) have[1];
            boolean busy = false;
            for (Game g : was) busy |= g.playing() || aboutToStart(g, now);
            if (now - (Long) have[0] < (busy ? 60_000L : 15 * 60_000L)) return was;
        }
        try {
            JSONObject root = new JSONObject(Weather.get(address));
            JSONArray ev = root.optJSONArray("events");
            List<Game> out = new ArrayList<>();
            String logo = "";
            JSONArray leagues = root.optJSONArray("leagues");
            JSONArray logos = leagues == null || leagues.length() == 0 ? null : leagues.getJSONObject(0).optJSONArray("logos");
            if (logos != null && logos.length() > 0) logo = logos.getJSONObject(0).optString("href");
            if (!logo.isEmpty()) leagueLogos.put(path, logo);
            for (int i = 0; ev != null && i < ev.length(); i++) {
                try {
                    if (path.equals(F1)) out.addAll(sessions(path, leagueName, logo, ev.getJSONObject(i)));
                    else out.add(game(p, path, leagueName, ev.getJSONObject(i)));
                } catch (Exception e) {
                    Log.w(TAG, "event: " + e.getClass().getSimpleName());
                }
            }
            boards.put(address, new Object[]{now, out});
            return out;
        } catch (Exception e) {
            Log.w(TAG, "board failed: " + path + " " + e.getClass().getSimpleName());
            if (have != null) {
                @SuppressWarnings("unchecked") List<Game> was = (List<Game>) have[1];
                for (Game g : was) markStale(g, (Long) have[0], now);
                return was;
            }
            return new ArrayList<>();
        }
    }

    /** A race weekend's sessions, practice too (which ones reach the row is sessionOnRow's call), each a Game. */
    private static List<Game> sessions(String path, String leagueName, String logo, JSONObject e) throws Exception {
        List<Game> out = new ArrayList<>();
        JSONObject circuit = e.optJSONObject("circuit");
        JSONObject address = circuit == null ? null : circuit.optJSONObject("address");
        String country = address == null ? "" : address.optString("country", ""), city = address == null ? "" : address.optString("city", "");
        String gp = raceName(e.optString("name", ""), country);
        JSONArray cs = e.optJSONArray("competitions");
        for (int i = 0; cs != null && i < cs.length(); i++) {
            JSONObject c = cs.getJSONObject(i);
            JSONObject type = c.optJSONObject("type");
            String abbr = type == null ? "" : type.optString("abbreviation", "");
            String what = sessionName(abbr);
            if (what.isEmpty()) what = practiceName(abbr);
            if (what.isEmpty()) continue;
            Game g = new Game();
            g.id = path + ":" + c.optString("id");
            g.path = path;
            g.leagueName = leagueName;
            g.start = parseTime(c.optString("date", c.optString("startDate")));
            JSONObject st = c.optJSONObject("status");
            JSONObject t = st == null ? null : st.optJSONObject("type");
            if (t != null) {
                g.state = t.optString("state", "pre");
                g.detail = t.optString("shortDetail", "");
                if (t.optBoolean("completed") && "pre".equals(g.state)) g.state = "post";
                markOff(g, t.optString("name"));
            }
            g.away.name = gp;
            g.away.nick = country;
            g.away.abbr = "F1";
            g.away.logo = logo;
            g.home.name = what;
            g.home.nick = city;
            // While it runs, the leader: "Race · Leader K. Antonelli".
            JSONArray drivers = c.optJSONArray("competitors");
            for (int j = 0; g.live() && drivers != null && j < drivers.length(); j++) {
                JSONObject d = drivers.getJSONObject(j);
                JSONObject who = d.optJSONObject("athlete");
                if (d.optInt("order") == 1 && who != null) g.home.name = what + "   ·   Leader " + who.optString("shortName", who.optString("displayName"));
            }
            JSONArray bc = c.optJSONArray("broadcasts");
            for (int j = 0; bc != null && j < bc.length(); j++) {
                JSONArray names = bc.getJSONObject(j).optJSONArray("names");
                for (int k = 0; names != null && k < names.length(); k++) {
                    String n = names.optString(k).trim();
                    if (!n.isEmpty() && !g.on.contains(n)) g.on.add(n);
                }
            }
            out.add(g);
        }
        return out;
    }

    /** ESPN's session codes as words; "" for practice and anything not worth a card. */
    static String sessionName(String abbr) {
        String a = abbr.toLowerCase(Locale.US).trim();
        if (a.isEmpty() || a.startsWith("fp") || a.contains("prac")) return "";
        if (a.equals("race")) return "Race";
        if (a.startsWith("qual")) return "Qualifying";
        if (a.equals("ss") || a.equals("sq") || a.contains("shootout") || (a.contains("sprint") && a.contains("q"))) return "Sprint Qualifying";
        if (a.startsWith("sprint") || a.equals("sr")) return "Sprint";
        return "";
    }

    /** ESPN's practice codes as words: "FP2" is "Practice 2"; "" for anything else. */
    static String practiceName(String abbr) {
        String a = abbr.toLowerCase(Locale.US).trim();
        if (a.matches("fp\\d")) return "Practice " + a.substring(2);
        return a.contains("prac") ? "Practice" : "";
    }

    static boolean practice(Game g) {
        return g.race() && g.home.name.startsWith("Practice");
    }

    /** The Grand Prix (by name) whose race is over: their weekends leave the row. */
    static java.util.Set<String> racesOver(List<Game> sessions) {
        java.util.Set<String> out = new java.util.HashSet<>();
        for (Game g : sessions) if (g.race() && g.done() && g.home.name.startsWith("Race")) out.add(g.away.name);
        return out;
    }

    /**
     * Whether an F1 session goes on the last row. None once its weekend's race is over. Practice only while on or
     * starting within 24 hours, so a Friday does not flood the row, and gone once over. Qualifying, sprint and race
     * from the week before until the race, a finished one keeping its Final. One past its start but not begun waits
     * three hours, as a late kick-off does.
     */
    static boolean sessionOnRow(boolean practice, String state, long start, long now, boolean raceOver) {
        if (raceOver || "off".equals(state)) return false;
        if ("in".equals(state)) return true;
        if ("post".equals(state)) return !practice;
        return start > now - 3 * 3600_000L && start - now <= (practice ? 24 * 3600_000L : 7 * 86_400_000L);
    }

    /**
     * The last row's order: on now first, then still to come by start, then today's finished games. A Formula 1
     * weekend stays together in session order, placed by its best session (the live one, else the next to start).
     */
    static void order(List<Game> games) {
        final Map<String, long[]> weekend = new java.util.HashMap<>();      // Grand Prix -> {rank, time}
        for (Game g : games) {
            if (!g.race() || !g.onRow) continue;
            long[] was = weekend.get(g.away.name), mine = {rank(g), sortTime(g)};
            if (was == null || mine[0] < was[0] || (mine[0] == was[0] && mine[1] < was[1])) weekend.put(g.away.name, mine);
        }
        Collections.sort(games, (x, y) -> {
            long[] a = key(x, weekend), b = key(y, weekend);
            if (a[0] != b[0]) return Long.compare(a[0], b[0]);
            if (a[1] != b[1]) return Long.compare(a[1], b[1]);
            int group = group(x).compareTo(group(y));
            return group != 0 ? group : Long.compare(sortTime(x), sortTime(y));
        });
    }

    private static long rank(Game g) {
        return g.playing() ? 0 : g.done() ? 2 : 1;
    }

    private static long[] key(Game g, Map<String, long[]> weekend) {
        long[] w = g.race() ? weekend.get(g.away.name) : null;
        return w != null ? w : new long[]{rank(g), sortTime(g)};
    }

    /** When a game sorts: its start; one whose time is not set yet after that day's other games. */
    static long sortTime(Game g) {
        return g.timeTbd ? g.start + 86_400_000L - 1 : g.start;
    }

    private static String group(Game g) {
        return g.race() ? "F1|" + g.away.name : g.id;
    }

    private static final String[] SPONSORS = {"formula 1", "qatar airways", "etihad airways", "gulf air", "aramco", "heineken silver", "heineken",
            "crypto.com", "lenovo", "msc cruises", "pirelli", "aws", "stc", "louis vuitton", "rolex", "singapore airlines", "moët & chandon",
            "moet & chandon", "tag heuer"};

    /**
     * A Grand Prix without its sponsors: "Qatar Airways Qatar Grand Prix" is "Qatar Grand Prix", "Formula 1 Grand Prix
     * de Monaco" is "Monaco Grand Prix".
     */
    static String raceName(String name, String country) {
        String n = name.trim();
        if (!country.isEmpty()) {
            int at = n.toLowerCase(Locale.US).lastIndexOf(country.toLowerCase(Locale.US));
            if (at >= 0) {
                String from = n.substring(at).trim();
                if (from.toLowerCase(Locale.US).contains("grand prix")) return from;
                if (n.toLowerCase(Locale.US).contains("grand prix")) return from + " Grand Prix";
            }
        }
        boolean cut = true;
        while (cut) {
            cut = false;
            for (String s : SPONSORS) {
                if (n.toLowerCase(Locale.US).startsWith(s + " ") && !n.toLowerCase(Locale.US).startsWith(s + " grand prix")) {
                    n = n.substring(s.length()).trim();
                    cut = true;
                }
            }
        }
        return n.isEmpty() ? name : n;
    }

    /** The IPTV channels that carry Formula 1, best first, as their plain names start. */
    private static final String[] F1_CHANNELS = {"sky sports f1", "sky f1", "f1 tv", "dazn f1", "f1"};

    /** A Formula 1 session: a channel made for it, else an F1 channel, else the streaming app (Apple TV in the US). */
    private static void whereRace(Context c, IptvDb db, Game g) {
        for (String on : g.on) {
            String low = on.toLowerCase(Locale.US);
            for (String[] a : APPS)
                if (low.startsWith(a[0]) && g.app.isEmpty()) {
                    g.app = a[1];
                    g.appPkg = a[2];
                }
        }
        Xtream.Item ev = raceEventChannel(c, db, g);
        if (ev != null) {
            g.channel = ev;
            Log.i(TAG, g.away.name + " " + g.home.name + " -> " + ev.name);
            return;
        }
        int best = -1;
        for (int i = 0; i < F1_CHANNELS.length && best < 0; i++) {
            List<Xtream.Item> found;
            try {
                found = db.search(F1_CHANNELS[i], Xtream.LIVE, 60);
            } catch (Exception e) {
                continue;
            }
            for (Xtream.Item x : found) {
                int s = raceScore(x, F1_CHANNELS[i]);
                if (s > best && !IptvStore.dead(c, x.id)) {
                    best = s;
                    g.channel = x;
                }
            }
        }
        Log.i(TAG, g.away.name + " " + g.home.name + " " + g.on + " -> " + (g.channel != null ? g.channel.name : !g.app.isEmpty() ? "app " + g.app : "nothing"));
    }

    /** How well a channel's name fits an F1 channel's: the name itself best; "Sky Sports F1 UK" next; -1 if not it. */
    static int raceScore(Xtream.Item x, String alias) {
        if (WHEN.matcher(x.name).find()) return -1;            // a channel for one session ("F1 | Qatar FP1 (2026-11-27 08:30)")
        String b = bare(x.name);
        int s;
        if (b.equals(alias)) s = 100;
        else if (b.startsWith(alias + " ") && !b.substring(alias.length()).matches(".*\\b(replay|highlights|onboard|kids|vod)\\b.*")) s = 70;
        else return -1;
        if (x.q == 2 || x.q == 1) s += 2;
        if (x.q == 3) s -= 3;
        return s;
    }

    /**
     * A channel made for this session ("F1 | Qatar Grand Prix - Race (2026-11-29 11:00)"): naming the Grand Prix's
     * country or city and dated within a day and a half; one naming the session before one that does not.
     */
    private static Xtream.Item raceEventChannel(Context c, IptvDb db, Game g) {
        List<String> place = new ArrayList<>();
        for (String s : new String[]{g.away.nick, g.home.nick, g.away.name.replaceAll("(?i)\\s*grand prix\\s*", " ")}) {
            String w = s.toLowerCase(Locale.US).replaceAll("[^a-z0-9 ]+", " ").replaceAll("\\s+", " ").trim();
            if (w.length() >= 3 && !place.contains(w)) place.add(w);
        }
        if (place.isEmpty()) return null;
        String session = g.home.name.toLowerCase(Locale.US);
        session = session.startsWith("practice") ? "practice" : session.contains("sprint") ? (session.contains("qualifying") ? "sprint q" : "sprint")
                : session.startsWith("qual") ? "qualifying" : "race";
        SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US);
        f.setTimeZone(TimeZone.getTimeZone("America/New_York"));
        Xtream.Item best = null;
        int bestScore = -1;
        for (String word : new String[]{"grand prix", "formula 1", "f1"}) {
            List<Xtream.Item> found;
            try {
                found = db.search(word, Xtream.LIVE, 120);
            } catch (Exception e) {
                continue;
            }
            for (Xtream.Item x : found) {
                String n = " " + x.name.toLowerCase(Locale.US).replaceAll("[^a-z0-9]+", " ") + " ";
                if (!hasAny(n, place) || namesOtherSession(n, session)) continue;
                java.util.regex.Matcher m = WHEN.matcher(x.name);
                if (!m.find()) continue;
                try {
                    long t = f.parse(m.group(1) + " " + m.group(2)).getTime();
                    if (Math.abs(t - g.start) >= 36 * 3600_000L || IptvStore.dead(c, x.id)) continue;
                    int s = (n.contains(" " + session) ? 10 : 0) - (int) (Math.abs(t - g.start) / 3600_000L);
                    if (s > bestScore) {
                        bestScore = s;
                        best = x;
                    }
                } catch (Exception ignored) {
                }
            }
            if (best != null) break;
        }
        return best;
    }

    /**
     * Whether a channel's name (padded, plain words) is for another session of the weekend: the Race card never takes
     * the qualifying channel, and a practice card takes only a practice channel. `session` is "race", "qualifying",
     * "sprint", "sprint q" or "practice".
     */
    static boolean namesOtherSession(String padded, String session) {
        boolean practice = padded.matches(".* (fp1|fp2|fp3|practice|p1|p2|p3) .*");
        boolean sprint = padded.contains(" sprint ");
        boolean qual = padded.contains(" qualifying ") || padded.contains(" quali ") || padded.contains(" shootout ");
        if (session.equals("practice")) return !practice;
        if (practice) return true;
        switch (session) {
            case "race": return sprint || qual;
            case "qualifying": return sprint || !qual;
            case "sprint": return !sprint || qual;
            default: return !sprint || !qual;     // sprint qualifying
        }
    }

    /** Midnight `days` days after the midnight `dayStart`, on the stick's calendar: a clock-change day is 23 or 25 hours. */
    static long daysLater(long dayStart, int days) {
        Calendar k = Calendar.getInstance();
        k.setTimeInMillis(dayStart);
        k.add(Calendar.DAY_OF_MONTH, days);
        return k.getTimeInMillis();
    }

    private static long startOfToday() {
        Calendar k = Calendar.getInstance();
        k.set(Calendar.HOUR_OF_DAY, 0);
        k.set(Calendar.MINUTE, 0);
        k.set(Calendar.SECOND, 0);
        k.set(Calendar.MILLISECOND, 0);
        return k.getTimeInMillis();
    }

    // ---- where to watch -----------------------------------------------------------------------------

    /** Streaming services: {what ESPN calls it (lower case, start of the name), the name to show, the Fire TV app}. */
    private static final String[][] APPS = {
            {"prime video", "Prime Video", "com.amazon.avod"},
            {"amazon prime", "Prime Video", "com.amazon.avod"},
            {"netflix", "Netflix", "com.netflix.ninja"},
            {"peacock", "Peacock", "com.peacocktv.peacockandroid"},
            {"paramount+", "Paramount+", "com.cbs.ott"},
            {"espn+", "ESPN", "com.espn.gtv"},
            {"secn+", "ESPN", "com.espn.gtv"},
            {"accnx", "ESPN", "com.espn.gtv"},
            {"espn unlimited", "ESPN", "com.espn.gtv"},
            {"espn app", "ESPN", "com.espn.gtv"},
            {"apple tv", "Apple TV", "com.apple.atve.amazon.appletv"},
            {"mls season pass", "Apple TV", "com.apple.atve.amazon.appletv"},
            {"disney+", "Disney+", "com.disney.disneyplus"},
            {"hulu", "Hulu", "com.hulu.plus"},
            {"youtube tv", "YouTube TV", "com.google.android.youtube.tvunplugged"},
            {"youtube", "YouTube", "com.amazon.firetv.youtube"},
            {"dazn", "DAZN", "com.dazn"},
            {"hbo max", "HBO Max", "com.wbd.stream"},
            {"max", "HBO Max", "com.wbd.stream"},
            {"fox one", "Fox One", "com.foxone.android"},
            {"fubo", "Fubo", "com.fubo.firetv.screen"},
            {"nba league pass", "NBA", "com.nba.game"},
            {"nfl+", "NFL", "com.gotv.nflgamecenter.us.lite"},
            {"victory+", "Victory+", ""},
    };

    /** The names a broadcaster goes by in IPTV lists, for the ones ESPN writes differently. */
    private static String[] aliases(String on) {
        String n = on.toLowerCase(Locale.US).trim();
        switch (n) {
            case "usa net": case "usa network": return new String[]{"usa network", "usa"};
            case "fox": return new String[]{"fox"};
            case "fs1": return new String[]{"fs1", "fox sports 1"};
            case "fs2": return new String[]{"fs2", "fox sports 2"};
            case "cbssn": return new String[]{"cbs sports network", "cbssn", "cbs sports"};
            case "secn": case "sec network": return new String[]{"sec network", "secn"};
            case "accn": case "acc network": return new String[]{"acc network", "accn"};
            case "btn": case "big ten network": return new String[]{"big ten network", "btn"};
            case "nfl net": case "nfl network": return new String[]{"nfl network"};
            case "nba tv": return new String[]{"nba tv"};
            case "espn2": return new String[]{"espn 2", "espn2"};
            case "espnu": return new String[]{"espnu", "espn u"};
            case "espnews": return new String[]{"espnews", "espn news"};
            case "trutv": return new String[]{"trutv", "tru tv"};
            case "universo": return new String[]{"universo"};
            case "telemundo": case "tele": return new String[]{"telemundo"};
            case "bein sports": case "bein sports usa": return new String[]{"bein sports", "bein sports usa"};
            case "tudn": return new String[]{"tudn"};
            case "unimas": case "unimás": return new String[]{"unimas"};
            case "tnt": return new String[]{"tnt", "tnt usa"};
            default: return new String[]{n};
        }
    }

    /** A channel's name without country tags and quality marks: "US: ESPN HD" is "espn". */
    static String bare(String name) {
        String s = name.toLowerCase(Locale.US);
        s = s.replaceAll("[\\[(|]?\\s*\\b(us|usa|en|eng)\\b\\s*[\\])|:]+", " ");      // "US:", "(US)", "USA |"
        s = s.replaceAll("^\\s*(us|usa)\\s*[-:|]\\s*", " ");
        s = s.replaceAll("[- ]e$", "");                                              // "ABC-E": the east coast feed
        s = s.replaceAll("\\b(fhd|uhd|hd|sd|4k|hevc|h265|raw|east|eastern|feed|backup|vip|\\+?1080p?|720p?|50fps|60fps)\\b", " ");
        s = s.replaceAll("[ᴴᴰᵁᴴᴰᶠ⁶⁰ᶠᵖˢ★◉•]", " ");
        s = s.replaceAll("[^a-z0-9+& ]", " ").replaceAll("\\s+", " ").trim();
        return s;
    }

    /** Finds where to watch a game: the best matching IPTV channel, else the streaming app. */
    private static void where(Context c, IptvDb db, Game g) {
        int best = -1;
        for (String on : g.on) {
            String low = on.toLowerCase(Locale.US);
            boolean streaming = false;
            for (String[] a : APPS) {
                if (low.startsWith(a[0]) && !(a[0].equals("max") && !low.equals("max"))) {
                    if (g.app.isEmpty()) {
                        g.app = a[1];
                        g.appPkg = a[2];
                    }
                    streaming = true;
                    break;
                }
            }
            if (streaming) continue;
            for (String alias : aliases(on)) {
                List<Xtream.Item> found;
                try {
                    found = db.search(alias, Xtream.LIVE, 60);
                } catch (Exception e) {
                    continue;
                }
                for (Xtream.Item x : found) {
                    int s = score(x, alias);
                    if (s > best && !IptvStore.dead(c, x.id)) {
                        best = s;
                        g.channel = x;
                    }
                }
                if (best >= 100) break;
            }
        }
        // A channel made for this very game, naming both teams, beats the network's: a local affiliate or a national
        // feed of a network whose games are regional (NFL on FOX and CBS) often shows another game. One that names a
        // team only by its city or nickname is taken only when nothing better was found.
        Xtream.Item ev = eventChannel(c, db, g);
        if (ev != null && (g.channel == null || !g.app.isEmpty() || fits(ev.name, g.away, g.home) == 2)) g.channel = ev;
        if (g.channel != null) Log.i(TAG, g.away.abbr + "@" + g.home.abbr + " " + g.on + " -> " + g.channel.name);
        else if (!g.app.isEmpty()) Log.i(TAG, g.away.abbr + "@" + g.home.abbr + " " + g.on + " -> app " + g.app);
        else Log.i(TAG, g.away.abbr + "@" + g.home.abbr + " " + g.on + " -> nothing");
    }

    private static final java.util.regex.Pattern WHEN = java.util.regex.Pattern.compile("(20\\d\\d-\\d\\d-\\d\\d)[ T](\\d\\d:\\d\\d)");

    /**
     * Many IPTV lists carry a channel for each game ("NBA 02 | Nuggets vs Jazz (2026-10-04 19:00)"): one naming both
     * teams, dated within a day and a half of the game, if there is one.
     */
    private static Xtream.Item eventChannel(Context c, IptvDb db, Game g) {
        List<String> a = names(g.away), h = names(g.home);
        if (a.isEmpty() || h.isEmpty()) return null;
        Xtream.Item exact = null, loose = null;      // loose: one that matched a team only by its city or nickname
        long exactOff = Long.MAX_VALUE, looseOff = Long.MAX_VALUE;
        SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US);
        f.setTimeZone(TimeZone.getTimeZone("America/New_York"));
        for (String word : new String[]{h.get(0), a.get(0)}) {
            List<Xtream.Item> found;
            try {
                found = db.search(word, Xtream.LIVE, 80);
            } catch (Exception e) {
                continue;
            }
            for (Xtream.Item x : found) {
                int fit = fits(x.name, g.away, g.home);
                if (fit == 0) continue;
                java.util.regex.Matcher m = WHEN.matcher(x.name);
                if (!m.find()) continue;
                try {
                    long t = f.parse(m.group(1) + " " + m.group(2)).getTime();
                    if (!eventNear(fit, t - g.start) || IptvStore.dead(c, x.id)) continue;
                    // The one dated nearest the start: in a series against the same team (NHL, MLB) a provider
                    // can still list yesterday's game.
                    long off = Math.abs(t - g.start);
                    if (fit == 2 && off < exactOff) {
                        exact = x;
                        exactOff = off;
                    } else if (fit == 1 && off < looseOff) {
                        loose = x;
                        looseOff = off;
                    }
                } catch (Exception ignored) {
                }
            }
        }
        return exact != null ? exact : loose;
    }

    /**
     * Whether a game channel dated `fromStartMs` off the game's start can be this game's: within a day and a half
     * when it names both teams, within three hours when one only by city or nickname, since New York or Los Angeles
     * often has another team playing that week (Islanders and Rangers, Clippers and Lakers).
     */
    static boolean eventNear(int fit, long fromStartMs) {
        return Math.abs(fromStartMs) < (fit == 2 ? 36 : 3) * 3600_000L;
    }

    /**
     * How well a channel's name names both teams: 2 when each by its own name, 1 when one only by its city or
     * nickname (which another team can share: "New York", "Eagles"), 0 when not both.
     */
    static int fits(String channel, Team away, Team home) {
        String n = " " + channel.toLowerCase(Locale.US).replaceAll("[^a-z0-9&]+", " ") + " ";
        int a = hasAny(n, words(away.nick, away.name, away.full)) ? 2 : hasAny(n, names(away)) ? 1 : 0;
        int h = hasAny(n, words(home.nick, home.name, home.full)) ? 2 : hasAny(n, names(home)) ? 1 : 0;
        return Math.min(a, h);
    }

    /** The words a team goes by in a channel's name: "jazz", "utah"; "vanderbilt", "commodores"; own names first. */
    static List<String> names(Team t) {
        return words(t.nick, t.name, t.full, t.place, t.also);
    }

    private static List<String> words(String... names) {
        List<String> out = new ArrayList<>();
        for (String s : names) {
            String w = s.toLowerCase(Locale.US).replaceAll("[^a-z0-9& ]+", " ").replaceAll("\\s+", " ").trim();
            if (w.length() >= 3 && !out.contains(w)) out.add(w);
        }
        return out;
    }

    private static boolean hasAny(String padded, List<String> words) {
        for (String w : words) if (padded.contains(" " + w + " ")) return true;
        return false;
    }

    /** How well a channel's name matches a broadcaster: the name itself best, an affiliate ("ABC 7 New York") next; -1 if not it. */
    /**
     * A local station's call sign after its network's name ("FOX WNYW New York", "NBC KNBC"): four letters starting
     * with W or K. Any four letters used to pass, so "FOX News Channel" and "NBC News NOW" counted as local FOX and
     * NBC stations and a game could open the news.
     */
    static final String CALL_SIGN = "(?!kids\\b)[wk][a-z]{3}\\b.*";

    private static int score(Xtream.Item x, String alias) {
        String b = bare(x.name);
        String raw = x.name.toLowerCase(Locale.US);
        boolean us = raw.matches("(?s).*\\b(us|usa)\\b.*");
        boolean elsewhere = raw.matches("(?s).*\\b(uk|ca|mx|au|nz|ar|br|es|latino|latam|deportes|español|espanol|africa|india|in|caribbean|asia)\\b.*");
        int s;
        if (b.equals(alias)) s = 100;
        else if (b.startsWith(alias + " ") && b.substring(alias.length() + 1).matches("\\d+.*|\\(.*|" + CALL_SIGN + "|(new york|los angeles|chicago|nashville|boston|philadelphia|washington|atlanta|dallas|miami).*"))
            s = 70;                                            // a network's local station
        else return -1;
        if (us) s += 10;
        if (elsewhere) s -= 40;
        if (x.q == 2 || x.q == 1) s += 2;
        if (x.q == 3) s -= 3;                                  // an HD channel before its 4K copy, which is often a part-time feed
        return s;
    }

    /** Opens the streaming app that shows a game, or its Appstore page when the app is not on the stick. */
    static boolean openApp(android.app.Activity a, Game g) {
        if (g.app.isEmpty()) return false;
        android.content.pm.PackageManager pm = a.getPackageManager();
        Intent go = g.appPkg.isEmpty() ? null : pm.getLeanbackLaunchIntentForPackage(g.appPkg);
        if (go == null && !g.appPkg.isEmpty()) go = pm.getLaunchIntentForPackage(g.appPkg);
        if (go == null && "com.amazon.avod".equals(g.appPkg))
            go = new Intent(Intent.ACTION_VIEW, Uri.parse("https://app.primevideo.com/"));
        if (go == null) go = new Intent(Intent.ACTION_VIEW, Uri.parse("amzn://apps/android?s=" + Uri.encode(g.app)));
        try {
            a.startActivity(go.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            return true;
        } catch (Exception e) {
            Log.w(TAG, "could not open " + g.app + ": " + e.getClass().getSimpleName());
            return false;
        }
    }

    // ---- words --------------------------------------------------------------------------------------

    /** A finished game's words from ESPN's: "Final", "Full time"; a soccer game after extra time or on penalties
     *  ("AET", "FT-Pens") in words too. */
    static String finalWords(String detail) {
        if (detail.isEmpty()) return "Final";
        return detail.replaceAll("\\bFT\\b", "Full time").replaceAll("\\bAET\\b", "After extra time").replace("-Pens", ", on penalties");
    }

    /** The small badge at the top left of a last-row card, as on the Apple TV app (see the other badge). */
    static String badge(Game g) {
        return badge(g, startOfToday());
    }

    /**
     * "LIVE 67'", "HT", "LIVE" (an F1 session: the leader is on the card), "Final", "Today 8:50 AM", "Sun 8:50 AM"
     * (any later day, as the row holds this week at most). `dayStart`: the start of today on the stick.
     */
    static String badge(Game g, long dayStart) {
        if (g.stale) return g.race() ? "Timing unavailable" : "Score unavailable";
        if (g.playing()) {
            String d = g.detail.trim();
            if (g.race() || d.isEmpty()) return "LIVE";
            if (d.equalsIgnoreCase("HT") || d.toLowerCase(Locale.US).startsWith("half")) return "HT";
            return "LIVE " + d;
        }
        if (g.done()) return g.abandoned ? "Abandoned" : "Final";
        if ("off".equals(g.state)) return g.offWords;
        if (g.timeTbd) return tbdWords(g.start, dayStart);
        String time = new SimpleDateFormat("h:mm a", Locale.US).format(new Date(g.start));
        if (g.start >= dayStart && g.start < daysLater(dayStart, 1)) return "Today " + time;
        return new SimpleDateFormat("EEE", Locale.US).format(new Date(g.start)) + " " + time;
    }

    /**
     * A game whose kick-off time is not set: "Sun · time TBD", "Today · time TBD". ESPN dates it 05:00Z, the start of
     * its day in New York, so the day is read there (on the stick's own clock it may be the evening before).
     */
    static String tbdWords(long start, long dayStart) {
        SimpleDateFormat et = new SimpleDateFormat("yyyyMMdd", Locale.US), here = new SimpleDateFormat("yyyyMMdd", Locale.US);
        et.setTimeZone(TimeZone.getTimeZone("America/New_York"));
        if (et.format(new Date(start)).equals(here.format(new Date(dayStart)))) return "Today \u00B7 time TBD";
        SimpleDateFormat day = new SimpleDateFormat("EEE", Locale.US);
        day.setTimeZone(TimeZone.getTimeZone("America/New_York"));
        return day.format(new Date(start)) + " \u00B7 time TBD";
    }

    /** "LIVE · Q3 4:12", "Final", "7:00 PM", "Tomorrow 7:00 PM", "Sat 3:30 PM". */
    static String when(Game g) {
        if (g.stale) return g.race() ? "Timing unavailable" : "Score unavailable";
        if (g.live()) return g.detail.isEmpty() ? "Live" : g.detail;
        if (g.done()) return g.abandoned ? "Abandoned" : finalWords(g.detail);
        if ("off".equals(g.state)) return g.offWords;
        if (g.timeTbd) return tbdWords(g.start, startOfToday());
        SimpleDateFormat t = new SimpleDateFormat("h:mm a", Locale.US);
        String time = t.format(new Date(g.start));
        long today = startOfToday();
        if (g.start < daysLater(today, 1)) return "Today " + time;
        if (g.start < daysLater(today, 2)) return "Tomorrow " + time;
        return new SimpleDateFormat("EEE", Locale.US).format(new Date(g.start)) + " " + time;
    }
}
