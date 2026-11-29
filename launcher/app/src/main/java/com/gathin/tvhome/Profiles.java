package com.gathin.tvhome;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * Profiles: each person has their own wallpaper, dock, settings, lists and recommendations, kept in their own
 * settings file on the stick. A child's profile shows only the apps chosen for it and only children's titles,
 * and can be locked with a PIN so that leaving it (or opening the Control Center) needs a grown-up.
 *
 * The launcher cannot switch who is signed in inside Netflix and the other apps: those keep their own profiles.
 */
final class Profiles {

    /** Settings shared by everyone: who is active, and the PIN. */
    private static final String GLOBAL = "tvhome_global";

    /** {id, name, "1" for a child's profile, picture resource name or ""}. The first is the main profile. */
    static final String[][] ALL = {{"main", "Praveen", "0", "profile_praveen"}, {"anaisha", "Anaisha", "1", "profile_anaisha"},
            {"guest", "Guest", "0", ""}};          // a visitor: keeps nothing (see endGuest)

    private Profiles() {
    }

    static String[] current(Context c) {
        String id = c.getSharedPreferences(GLOBAL, Context.MODE_PRIVATE).getString("profile", ALL[0][0]);
        for (String[] p : ALL) if (p[0].equals(id)) return p;
        return ALL[0];
    }

    /**
     * Whether the profile `id` (read with current() when a background refresh began) is still the active one. A
     * refresh that finishes after a switch must drop what it got: it belongs to the profile that was left.
     */
    static boolean still(Context c, String id) {
        return current(c)[0].equals(id);
    }

    static boolean kid(Context c) {
        return "1".equals(current(c)[2]);
    }

    /** The active profile's settings. The main profile keeps the original file, so nothing is lost. */
    static SharedPreferences prefs(Context c) {
        String[] p = current(c);
        SharedPreferences sp = c.getSharedPreferences(p == ALL[0] ? "tvhome" : "tvhome_" + p[0], Context.MODE_PRIVATE);
        if ("1".equals(p[2]) && !sp.getBoolean("kid_seeded", false)) seedKid(c, sp);
        return sp;
    }

    /** A child's profile starts simple: no news page, a colourful wallpaper folder, and three family services. */
    private static void seedKid(Context c, SharedPreferences sp) {
        List<String> dock = new ArrayList<>();
        for (String pkg : new String[]{"com.netflix.ninja", "com.disney.disneyplus", "com.amazon.firebat"}) {
            if (c.getPackageManager().getLaunchIntentForPackage(pkg) != null
                    || c.getPackageManager().getLeanbackLaunchIntentForPackage(pkg) != null) dock.add(pkg);
        }
        sp.edit().putBoolean("kid_seeded", true).putBoolean("today_on", false).putInt("wallpaper_folder", 3)
                .putString("dock", android.text.TextUtils.join(",", dock)).apply();
    }

    static String pin(Context c) {
        return c.getSharedPreferences(GLOBAL, Context.MODE_PRIVATE).getString("kid_pin", "");
    }

    static void setPin(Context c, String pin) {
        c.getSharedPreferences(GLOBAL, Context.MODE_PRIVATE).edit().putString("kid_pin", pin).apply();
    }

    /** Makes another profile the active one and rebuilds the home screen as theirs. */
    /** A guest starts from nothing every time. */
    private static void clearGuest(Context c) {
        c.getSharedPreferences("tvhome_guest", Context.MODE_PRIVATE).edit().clear().apply();
    }

    /** The TV went to sleep with the guest active: forget everything and hand back to the main profile. */
    static boolean endGuest(Context c) {
        if (!"guest".equals(current(c)[0])) return false;
        clearGuest(c);
        c.getSharedPreferences(GLOBAL, Context.MODE_PRIVATE).edit().putString("profile", ALL[0][0]).apply();
        return true;
    }

    /** Set when a profile was just chosen: the home screen that is built next makes an entrance. */
    static boolean entering;

    static void switchTo(MainActivity a, String id) {
        entering = true;
        if ("guest".equals(id) || "guest".equals(current(a)[0])) clearGuest(a);
        a.getSharedPreferences(GLOBAL, Context.MODE_PRIVATE).edit().putString("profile", id).apply();
        Library.reset();
        Charts.reset();
        Today.reset();
        a.recreate();
    }

    /**
     * The "Who's watching?" screen, and the PIN pad it turns into. Drawn over the home screen; it takes every
     * key while it is up.
     */
    static final class Picker {
        private final MainActivity a;
        private final float d;
        private FrameLayout view;
        private final List<View> cards = new ArrayList<>();
        /** The profiles on screen, in card order. */
        private final List<String[]> shown = new ArrayList<>();
        private int sel;
        // PIN pad
        private String need, entered = "";
        private Runnable onPin;
        private boolean setting;
        private TextView dots, prompt;
        private final List<TextView> digits = new ArrayList<>();
        private int digit;

