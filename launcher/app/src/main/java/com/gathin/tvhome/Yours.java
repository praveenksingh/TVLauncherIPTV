package com.gathin.tvhome;

import android.animation.ValueAnimator;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The viewer's own pages in Encore, drawn from YoursData: the You page (their lists, their taste in one sentence,
 * the doors to the rest, their people, threads and what's next), the year's story told card by card, the badge
 * collection, the taste profile with "Surprise me", and Share watchlist. A child's profile gets a simpler,
 * cheerful version of each.
 *
 * Today owns the page: it hands each builder its body and a Host (its own capsules, faces, heading and the pages
 * these open). The numbers are worked out off the main thread and kept until the marks change (see get). Each
 * builder returns what should be selected when its page opens (null: nothing yet), so the page starts at its top
 * rather than on the first title further down.
 */
final class Yours {

    private static final String TAG = "Yours";

    /** The page codes Today's openDetail takes ({code, part}): the codes these pages always had, kept for the hooks. */
    static final int YOU = -12, TASTE = -7, YEAR = -8, SHARE = -9;
    /** TASTE's part that opens the badges instead. */
    static final int BADGES_PART = 1;

    private Yours() {
    }

    /** What Today lends the builders: its own pieces (so they look and move like the rest of Encore) and its pages. */
    interface Host {
        MainActivity activity();

        /** Makes `v` one of the page's selectable things (Today's items). Its tag says what OK does. */
        void item(View v);

        /** The line at the top of a page: its name, a quieter note, and where Back goes. */
        void head(String kind, String note);

        /** Today's small capsule (selectable already); the tag is an int[] page code or a Runnable. */
        View pill(String label, Object tag);

        /** Today's larger tile: a name and a quiet second line (selectable already). */
        View tile(String name, String sub, Object tag);

        /** Today's larger capsule button (selectable already). */
        View button(String label, boolean on, Runnable press);

        /** Today's round face (selectable already). */
        View face(String who, String line, Runnable press);

        /** Today's grid of titles, without rank numbers. */
        void titles(List<String[]> titles, int columns);

        /** Loads a picture into a view, the way Encore's pictures load. */
        void picture(String url, ImageView into, int widthPx);

        void openPerson(String[] who);

        void openConnection(Connections.Connection c);

        /** "Surprise me": Today's five-from-outside-your-usual page. */
        void surprise();

        /** Asks for a watchlist code and adds its titles. */
        void importWatchlist();

        /** True while the page these views were built for is still the one showing (a late answer is dropped otherwise). */
        boolean still(int gen);

        /** The page's current drawing, for still(). */
        int gen();

        /** Draws the page again (the numbers changed). */
        void redraw();
    }

    // ---- the numbers, kept ------------------------------------------------------------------------------

    private static YoursData.Data data;
    private static String dataSig = "", dataWho = "";
    private static boolean working;
    /**
     * Everyone who asked while a working out was under way, told when it ends: the You page opened while the You
     * button's count was being worked out used to wait on "Adding up your marks…" until Back and You again.
     */
    private static final List<Runnable> waiting = new ArrayList<>();

    /**
     * The numbers for the active profile as last worked out (null the first time), and a fresh working out in the
     * background when anything they come from has changed since; `changed` runs on the main thread if it did
     * (also when the working out was begun by another caller).
     */
    static synchronized YoursData.Data get(final MainActivity a, final Runnable changed) {
        final String who = Profiles.current(a)[0];
        if (!who.equals(dataWho)) {
            // Another profile: nothing of the last one's is shown, even for a moment.
            data = null;
            dataSig = "";
            dataWho = who;
        }
        if (changed != null) waiting.add(changed);
        if (!working) {
            working = true;
            final SharedPreferences p = a.prefs();
            Ui.work(() -> {
                YoursData.Data got = null;
                String sig = "";
                try {
                    YoursData.Input in = read(a, p);
                    sig = signature(in);
                    if (!sig.equals(dataSig)) got = YoursData.compute(in);
                } catch (Exception e) {
                    Log.w(TAG, "working out failed: " + e.getClass().getSimpleName());
                }
                final YoursData.Data fresh = got;
                final String s = sig;
                final List<Runnable> tell;
                synchronized (Yours.class) {
                    working = false;
                    if (fresh != null && who.equals(dataWho)) {
                        data = fresh;
                        dataSig = s;
                    }
                    tell = new ArrayList<>(waiting);
                    waiting.clear();
                }
                if (fresh != null) for (Runnable r : tell) a.runOnUiThread(r);
            });
        }
        return data;
    }

    /** The numbers for the active profile as last worked out, or null; starts no working out (see get). */
    static synchronized YoursData.Data known(MainActivity a) {
        return Profiles.current(a)[0].equals(dataWho) ? data : null;
    }

    /** Forgets everything kept (lists replaced by an import or a move). */
    static synchronized void reset() {
        data = null;
        dataSig = "";
        shareText = "";
        shareQr = null;
    }

    /**
     * After a mark: works the badges out afresh in the background and, if any were earned that have not been told,
     * says so ("Badge earned · Genre Hopper"). Each badge is told once (badges_got, by its old name).
     */
    static void tellNewBadges(final MainActivity a) {
        tellNewBadges(a, a.prefs(), a::notice);
    }

    /**
     * As above, from any screen (the IPTV player's marks): `say` shows the notice on that screen, so a badge is
     * never counted as told on a screen that is hidden.
     */
    static void tellNewBadges(final android.app.Activity a, final SharedPreferences p,
                              final java.util.function.Consumer<String> say) {
        final String who = Profiles.current(a)[0];
        Ui.work(() -> {
            String words = null;
            try {
                words = newBadges(p, YoursData.compute(read(a, p)));
            } catch (Exception e) {
                Log.w(TAG, "badges failed: " + e.getClass().getSimpleName());
            }
            final String got = words;
            if (got != null) a.runOnUiThread(() -> {
                if (Profiles.still(a, who)) say.accept((Charts.kid ? "Sticker earned" : "Badge earned") + "   \u00B7   " + got);
            });
        });
    }

    /** Counts the marks made away from Encore (the IPTV player), so the You button's count is worked out again. */
    private static volatile int marksElsewhere;

    static void markedElsewhere() {
        marksElsewhere++;
        // The recommendations leave the title at once, and a fresh list follows (for IPTV's Recommended too).
        final MainActivity a = MainActivity.instance == null ? null : MainActivity.instance.get();
        if (a != null) a.runOnUiThread(() -> Charts.refreshPicks(a));
    }

    static int marksElsewhere() {
        return marksElsewhere;
    }

