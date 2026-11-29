package com.gathin.tvhome;

import android.content.SharedPreferences;

/**
 * The optional extras, each with its own switch on the Control Center's "More settings" page. The bolder ones
 * start switched off.
 */
final class Extras {

    /** {setting key, name, what it does, "1" if on by default, the group it is listed under in More settings}. */
    static final String[][] ALL = {
            {"x_tonight", "Tonight button", "From 6 PM, a button on the home screen with one thing to watch", "1", "home"},
            {"x_vpn", "VPN button", "In the Control Center: whether a VPN is on, and the way to Surfshark or NordVPN", "1", "home"},
            {"x_search", "Search button", "Search films and series from the home screen; a result opens its page in Encore", "1", "home"},
            {"x_episodes", "New-episode alerts", "Tells you when a series you liked or saved has new episodes", "1", "watch"},
            {"x_moods", "Mood buttons", "Five picks for a mood, in their own section on Encore", "1", "watch"},
            {"x_family", "Family night list", "A list rated for all ages, in the genres you like", "1", "watch"},
            {"x_guest", "Guest profile", "A visitor's profile that forgets everything when the TV sleeps", "1", "profiles"},
            {"x_similar", "More like this", "A button on each title's page for titles like it", "1", "watch"},
            {"x_people", "Follow people", "Cast on the title page; follow a name to see their titles", "1", "watch"},
            {"x_match", "Two-person match", "Two viewers vote on ten titles; see what both chose", "1", "watch"},
            {"x_unfinished", "Pick-up reminders", "Reminds you once of a series you started two weeks ago", "1", "watch"},
            {"x_glance", "Glance board", "When idle: weather, a headline and tonight's pick under the clock", "1", "home"},
            {"x_menu", "Quick menu", "Hold OK on an app: open, move, stop, clear its data, uninstall", "1", "home"},
            {"x_cover", "Instant Home cover", "Shows this screen at once after Home, even after a restart", "1", "home"},
            {"x_taste", "Taste profile", "A picture of what you like, with a Surprise me button", "1", "yours"},
            {"x_year", "Year in review", "Your year in numbers: what you watched, when, and with whom", "1", "yours"},
            {"x_badges", "Badges", "Quiet rewards for what you have watched", "1", "yours"},
            {"x_share", "Share watchlist", "A code on screen that a phone reads; import a friend's list", "1", "yours"},
            {"x_holidays", "Holiday touch", "On holidays, IPTV opens with a little colour and a greeting", "1", "look"},
            {"x_living", "Living wallpaper", "The wallpaper follows the time of day and the weather", "0", "look"},
            {"x_season", "Seasonal dress", "A little snow in winter, a few leaves in autumn", "0", "look"},
            {"x_dock", "Smart dock order", "Reorders the dock by what you open at this time of day", "0", "home"},
            {"x_morning", "Morning screen", "Waking before 10 AM opens Prelude", "0", "home"},
            {"x_sounds", "Sounds", "A soft click when you move and select", "0", "look"},
    };

    static final String[] THEMES = {"Blue", "Warm", "Cool", "Mono"};
    private static final int[] THEME_COLORS = {Ui.BLUE, Ui.ORANGE, Ui.TEAL, 0xFFD5D9E0};

    private Extras() {
    }

    static boolean on(SharedPreferences p, String key) {
        for (String[] x : ALL) if (x[0].equals(key)) return p.getBoolean(key, "1".equals(x[3]));
        return false;
    }

    static int theme(SharedPreferences p) {
        return Math.max(0, Math.min(THEMES.length - 1, p.getInt("x_theme", 0)));
    }

    /** The colour of focus light everywhere, from the chosen theme. */
    static int themeColor(SharedPreferences p) {
        return THEME_COLORS[theme(p)];
    }

    /** 0 morning (5 to 11), 1 afternoon (11 to 17), 2 evening (17 to 22), 3 night. */
    static int dayPart() {
        int h = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY);
        return h >= 5 && h < 11 ? 0 : h >= 11 && h < 17 ? 1 : h >= 17 && h < 22 ? 2 : 3;
    }
}