        Picker(MainActivity a) {
            this.a = a;
            this.d = a.getResources().getDisplayMetrics().density;
        }

        boolean isOpen() {
            return view != null;
        }

        private int px(float dp) {
            return (int) (dp * d);
        }

        private TextView text(String s, int sp, int color) {
            TextView t = new TextView(a);
            t.setText(s);
            t.setTextColor(color);
            t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
            t.setShadowLayer(8f, 0f, 1f, 0x80000000);
            t.setGravity(Gravity.CENTER);              // everything on this screen is centred
            return t;
        }

        private LinearLayout open(String heading) {
            close();
            view = new FrameLayout(a);
            view.setBackground(Frost.page(view));
            LinearLayout col = new LinearLayout(a);
            col.setOrientation(LinearLayout.VERTICAL);
            col.setGravity(Gravity.CENTER_HORIZONTAL);
            col.setClipChildren(false);                // the chosen picture grows a little past its row
            col.setClipToPadding(false);
            view.setClipChildren(false);
            TextView h = text(heading, 30, 0xFFFFFFFF);
            h.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
            col.addView(h);
            view.addView(col, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
            ((ViewGroup) a.findViewById(android.R.id.content)).addView(view, new FrameLayout.LayoutParams(-1, -1));
            view.setAlpha(0f);
            view.animate().alpha(1f).setDuration(220).start();
            return col;
        }

        /** True while the chosen picture is growing and the screen is fading: keys wait. */
        private boolean leaving;

        /**
         * The way out of "Who's watching?": the chosen picture grows and the others fall away while the whole
         * screen fades, then `then` runs (the home screen arrives underneath, or the other profile is loaded).
         */
        private void leave(final Runnable then) {
            if (view == null || leaving) return;
            leaving = true;
            for (int i = 0; i < cards.size(); i++) {
                View c = cards.get(i);
                if (i == sel) c.animate().scaleX(1.22f).scaleY(1.22f).setDuration(300).setInterpolator(new android.view.animation.DecelerateInterpolator(1.6f)).start();
                else c.animate().alpha(0f).scaleX(0.9f).scaleY(0.9f).setDuration(200).start();
            }
            view.animate().alpha(0f).setStartDelay(140).setDuration(260).withEndAction(() -> {
                leaving = false;
                then.run();
            }).start();
        }

        void close() {
            leaving = false;
            if (view == null) return;
            ((ViewGroup) a.findViewById(android.R.id.content)).removeView(view);
            view = null;
            cards.clear();
            digits.clear();
            onPin = null;
        }

        /** Who's watching? One round picture per profile; Left and Right choose, OK goes. */
        void show() {
            LinearLayout col = open("Who’s watching?");
            LinearLayout row = new LinearLayout(a);
            row.setClipChildren(false);
            row.setClipToPadding(false);
            row.setPadding(0, px(40), 0, 0);
            String[] now = current(a);
            shown.clear();
            boolean guests = Extras.on(a.getSharedPreferences("tvhome", Context.MODE_PRIVATE), "x_guest");
            for (String[] each : ALL) if (!"guest".equals(each[0]) || guests || each == now) shown.add(each);
            for (int i = 0; i < shown.size(); i++) {
                String[] p = shown.get(i);
                LinearLayout card = new LinearLayout(a);
                card.setOrientation(LinearLayout.VERTICAL);
                card.setGravity(Gravity.CENTER_HORIZONTAL);
                card.setPadding(px(30), 0, px(30), 0);
                card.setClipChildren(false);
                FrameLayout ring = new FrameLayout(a);
                ring.setPadding(px(5), px(5), px(5), px(5));
                View face;
                int res = p[3].isEmpty() ? 0 : a.getResources().getIdentifier(p[3], "drawable", a.getPackageName());
                if (res != 0) {
                    ImageView pic = new ImageView(a);
                    pic.setImageResource(res);
                    pic.setScaleType(ImageView.ScaleType.CENTER_CROP);
                    face = pic;
                } else {
                    // No picture: the first letter on a bright disc.
                    TextView letter = text(p[1].substring(0, 1), 60, 0xFFFFFFFF);
                    letter.setGravity(Gravity.CENTER);
                    GradientDrawable disc = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                            "1".equals(p[2]) ? new int[]{0xFFFF7EB3, 0xFFFFB347} : new int[]{0xFF5E5CE6, 0xFF0A84FF});
                    disc.setShape(GradientDrawable.OVAL);
                    letter.setBackground(disc);
                    face = letter;
                }
                Kit.oval(face);
                ring.addView(face, new FrameLayout.LayoutParams(px(150), px(150)));
                card.addView(ring);
                TextView name = text(p[1], 17, 0xFFFFFFFF);
                name.setPadding(0, px(14), 0, 0);
                card.addView(name);
                if ("1".equals(p[2])) card.addView(text("Kids", 11, 0xB3FFFFFF));
                card.setTag(ring);
                cards.add(card);
                row.addView(card);
                if (p == now) sel = i;
            }
            col.addView(row);
            TextView hint = text("Left and Right to choose, OK to start", 11, 0x99FFFFFF);
            hint.setPadding(0, px(30), 0, 0);
            col.addView(hint);
            paintCards();
        }