    /** What Back's hint calls one of these pages ({code, part}), or null for any other page. */
    static String pageName(int[] detail) {
        if (detail == null) return null;
        switch (detail[0]) {
            case YOU:
                return Charts.kid ? "My page" : "You";
            case TASTE:
                return detail[1] == BADGES_PART ? (Charts.kid ? "Stickers" : "Badges") : "Taste profile";
            case YEAR:
                return "Year in review";
            case SHARE:
                return "Share watchlist";
            default:
                return null;
        }
    }

    /** Everything the numbers depend on, in a few characters: the marks, the plays, the follows, the picks, the day. */
    static String signature(YoursData.Input in) {
        long h = 17;
        for (YoursData.Entry e : in.entries) h = h * 31 + (e.id.hashCode() * 7L + e.flags) * 13 + e.watchedAt + e.minutes;
        for (YoursData.Play p : in.plays) h = h * 31 + p.key.hashCode() + p.at + p.pos;
        for (String[] f : in.followed) h = h * 31 + f[1].hashCode();
        for (String[] t : in.picks) h = h * 31 + t[3].hashCode();
        for (Connections.Connection c : in.threads) h = h * 31 + c.key.hashCode() + (in.threadIds.containsKey(c.key) ? 1 : 0);
        return Long.toString(h, 36) + "|" + in.kid + "|" + in.now / 86_400_000L;
    }

    /** Reads the stick into YoursData's input. Off the main thread: it reads the lists and IPTV's history. */
    static YoursData.Input read(Context a, SharedPreferences p) {
        YoursData.Input in = new YoursData.Input();
        in.kid = Charts.kid;
        for (JSONArray t : Library.raw(p)) in.entries.add(entry(t));
        for (IptvStore.Seen s : IptvStore.seenAll(a).values()) {
            if (s.pos == IptvStore.UP_NEXT) continue;           // an episode waiting, not one played
            YoursData.Play x = new YoursData.Play();
            x.key = s.key;
            x.itemKey = s.itemKey;
            x.name = s.name;
            x.pos = s.pos;
            x.dur = s.dur;
            x.at = s.at;
            in.plays.add(x);
        }
        in.followed = Charts.followed(p);
        List<String[]> picks = Charts.picks();
        if (picks != null && !in.kid) in.picks = new ArrayList<>(picks);
        for (String[] t : in.picks) {
            String r = Charts.runtime(t[3]);
            if (!r.isEmpty()) in.runtimes.put(t[3], r);
        }
        List<Connections.Connection> threads = Connections.knownThreads(p);     // this profile's own, or none
        if (threads != null && !in.kid) {
            in.threads = new ArrayList<>(threads);
            for (Connections.Connection c : threads) {
                List<String[]> titles = Connections.knownTitles(c.key, false);
                if (titles == null) continue;
                Set<String> ids = new HashSet<>();
                for (String[] t : titles) if (t.length > 3) ids.add(t[3]);
                in.threadIds.put(c.key, ids);
            }
        }
        return in;
    }

    /** A Library entry (see Library.cache for its fields) as YoursData reads it. */
    private static YoursData.Entry entry(JSONArray t) {
        YoursData.Entry e = new YoursData.Entry();
        e.title = t.optString(0);
        e.year = YoursData.parse(t.optString(1));
        e.rt = YoursData.parse(t.optString(2));
        e.id = t.optString(3);
        e.country = t.optString(4);
        e.genres = t.optString(5).split(",");
        e.flags = t.optInt(6);
        e.watchedAt = t.optLong(7);
        e.addedAt = t.optLong(8);
        e.people = t.optString(9).split("\\|");
        e.minutes = t.optInt(10);
        e.imdb = YoursData.parseD(t.optString(11));
        return e;
    }

    /**
     * Held while badges_got is read and written: two marks made quickly run two background passes, and both read
     * the old list before either wrote, so the same badge was announced twice.
     */
    private static final Object BADGES_TOLD = new Object();

    /** Badges earned since last told, as words for a notice ("Genre Hopper  and 1 more"), or null. */
    static String newBadges(SharedPreferences p, YoursData.Data d) {
        if (d == null) return null;
        synchronized (BADGES_TOLD) {
            String[] got = YoursData.newBadges(d.badges, p.getString("badges_got", ""));
            if (got == null) return null;
            p.edit().putString("badges_got", got[0]).apply();      // apply() changes the in-memory copy at once
            return got[1];
        }
    }

    /** The words on Encore's one "You" button: "You", with the badge count once any are earned. */
    static String buttonWords(YoursData.Data d) {
        String you = Charts.kid ? "Me" : "You";
        return d == null || d.earned == 0 ? you + "  ›" : you + "  ·  ★ " + d.earned + "  ›";
    }

    // ---- small pieces -----------------------------------------------------------------------------------

    static int px(Context c, float dp) {
        return (int) (dp * c.getResources().getDisplayMetrics().density);
    }

    private static TextView text(Context c, String s, int sp, int color) {
        return Kit.text(c, s, sp, color);
    }

    private static TextView light(Context c, String s, int sp, int color) {
        TextView t = Kit.text(c, s, sp, color);
        t.setTypeface(Typeface.create(sp >= 40 ? "sans-serif-thin" : "sans-serif-light", Typeface.NORMAL));
        return t;
    }

    /** A small heading inside a page: quiet capitals. */
    private static TextView caption(Context c, String s) {
        TextView l = text(c, s, 11, 0xB3FFFFFF);
        l.setLetterSpacing(0.14f);
        return l;
    }

    /** A section's caption with room above it. */
    private static void section(LinearLayout body, String s) {
        TextView cap = caption(body.getContext(), s);
        cap.setPadding(px(body.getContext(), 2), px(body.getContext(), 22), 0, px(body.getContext(), 8));
        body.addView(cap);
    }

    /** A plain sheet of glass behind a group (not selectable). */
    private static GradientDrawable card(Context c) {
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(px(c, 16));
        g.setColor(0x1AFFFFFF);
        g.setStroke(px(c, 1), 0x2EFFFFFF);
        return g;
    }

    /** Quiet glass at rest, for something selectable. */
    private static GradientDrawable rest(Context c, float radiusPx) {
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{0x30FFFFFF, 0x1CFFFFFF});
        g.setCornerRadius(radiusPx);
        g.setStroke(Math.max(1, px(c, 0.75f)), 0x3DFFFFFF);
        return g;
    }

    /** Makes `v` selectable with Encore's look: lit glass (white, dark words) when selected, quiet glass at rest. */
    private static void selectable(final Host h, final View v, final float radiusPx, Object tag, final Runnable onFocus) {
        final Context c = v.getContext();
        v.setFocusable(true);
        v.setTag(tag);
        v.setBackground(rest(c, radiusPx));
        v.setOnFocusChangeListener((x, f) -> {
            v.setBackground(f ? Frost.glass(v, radiusPx, true, Ui.FOCUS) : rest(c, radiusPx));
            if (f && onFocus != null) onFocus.run();
        });
        h.item(v);
    }

    /** A sideways row that scrolls when it is wider than the page, letting selected things grow past its edges. */
    private static LinearLayout strip(LinearLayout body) {
        Context c = body.getContext();
        HorizontalScrollView hs = Kit.strip(c);
        LinearLayout row = new LinearLayout(c);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(px(c, 2), px(c, 4), px(c, 20), px(c, 6));
        row.setClipChildren(false);
        row.setClipToPadding(false);
        hs.addView(row);
        body.addView(hs);
        return row;
    }

    /**
     * The genre balance: one capsule cut into each genre's share, in its colour, with names and shares under it.
     * With `of` (a number of titles) the legend says the share of those titles each genre is in instead.
     */
    private static View balance(Context c, List<YoursData.Slice> slices, boolean animate, int of) {
        LinearLayout col = new LinearLayout(c);
        col.setOrientation(LinearLayout.VERTICAL);
        int n = slices.size();
        String[] names = new String[n];
        float[] shares = new float[n];
        int[] colors = new int[n];
        for (int i = 0; i < n; i++) {
            names[i] = slices.get(i).name;
            shares[i] = slices.get(i).share;
            colors[i] = slices.get(i).color;
        }
        col.addView(new Balance(c, shares, colors, animate), new LinearLayout.LayoutParams(-1, px(c, 14)));
        LinearLayout legend = new LinearLayout(c);
        legend.setPadding(0, px(c, 10), 0, 0);
        for (int i = 0; i < n; i++) {
            TextView dot = text(c, "● ", 12, colors[i]);
            legend.addView(dot);
            int pct = of > 0 ? YoursData.percentOf(slices.get(i).weight, of) : Math.round(shares[i] * 100);
            TextView t = text(c, names[i] + "  " + pct + "%", 12, 0xD9FFFFFF);
            t.setPadding(0, 0, px(c, 18), 0);
            t.setSingleLine(true);
            legend.addView(t);
        }
        col.addView(legend);
        return col;
    }

    // ---- the You page ------------------------------------------------------------------------------------

    /**
     * The You page, opened from Encore's one "You" button: the four lists, the taste in one sentence over the genre
     * balance, four doors (the year's story, badges, taste and Surprise me, share), the people seen most, the
     * threads, and what's next with a reason for each.
     */
    static View you(LinearLayout body, Host h, YoursData.Data d) {
        MainActivity a = h.activity();
        h.head(d != null && d.kid ? "MY PAGE" : "YOU", Profiles.current(a)[1]);
        if (d == null) return waiting(body);
        // The lists, one press each.
        LinearLayout lists = new LinearLayout(a);
        lists.setPadding(px(a, 2), px(a, 14), 0, 0);
        lists.setClipChildren(false);
        int[] flags = {Library.WATCHLIST, Library.LIKED, Library.WATCHED, Library.DISLIKED};
        int[] counts = {d.watchlist, d.liked, d.watched, d.disliked};
        String[] names = {"Watchlist", "Liked", "Watched", "Disliked"};
        View first = null;
        for (int i = 0; i < 4; i++) {
            if (d.kid && flags[i] == Library.DISLIKED) continue;
            View p = h.tile(names[i], counts[i] + (counts[i] == 1 ? " title" : " titles"), new int[]{-1, flags[i]});
            if (first == null) first = p;
            lists.addView(p);
        }
        body.addView(lists);

        // The hero: the taste in one sentence, over the balance of genres.
        LinearLayout hero = new LinearLayout(a);
        hero.setOrientation(LinearLayout.VERTICAL);
        hero.setPadding(px(a, 26), px(a, 22), px(a, 26), px(a, 20));
        hero.setBackground(card(a));
        TextView say = light(a, d.sentence, d.genres.isEmpty() ? 20 : 28, 0xFFFFFFFF);
        say.setLineSpacing(0f, 1.1f);
        hero.addView(say);
        if (!d.genres.isEmpty()) {
            View bal = balance(a, d.genres, true, 0);
            bal.setPadding(0, px(a, 18), 0, 0);
            hero.addView(bal);
        }
        if (!d.basis.isEmpty()) {
            // The bar here weighs the taste (a like counts most), not the share of titles that Year in review gives:
            // said, so the two pages' percentages do not read as contradicting each other.
            TextView basis = text(a, d.basis + (d.genres.isEmpty() ? "" : "  \u00B7  the bar is your taste: likes count most"), 11, 0x80FFFFFF);
            basis.setPadding(0, px(a, 12), 0, 0);
            hero.addView(basis);
        }
        LinearLayout.LayoutParams hl = new LinearLayout.LayoutParams(-1, -2);
        hl.topMargin = px(a, 16);
        hl.setMarginEnd(px(a, 12));
        body.addView(hero, hl);

        // The doors: each only while its extra is switched on in Customize.
        SharedPreferences sp = a.prefs();
        LinearLayout doors = new LinearLayout(a);
        doors.setPadding(0, px(a, 14), px(a, 2), 0);
        int year = java.util.Calendar.getInstance().get(java.util.Calendar.YEAR);
        if (Extras.on(sp, "x_year")) door(doors, h, d.kid ? "MY YEAR" : "YEAR IN REVIEW", year + (d.kid ? "!" : " story"),
                d.watched == 0 ? "Your year, card by card" : "Step through it with Right", new int[]{YEAR, 0});
        YoursData.Badge next = d.next;
        if (Extras.on(sp, "x_badges")) door(doors, h, d.kid ? "STICKERS" : "BADGES", d.earned + " of " + d.badges.size(),
                next == null ? "Every one earned" : "Next: " + next.name + "  " + next.have + "/" + next.need, new int[]{TASTE, BADGES_PART});
        if (!d.kid && Extras.on(sp, "x_taste")) {
            door(doors, h, "TASTE PROFILE", "Surprise me", d.blindSpots.isEmpty() ? "Your wheel, decades and hours"
                    : "Never tried: " + d.blindSpots.get(0), new int[]{TASTE, 0});
        }
        if (!d.kid && Extras.on(sp, "x_share")) {
            door(doors, h, "SHARE", "Your watchlist", d.watchlist + (d.watchlist == 1 ? " title" : " titles") + " for a phone", new int[]{SHARE, 0});
        }
        if (doors.getChildCount() > 0) body.addView(doors);

        people(body, h, d);
        if (!d.kid && !d.input.threads.isEmpty()) {
            section(body, "YOU KEEP WATCHING");
            LinearLayout row = strip(body);
            for (final Connections.Connection c : d.input.threads)
                row.addView(h.pill(YoursData.threadName(c.label) + "  ›", (Runnable) () -> h.openConnection(c)));
        }
        if (!d.picks.isEmpty()) {
            section(body, "WHAT'S NEXT FOR YOU");
            LinearLayout row = strip(body);
            for (YoursData.Pick pk : d.picks) row.addView(pickCard(h, pk));
        }
        return first;
    }

    /** Shown for the moment before the numbers are first worked out; the page is drawn again once they are. */
    private static View waiting(LinearLayout body) {
        TextView t = text(body.getContext(), "Adding up your marks…", 14, 0x99FFFFFF);
        t.setPadding(px(body.getContext(), 2), px(body.getContext(), 24), 0, 0);
        body.addView(t);
        return null;
    }

    /** A door: a selectable glass tile with a quiet kicker, a big line and a small one. OK opens its page. */
    private static void door(LinearLayout row, Host h, String kicker, String big, String small, Object tag) {
        Context c = row.getContext();
        LinearLayout t = new LinearLayout(c);
        t.setOrientation(LinearLayout.VERTICAL);
        t.setPadding(px(c, 18), px(c, 14), px(c, 18), px(c, 14));
        t.addView(caption(c, kicker));
        TextView b = light(c, big, 22, 0xFFFFFFFF);
        b.setSingleLine(true);
        b.setEllipsize(TextUtils.TruncateAt.END);
        b.setPadding(0, px(c, 6), 0, px(c, 2));
        t.addView(b);
        TextView s = text(c, small, 11, 0xA6FFFFFF);
        s.setSingleLine(true);
        s.setEllipsize(TextUtils.TruncateAt.END);
        t.addView(s);
        selectable(h, t, px(c, 16), tag, null);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, px(c, 100), 1f);
        lp.setMarginEnd(px(c, 12));
        row.addView(t, lp);
    }

    /** The people seen most, then those followed: round faces; OK on someone followed opens their page. */
    private static void people(LinearLayout body, final Host h, YoursData.Data d) {
        if (d.people.isEmpty() || d.kid && d.people.get(0).count < 2) return;
        section(body, d.kid ? "YOUR STARS" : "YOUR PEOPLE");
        final LinearLayout row = strip(body);
        final List<String> ids = new ArrayList<>();
        final MainActivity a = h.activity();
        for (final YoursData.Person p : d.people) {
            String line = p.count >= 2 ? "In " + p.count + " you watched" : p.followed ? "Following" : "In " + p.titles.get(0);
            row.addView(h.face(p.name, line, () -> {
                if (!p.id.isEmpty()) h.openPerson(new String[]{p.name, p.followed ? "Following" : "", p.id});
                else a.notice(p.name + ":  " + TextUtils.join(",  ", p.titles.subList(0, Math.min(4, p.titles.size()))));
            }));
            ids.add(p.id);
        }
        // Portraits for those with an id (the followed): one request, as on a title's page.
        boolean any = false;
        for (String id : ids) any |= !id.isEmpty();
        if (!any) return;
        final int gen = h.gen();
        Ui.work(() -> {
            final Map<String, String> got = Charts.portraits(a.prefs(), ids);
            a.runOnUiThread(() -> {
                if (!h.still(gen)) return;
                for (int k = 0; k < row.getChildCount() && k < ids.size(); k++) {
                    String u = got.get(ids.get(k));
                    Object ph = row.getChildAt(k).getTag(R.id.icon);
                    if (u != null && !u.isEmpty() && ph instanceof ImageView) h.picture(u, (ImageView) ph, px(a, 80));
                }
            });
        });
    }

    /**
     * A recommendation as a wide card: its picture when already known (no new request; else its name on glass),
     * the name, and the one reason it is here. OK opens its page and Menu its quick menu, as on any title.
     */
    private static View pickCard(Host h, YoursData.Pick pk) {
        final Context c = h.activity();
        final LinearLayout card = new LinearLayout(c);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setFocusable(true);
        card.setTag(pk.item);
        card.setClipChildren(false);
        final FrameLayout frame = new FrameLayout(c);
        frame.setBackground(Kit.shape(c, 12, 0x24FFFFFF, 0x2EFFFFFF));
        Kit.round(c, frame, 12);
        String wide = Charts.knownBackdrop(pk.item[3]);
        if (wide != null && !wide.isEmpty()) {
            Art pic = new Art(c);
            pic.setScaleType(ImageView.ScaleType.CENTER_CROP);
            frame.addView(pic, new FrameLayout.LayoutParams(-1, -1));
            h.picture(wide.replace("s1440", "s640"), pic, px(c, 210));
        } else {
            TextView name = light(c, pk.item[0], 18, 0xE6FFFFFF);
            name.setMaxLines(2);
            name.setEllipsize(TextUtils.TruncateAt.END);
            name.setPadding(px(c, 14), 0, px(c, 14), 0);
            frame.addView(name, new FrameLayout.LayoutParams(-1, -2, Gravity.CENTER_VERTICAL));
        }
        card.addView(frame, new LinearLayout.LayoutParams(px(c, 210), px(c, 118)));
        final TextView n = text(c, pk.item[0] + (pk.item[1].isEmpty() ? "" : "  (" + pk.item[1] + ")"), 13, 0xD9FFFFFF);
        n.setSingleLine(true);
        n.setEllipsize(TextUtils.TruncateAt.END);
        n.setPadding(px(c, 2), px(c, 9), px(c, 2), 0);
        card.addView(n, new LinearLayout.LayoutParams(px(c, 210), -2));
        TextView why = text(c, pk.reason, 11, 0x99FFFFFF);
        why.setMaxLines(2);
        why.setEllipsize(TextUtils.TruncateAt.END);
        why.setPadding(px(c, 2), px(c, 3), px(c, 2), 0);
        card.addView(why, new LinearLayout.LayoutParams(px(c, 210), -2));
        card.setOnFocusChangeListener((v, f) -> {
            frame.animate().scaleX(f ? 1.07f : 1f).scaleY(f ? 1.07f : 1f).translationZ(f ? px(c, 10) : 0f).setDuration(Ui.FOCUS_MS).start();
            frame.setForeground(f ? Kit.shape(c, 12, 0, 0xFFFFFFFF) : null);
            n.setTextColor(f ? 0xFFFFFFFF : 0xD9FFFFFF);
        });
        h.item(card);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.setMargins(px(c, 4), px(c, 4), px(c, 18), 0);
        card.setLayoutParams(lp);
        return card;
    }

    // ---- the year's story ---------------------------------------------------------------------------------

    /**
     * The year in review as a story: one big card at a time, and under it a row of chapters. Right walks the
     * chapters and each one shows its card, so the story is stepped through with Right alone (and Left goes back);
     * OK does the same as Right. `back` is how many years back (0 this year). Below: the best of the year, and
     * the year before.
     */
    static View year(LinearLayout body, final Host h, YoursData.Data d, int back) {
        MainActivity a = h.activity();
        int thisYear = java.util.Calendar.getInstance().get(java.util.Calendar.YEAR), year = thisYear - back;
        h.head(year + (d != null && d.kid ? "  MY YEAR" : "  IN REVIEW"), Profiles.current(a)[1]);
        if (d == null) return waiting(body);
        final List<YoursData.Card> cards = YoursData.story(d, year);
        final FrameLayout stage = new FrameLayout(a);
        stage.setBackground(card(a));
        stage.setClipChildren(true);
        LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(-1, px(a, 290));
        sl.topMargin = px(a, 16);
        sl.setMarginEnd(px(a, 12));
        body.addView(stage, sl);

        // The chapters, in a row that scrolls sideways when ten of them are wider than the page.
        LinearLayout chapters = strip(body);
        chapters.setPadding(px(a, 2), px(a, 14), px(a, 20), px(a, 6));
        final List<View> pills = new ArrayList<>();
        final boolean[] first = {true};
        for (int i = 0; i < cards.size(); i++) {
            final int at = i;
            final View p = h.pill(cards.get(i).chapter, (Runnable) () -> {
                if (at + 1 < pills.size()) pills.get(at + 1).requestFocus();
            });
            final View.OnFocusChangeListener was = p.getOnFocusChangeListener();
            p.setOnFocusChangeListener((v, f) -> {
                if (was != null) was.onFocusChange(v, f);
                if (f) showCard(stage, cards.get(at), at, cards.size(), !first[0]);
                first[0] = false;
            });
            pills.add(p);
            chapters.addView(p);
        }
        showCard(stage, cards.get(0), 0, cards.size(), false);

        LinearLayout more = new LinearLayout(a);
        more.setPadding(px(a, 2), px(a, 14), 0, 0);
        if (d.years.contains(year - 1)) more.addView(h.pill("See " + (year - 1), new int[]{YEAR, back + 1}));
        if (back > 0) more.addView(h.pill("See " + thisYear, new int[]{YEAR, 0}));
        if (more.getChildCount() > 0) body.addView(more);

        List<String[]> best = best(d, year);
        if (!best.isEmpty() && !d.kid) {
            section(body, "THE BEST YOU WATCHED  ·  BY IMDB SCORE");
            h.titles(best, 4);
        }
        TextView note = text(a, d.kid ? "" : "Counted by when you marked titles watched. Hours are an estimate: films by running time "
                + "where known, IPTV by where you stopped. IPTV keeps your last 300 plays.", 9, 0x80FFFFFF);
        note.setPadding(px(a, 2), px(a, 16), px(a, 40), 0);
        body.addView(note);
        return pills.get(0);
    }

    /** The year's watched titles as list items, best IMDb score first; eight at most. */
    static List<String[]> best(YoursData.Data d, int year) {
        List<YoursData.Entry> seen = new ArrayList<>();
        java.util.Calendar cal = java.util.Calendar.getInstance(d.input.zone);
        for (YoursData.Entry e : d.input.entries) {
            if (!e.has(Library.WATCHED) || e.when() <= 0) continue;
            cal.setTimeInMillis(e.when());
            if (cal.get(java.util.Calendar.YEAR) == year) seen.add(e);
        }
        java.util.Collections.sort(seen, (x, y) -> Double.compare(y.imdb, x.imdb));
        List<String[]> out = new ArrayList<>();
        for (YoursData.Entry e : seen) if (out.size() < 8) out.add(e.item());
        return out;
    }

    /** Puts one card on the stage: its colour washed in from the left, then its words, sliding in when stepped to. */
    private static void showCard(FrameLayout stage, YoursData.Card card, int at, int of, boolean slide) {
        Context c = stage.getContext();
        stage.removeAllViews();
        View wash = new View(c);
        wash.setBackground(new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{(card.color & 0x00FFFFFF) | 0x47000000, (card.color & 0x00FFFFFF) | 0x10000000, 0x00000000}));
        Kit.round(c, wash, 16);
        stage.addView(wash, new FrameLayout.LayoutParams(-1, -1));

        LinearLayout col = new LinearLayout(c);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(px(c, 40), px(c, 30), px(c, 40), px(c, 24));
        TextView kick = text(c, card.kicker, 12, (card.color & 0x00FFFFFF) | 0xE6000000);
        kick.setLetterSpacing(0.18f);
        kick.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        col.addView(kick);
        TextView big = light(c, card.big, card.big.length() > 22 ? 40 : 54, 0xFFFFFFFF);
        big.setSingleLine(true);
        big.setEllipsize(TextUtils.TruncateAt.END);
        big.setPadding(0, px(c, 6), 0, 0);
        col.addView(big);
        TextView line = light(c, card.line, 20, 0xE6FFFFFF);
        line.setMaxLines(2);
        line.setPadding(0, px(c, 2), px(c, 40), 0);
        col.addView(line);
        if ("months".equals(card.chart)) {
            LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(px(c, 520), px(c, 96));
            cl.topMargin = px(c, 12);
            col.addView(new Taste.Columns(c, card.values, card.labels, card.color), cl);
        } else if ("genres".equals(card.chart)) {
            List<YoursData.Slice> s = new ArrayList<>();
            int total = 0;
            for (int v : card.values) total += v;
            for (int i = 0; i < card.values.length; i++)
                s.add(new YoursData.Slice("", card.labels[i], card.colors[i], card.values[i], card.values[i] / (float) Math.max(1, total)));
            View bal = balance(c, s, slide, card.of);
            bal.setPadding(0, px(c, 22), px(c, 40), 0);
            col.addView(bal);
        }
        stage.addView(col, new FrameLayout.LayoutParams(-1, -1));
        LinearLayout foot = new LinearLayout(c);
        foot.setGravity(Gravity.CENTER_VERTICAL);
        TextView f = text(c, card.foot, 11, 0x99FFFFFF);
        f.setMaxLines(2);
        foot.addView(f, new LinearLayout.LayoutParams(0, -2, 1f));
        TextView count = text(c, (at + 1) + " / " + of + (at + 1 < of ? "    Right ›" : ""), 11, 0xB3FFFFFF);
        count.setPadding(px(c, 20), 0, 0, 0);
        foot.addView(count);
        FrameLayout.LayoutParams fl = new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM);
        fl.setMargins(px(c, 40), 0, px(c, 30), px(c, 18));
        stage.addView(foot, fl);
        if (slide) {
            col.setAlpha(0f);
            col.setTranslationX(px(c, 28));
            col.animate().alpha(1f).translationX(0f).setDuration(Ui.REVEAL_MS).setInterpolator(new DecelerateInterpolator(2f)).start();
        }
    }

    // ---- badges ---------------------------------------------------------------------------------------

    /**
     * The badge collection: the one nearest to being earned, large, with what it still takes; then every badge on
     * its shelf. Selecting a badge says what it is for in the line under the hero (no press needed).
     */
    static View badges(LinearLayout body, final Host h, YoursData.Data d) {
        final MainActivity a = h.activity();
        h.head(d != null && d.kid ? "STICKERS" : "BADGES", d == null ? "" : d.earned + " of " + d.badges.size() + " earned");
        if (d == null) return waiting(body);
        LinearLayout hero = new LinearLayout(a);
        hero.setGravity(Gravity.CENTER_VERTICAL);
        hero.setPadding(px(a, 26), px(a, 18), px(a, 26), px(a, 18));
        hero.setBackground(card(a));
        YoursData.Badge next = d.next;
        YoursData.Badge shown = next != null ? next : d.badges.get(d.badges.size() - 1);
        LinearLayout.LayoutParams ml = new LinearLayout.LayoutParams(px(a, 104), px(a, 104));
        ml.setMarginEnd(px(a, 26));
        hero.addView(new Taste.Medal(a, shown.mark, shown.done(), shown.tint), ml);
        LinearLayout col = new LinearLayout(a);
        col.setOrientation(LinearLayout.VERTICAL);
        col.addView(caption(a, next == null ? "EVERY ONE EARNED" : "NEXT UP"));
        TextView name = light(a, shown.name, 30, 0xFFFFFFFF);
        name.setPadding(0, px(a, 4), 0, 0);
        col.addView(name);
        TextView what = text(a, shown.what + (next == null ? "" : "   ·   " + shown.have + " of " + shown.need), 14, 0xD9FFFFFF);
        what.setPadding(0, px(a, 2), 0, px(a, 10));
        col.addView(what);
        if (next != null) {
            col.addView(new Balance(a, new float[]{shown.done()}, new int[]{shown.tint}, true), new LinearLayout.LayoutParams(px(a, 360), px(a, 8)));
            TextView hint = text(a, shown.hint, 12, 0xA6FFFFFF);
            hint.setPadding(0, px(a, 8), 0, 0);
            col.addView(hint);
        }
        hero.addView(col, new LinearLayout.LayoutParams(0, -2, 1f));
        LinearLayout.LayoutParams hl = new LinearLayout.LayoutParams(-1, -2);
        hl.topMargin = px(a, 16);
        hl.setMarginEnd(px(a, 12));
        body.addView(hero, hl);

        final TextView about = text(a, "Select a badge to see what it is for.", 13, 0xB3FFFFFF);
        about.setPadding(px(a, 2), px(a, 14), 0, 0);
        body.addView(about);
        View first = null;
        for (String shelf : YoursData.SHELVES) {
            List<YoursData.Badge> on = new ArrayList<>();
            for (YoursData.Badge b : d.badges) if (b.shelf.equals(shelf)) on.add(b);
            if (on.isEmpty()) continue;
            if (!d.kid) section(body, shelf.toUpperCase(java.util.Locale.US));
            LinearLayout row = null;
            for (int i = 0; i < on.size(); i++) {
                if (i % 7 == 0) {
                    row = new LinearLayout(a);
                    row.setPadding(0, px(a, d.kid && first == null ? 14 : 2), 0, 0);
                    body.addView(row);
                }
                View m = medal(h, on.get(i), about);
                if (first == null) first = m;
                row.addView(m, new LinearLayout.LayoutParams(px(a, 118), -2));
            }
        }
        return first;
    }

    private static View medal(Host h, final YoursData.Badge b, final TextView about) {
        Context c = h.activity();
        LinearLayout cell = new LinearLayout(c);
        cell.setOrientation(LinearLayout.VERTICAL);
        cell.setGravity(Gravity.CENTER_HORIZONTAL);
        cell.setPadding(px(c, 4), px(c, 10), px(c, 4), px(c, 10));
        cell.addView(new Taste.Medal(c, b.mark, b.done(), b.tint), new LinearLayout.LayoutParams(px(c, 62), px(c, 62)));
        TextView name = text(c, b.name, 11, b.earned() ? 0xFFFFFFFF : 0xB3FFFFFF);
        name.setPadding(0, px(c, 7), 0, 0);
        name.setSingleLine(true);
        name.setEllipsize(TextUtils.TruncateAt.END);
        name.setGravity(Gravity.CENTER_HORIZONTAL);
        cell.addView(name, new LinearLayout.LayoutParams(-1, -2));
        TextView far = text(c, b.earned() ? "Earned" : b.have + " of " + b.need, 10, b.earned() ? 0xCCFFFFFF : 0x80FFFFFF);
        far.setGravity(Gravity.CENTER_HORIZONTAL);
        cell.addView(far, new LinearLayout.LayoutParams(-1, -2));
        final String words = b.name + "   ·   " + b.what + (b.earned() ? "   ·   earned" : "   ·   " + b.hint);
        final MainActivity a = h.activity();
        selectable(h, cell, px(c, 14), (Runnable) () -> a.notice(words), () -> about.setText(words));
        cell.setBackground(Kit.clear());
        final View.OnFocusChangeListener was = cell.getOnFocusChangeListener();
        cell.setOnFocusChangeListener((v, f) -> {
            was.onFocusChange(v, f);
            if (!f) v.setBackground(Kit.clear());               // only the selected one shows glass
        });
        return cell;
    }

    // ---- the taste profile ---------------------------------------------------------------------------------

    /**
     * The taste profile: the sentence, the wheel of genres, when the viewer watches (a 24-hour clock from IPTV's
     * history) and when what they watch was made, how they and the critics compare, and the way out of the habit:
     * their blind spots and "Surprise me", which says why it picks what it picks.
     */
    static View taste(LinearLayout body, final Host h, YoursData.Data d) {
        MainActivity a = h.activity();
        h.head("TASTE PROFILE", Profiles.current(a)[1]);
        if (d == null) return waiting(body);
        TextView say = light(a, d.sentence, 26, 0xFFFFFFFF);
        say.setPadding(px(a, 2), px(a, 16), px(a, 40), 0);
        body.addView(say);
        if (!d.basis.isEmpty()) {
            TextView basis = text(a, d.basis, 11, 0x80FFFFFF);
            basis.setPadding(px(a, 2), px(a, 6), 0, 0);
            body.addView(basis);
        }
        // No genres yet (a new profile): Surprise me still works, and gives the page something to select.
        if (d.genres.isEmpty()) return surpriseRow(body, h, d);

        LinearLayout row = new LinearLayout(a);
        row.setPadding(0, px(a, 10), 0, 0);
        String[] names = new String[d.genres.size()];
        float[] values = new float[names.length];
        int[] colors = new int[names.length];
        for (int i = 0; i < names.length; i++) {
            names[i] = d.genres.get(i).name;
            values[i] = d.genres.get(i).weight / (float) d.genres.get(0).weight;
            colors[i] = d.genres.get(i).color;
        }
        LinearLayout.LayoutParams wl = new LinearLayout.LayoutParams(px(a, 400), px(a, 300));
        wl.setMarginEnd(px(a, 20));
        row.addView(new Taste.Wheel(a, names, values, colors, true), wl);
        LinearLayout col = new LinearLayout(a);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(0, px(a, 14), 0, 0);
        if (d.plays >= 8) {
            LinearLayout clock = new LinearLayout(a);
            clock.setGravity(Gravity.CENTER_VERTICAL);
            clock.addView(new Clock(a, d.hours), new LinearLayout.LayoutParams(px(a, 128), px(a, 128)));
            LinearLayout words = new LinearLayout(a);
            words.setOrientation(LinearLayout.VERTICAL);
            words.setPadding(px(a, 18), 0, 0, 0);
            words.addView(caption(a, "WHEN YOU WATCH"));
            TextView w = light(a, d.when.isEmpty() ? "All through the day" : "Mostly " + d.when, 20, 0xFFFFFFFF);
            w.setPadding(0, px(a, 4), 0, px(a, 2));
            words.addView(w);
            words.addView(text(a, "From when your last " + d.plays + " plays in IPTV began", 11, 0x80FFFFFF));
            clock.addView(words, new LinearLayout.LayoutParams(0, -2, 1f));
            col.addView(clock);
        }
        if (!d.decades.isEmpty()) {
            TextView cap = caption(a, "WHEN WHAT YOU WATCH WAS MADE");
            cap.setPadding(0, px(a, 16), 0, 0);
            col.addView(cap);
            int[] counts = new int[d.decades.size()];
            String[] labels = new String[counts.length];
            int i = 0;
            for (Map.Entry<Integer, Integer> e : d.decades.entrySet()) {
                counts[i] = e.getValue();
                labels[i++] = "'" + String.valueOf(e.getKey()).substring(2) + "s";
            }
            col.addView(new Taste.Columns(a, counts, labels, Ui.FOCUS), new LinearLayout.LayoutParams(px(a, Math.min(380, 56 * counts.length)), px(a, 96)));
        }
        row.addView(col, new LinearLayout.LayoutParams(0, -2, 1f));
        body.addView(row);

        if (d.rated >= 4) {
            section(body, "YOU AND THE CRITICS");
            int tens = Math.round(d.agree * 10f / d.rated);
            TextView t = light(a, "You agree with Rotten Tomatoes " + tens + " times in 10.", 20, 0xFFFFFFFF);
            t.setPadding(px(a, 2), 0, 0, 0);
            body.addView(t);
            String apart = (d.lovedPanned != null ? "You liked " + d.lovedPanned.title + " (critics: " + d.lovedPanned.rt + "%)" : "")
                    + (d.lovedPanned != null && d.pannedLoved != null ? "   ·   " : "")
                    + (d.pannedLoved != null ? "you did not like " + d.pannedLoved.title + " (critics: " + d.pannedLoved.rt + "%)" : "");
            if (!apart.isEmpty()) {
                TextView s = text(a, Character.toUpperCase(apart.charAt(0)) + apart.substring(1) + ".", 12, 0xA6FFFFFF);
                s.setPadding(px(a, 2), px(a, 6), px(a, 40), 0);
                body.addView(s);
            }
        }

        return surpriseRow(body, h, d);
    }

    /** "Outside your usual": the genres the viewer keeps to and has never tried, and Surprise me (returned). */
    private static View surpriseRow(LinearLayout body, Host h, YoursData.Data d) {
        MainActivity a = h.activity();
        section(body, "OUTSIDE YOUR USUAL");
        String usual = d.usual.isEmpty() ? "" : "Your usual: " + Taste.join(d.usual) + ".";
        String never = d.blindSpots.isEmpty() ? "" : "  Never watched yet: " + Taste.join(d.blindSpots) + ".";
        TextView why = light(a, usual + never, 18, 0xF2FFFFFF);
        why.setPadding(px(a, 2), 0, px(a, 40), 0);
        body.addView(why);
        LinearLayout acts = new LinearLayout(a);
        acts.setGravity(Gravity.CENTER_VERTICAL);
        acts.setPadding(px(a, 2), px(a, 14), 0, 0);
        View surprise = h.button("Surprise me", false, h::surprise);
        acts.addView(surprise);
        TextView how = text(a, "Five titles rated 7.2 or more on IMDb, from genres outside your usual three and none you dislike. New ones on every press.", 11, 0x99FFFFFF);
        how.setMaxLines(2);
        acts.addView(how, new LinearLayout.LayoutParams(0, -2, 1f));
        body.addView(acts);
        return surprise;
    }

    // ---- share watchlist ----------------------------------------------------------------------------------

    /** The share page's code, kept while the watchlist is unchanged. */
    private static String shareText = "";
    private static Qr shareQr;

    /**
     * Share watchlist: a big code for a phone's camera on the left (the titles as plain text, then a short code),
     * and on the right what the phone gets: the first titles, the code itself, and Import for someone else's.
     */
    static View share(LinearLayout body, final Host h) {
        MainActivity a = h.activity();
        final List<String[]> mine = Library.list(a.prefs(), Library.WATCHLIST);
        h.head("SHARE WATCHLIST", mine.size() + (mine.size() == 1 ? " title" : " titles"));
        LinearLayout row = new LinearLayout(a);
        row.setPadding(px(a, 2), px(a, 18), 0, 0);
        if (!mine.isEmpty()) {
            String now = Taste.shareText(Profiles.current(a)[1], mine);
            synchronized (Yours.class) {
                if (!now.equals(shareText)) {
                    shareText = now;
                    shareQr = Qr.encode(now.getBytes(java.nio.charset.StandardCharsets.UTF_8), -1);
                }
            }
            LinearLayout left = new LinearLayout(a);
            left.setOrientation(LinearLayout.VERTICAL);
            left.setGravity(Gravity.CENTER_HORIZONTAL);
            left.addView(new Taste.Code(a, shareQr), new LinearLayout.LayoutParams(px(a, 290), px(a, 290)));
            TextView under = text(a, "Point a phone's camera here", 12, 0xB3FFFFFF);
            under.setPadding(0, px(a, 10), 0, 0);
            left.addView(under);
            LinearLayout.LayoutParams ll = new LinearLayout.LayoutParams(-2, -2);
            ll.setMarginEnd(px(a, 34));
            row.addView(left, ll);
        }
        LinearLayout col = new LinearLayout(a);
        col.setOrientation(LinearLayout.VERTICAL);
        row.addView(col, new LinearLayout.LayoutParams(0, -2, 1f));
        body.addView(row);
        TextView say = light(a, mine.isEmpty() ? "Your watchlist is empty" : "Take your watchlist with you", 26, 0xFFFFFFFF);
        col.addView(say);
        TextView how = text(a, mine.isEmpty() ? "Save a few titles and a code appears here for a phone to read. You can still bring in someone else's list: choose Import and enter their code."
                : "The phone shows the list as plain text, ready to send to anyone. Its last line is a short code: on another TV with this home screen, Import it to add the same titles.", 13, 0xD9FFFFFF);
        how.setLineSpacing(0f, 1.3f);
        how.setPadding(0, px(a, 8), px(a, 40), 0);
        col.addView(how);
        if (!mine.isEmpty()) {
            TextView cap = caption(a, "ON IT");
            cap.setPadding(0, px(a, 16), 0, px(a, 4));
            col.addView(cap);
            StringBuilder list = new StringBuilder();
            int n = Math.min(6, mine.size());
            for (int i = 0; i < n; i++)
                list.append(i == 0 ? "" : "\n").append(mine.get(i)[0]).append(mine.get(i)[1].isEmpty() ? "" : "  (" + mine.get(i)[1] + ")");
            if (mine.size() > n) list.append("\n… and ").append(mine.size() - n).append(" more");
            TextView titles = text(a, list.toString(), 14, 0xF2FFFFFF);
            titles.setLineSpacing(0f, 1.25f);
            col.addView(titles);
            TextView code = text(a, Taste.code(mine, 40), 11, 0xCCFFFFFF);
            code.setTypeface(Typeface.MONOSPACE);
            code.setMaxLines(2);
            code.setEllipsize(TextUtils.TruncateAt.END);
            code.setPadding(px(a, 12), px(a, 8), px(a, 12), px(a, 8));
            code.setBackground(card(a));
            LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(-1, -2);
            cl.topMargin = px(a, 14);
            cl.setMarginEnd(px(a, 40));
            col.addView(code, cl);
        }
        LinearLayout acts = new LinearLayout(a);
        acts.setPadding(0, px(a, 16), 0, 0);
        View importer = h.button("Import a code", false, h::importWatchlist);
        acts.addView(importer);
        col.addView(acts);
        TextView note = text(a, "Nothing leaves this TV until a phone reads the screen. To enter a long code, the Fire TV phone app's keyboard lets you paste it.", 11, 0x80FFFFFF);
        note.setPadding(0, px(a, 12), px(a, 40), 0);
        col.addView(note);
        return importer;
    }

    // ---- drawn pieces ---------------------------------------------------------------------------------------

    /**
     * A capsule cut into parts (each its share, in its colour), on a faint track; one part alone is a progress
     * bar. The parts grow in from the left when the page opens.
     */
    static final class Balance extends View {
        private final float[] shares;
        private final int[] colors;
        private float grown;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        Balance(Context c, float[] shares, int[] colors, boolean animate) {
            super(c);
            this.shares = shares;
            this.colors = colors;
            if (animate) {
                ValueAnimator a = ValueAnimator.ofFloat(0f, 1f).setDuration(700);
                a.setStartDelay(Ui.SLIDE_IN_MS);
                a.setInterpolator(new DecelerateInterpolator(2f));
                a.addUpdateListener(v -> {
                    grown = (Float) v.getAnimatedValue();
                    invalidate();
                });
                a.start();
            } else {
                grown = 1f;
            }
        }

        @Override
        protected void onDraw(Canvas c) {
            float w = getWidth(), hgt = getHeight(), r = hgt / 2f, gap = shares.length > 1 ? hgt * 0.3f : 0f;
            paint.setColor(0x1FFFFFFF);
            c.drawRoundRect(new RectF(0, 0, w, hgt), r, r, paint);
            float x = 0;
            for (int i = 0; i < shares.length; i++) {
                float len = w * shares[i] * grown;
                if (len < 1) continue;
                paint.setColor(colors[i]);
                c.drawRoundRect(new RectF(x, 0, Math.max(x + hgt, x + len - gap), hgt), r, r, paint);
                x += len;
            }
        }
    }

    /** A 24-hour clock of when plays began: one bar per hour round a ring, midnight at the top, longest where most. */
    static final class Clock extends View {
        private final int[] hours;
        private final float d;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG), text = new Paint(Paint.ANTI_ALIAS_FLAG);

        Clock(Context c, int[] hours) {
            super(c);
            this.hours = hours;
            d = c.getResources().getDisplayMetrics().density;
            paint.setStrokeCap(Paint.Cap.ROUND);
            text.setTextAlign(Paint.Align.CENTER);
            text.setTextSize(9 * d);
            text.setColor(0x99FFFFFF);
        }

        @Override
        protected void onDraw(Canvas c) {
            float cx = getWidth() / 2f, cy = getHeight() / 2f, outer = Math.min(cx, cy) - 12 * d, inner = outer * 0.42f;
            int max = 1;
            for (int v : hours) max = Math.max(max, v);
            paint.setStrokeWidth(4.5f * d);
            for (int h = 0; h < 24; h++) {
                double ang = Math.toRadians(h * 15 - 90);
                float dx = (float) Math.cos(ang), dy = (float) Math.sin(ang);
                float reach = inner + (outer - inner) * Math.max(0.06f, hours[h] / (float) max);
                paint.setColor(hours[h] == 0 ? 0x1FFFFFFF : h >= 22 || h < 5 ? Ui.INDIGO : h >= 17 ? Ui.ORANGE : Ui.YELLOW);
                c.drawLine(cx + dx * inner, cy + dy * inner, cx + dx * reach, cy + dy * reach, paint);
            }
            float lr = outer + 7 * d;
            c.drawText("0", cx, cy - lr + 3 * d, text);
            c.drawText("12", cx, cy + lr + 3 * d, text);
            c.drawText("6", cx + lr, cy + 3 * d, text);
            c.drawText("18", cx - lr, cy + 3 * d, text);
        }
    }
}