        private void paintCards() {
            for (int i = 0; i < cards.size(); i++) {
                View card = cards.get(i), ring = (View) card.getTag();
                GradientDrawable g = new GradientDrawable();
                g.setShape(GradientDrawable.OVAL);
                g.setColor(0x00000000);
                g.setStroke(px(3), i == sel ? 0xF2FFFFFF : 0x00FFFFFF);
                ring.setBackground(g);
                card.animate().scaleX(i == sel ? 1.1f : 0.94f).scaleY(i == sel ? 1.1f : 0.94f).alpha(i == sel ? 1f : 0.6f)
                        .setDuration(160).start();
            }
        }

        /** Asks for the PIN, then runs `then`. With no PIN set it runs at once. */
        void askPin(Runnable then) {
            if (pin(a).isEmpty()) {
                then.run();
                return;
            }
            pad("Enter the PIN", pin(a), false, then);
        }

        /** Sets a new four-digit PIN. */
        void choosePin(Runnable then) {
            pad("Choose a 4-digit PIN", null, true, then);
        }

        private void pad(String heading, String expected, boolean set, Runnable then) {
            LinearLayout col = open(heading);
            need = expected;
            setting = set;
            entered = "";
            digit = 0;
            dots = text("", 34, 0xFFFFFFFF);
            dots.setLetterSpacing(0.4f);
            dots.setPadding(0, px(22), 0, px(18));
            col.addView(dots);
            LinearLayout row = new LinearLayout(a);
            for (int i = 0; i < 10; i++) {
                TextView t = text(String.valueOf(i), 22, 0xFFFFFFFF);
                t.setGravity(Gravity.CENTER);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(px(52), px(52));
                lp.setMargins(px(5), 0, px(5), 0);
                row.addView(t, lp);
                digits.add(t);
            }
            col.addView(row);
            prompt = text("Left and Right to choose a digit, OK to enter it, Back to cancel", 11, 0x99FFFFFF);
            prompt.setPadding(0, px(26), 0, 0);
            col.addView(prompt);
            onPin = then;              // after open(), which clears it
            paintPad();
        }

        private void paintPad() {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < 4; i++) sb.append(i < entered.length() ? '●' : '○');
            dots.setText(sb);
            for (int i = 0; i < digits.size(); i++) {
                GradientDrawable g = new GradientDrawable();
                g.setShape(GradientDrawable.OVAL);
                g.setColor(i == digit ? 0x402E8CFF : 0x1FFFFFFF);
                g.setStroke(px(i == digit ? 2 : 1), i == digit ? 0xF2FFFFFF : 0x33FFFFFF);
                digits.get(i).setBackground(g);
            }
        }

        /** Every key while the screen is up. */
        boolean onKey(KeyEvent e) {
            if (leaving) return true;
            if (e.getAction() != KeyEvent.ACTION_DOWN || e.getRepeatCount() > 0) return true;
            int key = e.getKeyCode();
            boolean ok = key == KeyEvent.KEYCODE_DPAD_CENTER || key == KeyEvent.KEYCODE_ENTER;
            if (!digits.isEmpty()) {                              // the PIN pad
                if (key == KeyEvent.KEYCODE_DPAD_LEFT) digit = (digit + 9) % 10;
                else if (key == KeyEvent.KEYCODE_DPAD_RIGHT) digit = (digit + 1) % 10;
                else if (key == KeyEvent.KEYCODE_BACK) {
                    close();
                    return true;
                } else if (ok) {
                    entered += digit;
                    if (entered.length() == 4) {
                        Runnable then = onPin;
                        if (setting) {
                            setPin(a, entered);
                            close();
                            if (then != null) then.run();
                        } else if (entered.equals(need)) {
                            close();
                            if (then != null) then.run();
                        } else {
                            entered = "";
                            prompt.setText("That is not the PIN. Try again, or press Back.");
                        }
                        return true;
                    }
                }
                paintPad();
                return true;
            }
            if (key == KeyEvent.KEYCODE_DPAD_LEFT) sel = Math.max(0, sel - 1);
            else if (key == KeyEvent.KEYCODE_DPAD_RIGHT) sel = Math.min(cards.size() - 1, sel + 1);
            else if (ok) {
                final String[] target = shown.get(sel);
                if (target == current(a)) {
                    a.arrive(false);                 // the home screen settles into place as this screen fades off it
                    leave(() -> {
                        close();
                        a.afterPicker();
                    });
                } else if (kid(a)) {
                    askPin(() -> switchTo(a, target[0]));          // leaving a child's profile needs the PIN
                } else {
                    leave(() -> switchTo(a, target[0]));
                }
                return true;
            }
            paintCards();
            return true;
        }
    }
}
