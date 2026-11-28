package com.gathin.tvhome;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.recyclerview.widget.RecyclerView;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Locale;

/** The pieces the home screen's pages and IPTV both draw the same way: badges and round faces. */
final class Kit {
    private Kit() {
    }

    private static int px(Context c, float dp) {
        return (int) (dp * c.getResources().getDisplayMetrics().density);
    }

    /** A small outlined box of words: a rating, a quality, a language, a chart place. */
    static TextView badge(Context c, String words) {
        TextView t = new TextView(c);
        t.setText(words);
        t.setTextColor(0xD9FFFFFF);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        t.setSingleLine(true);
        t.setPadding(px(c, 5), px(c, 1), px(c, 5), px(c, 1));
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(px(c, 3));
        g.setStroke(Math.max(1, px(c, 0.75f)), 0x99FFFFFF);
        t.setBackground(g);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.setMarginStart(px(c, 10));
        t.setLayoutParams(lp);
        return t;
    }

    /**
     * A person as a round face: initials on grey until their portrait arrives (put it in the Art kept in the
     * column's R.id.icon tag), the name under it, and a second line (Director, Following). The ring (child 0)
     * is what turns white when selected; the caller makes the column focusable and lights the ring.
     */
    static LinearLayout face(Context c, String who, String line) {
        LinearLayout v = new LinearLayout(c);
        v.setOrientation(LinearLayout.VERTICAL);
        v.setGravity(Gravity.CENTER_HORIZONTAL);
        v.setClipChildren(false);
        String[] parts = who.trim().split("\\s+");
        String initials = (parts[0].isEmpty() ? "?" : parts[0].substring(0, 1))
                + (parts.length > 1 && !parts[parts.length - 1].isEmpty() ? parts[parts.length - 1].substring(0, 1) : "");
        FrameLayout ring = new FrameLayout(c);
        ring.setPadding(px(c, 3), px(c, 3), px(c, 3), px(c, 3));
        TextView letters = new TextView(c);
        letters.setText(initials.toUpperCase(Locale.US));
        letters.setTextColor(0xE6FFFFFF);
        letters.setTextSize(TypedValue.COMPLEX_UNIT_SP, 24);
        letters.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        letters.setGravity(Gravity.CENTER);
        GradientDrawable disc = new GradientDrawable();
        disc.setShape(GradientDrawable.OVAL);
        disc.setColor(0xFF3A3A42);
        letters.setBackground(disc);
        ring.addView(letters, new FrameLayout.LayoutParams(-1, -1));
        final Art photo = new Art(c);
        photo.setScaleType(ImageView.ScaleType.CENTER_CROP);
        oval(photo);
        photo.setAlpha(0f);
        photo.shown = () -> photo.post(() -> {
            photo.animate().cancel();
            photo.setAlpha(0f);
            photo.animate().alpha(1f).setDuration(Ui.REVEAL_MS).start();
        });
        ring.addView(photo, new FrameLayout.LayoutParams(-1, -1));
        v.setTag(R.id.icon, photo);
        v.addView(ring, new LinearLayout.LayoutParams(px(c, 78), px(c, 78)));
        TextView n = new TextView(c);
        n.setText(who);
        n.setTextColor(0xFFFFFFFF);
        n.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        n.setGravity(Gravity.CENTER_HORIZONTAL);
        n.setMaxLines(2);
        n.setEllipsize(TextUtils.TruncateAt.END);
        n.setPadding(0, px(c, 8), 0, 0);
        v.addView(n, new LinearLayout.LayoutParams(px(c, 104), -2));
        TextView r = new TextView(c);
        r.setText(line == null || line.isEmpty() ? " " : line);
        r.setTextColor(0x8CFFFFFF);
        r.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        r.setGravity(Gravity.CENTER_HORIZONTAL);
        r.setSingleLine(true);
        v.addView(r, new LinearLayout.LayoutParams(px(c, 104), -2));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.setMarginEnd(px(c, 10));
        v.setLayoutParams(lp);
        return v;
    }

    /** All of a stream, stopping once `cap` bytes are in (Integer.MAX_VALUE: no limit). */
    static byte[] readAll(InputStream in, int cap) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] b = new byte[16384];
        for (int n; (n = in.read(b)) > 0 && out.size() < cap; ) out.write(b, 0, n);
        return out.toByteArray();
    }

    /** A sideways-scrolling row with no scroll bar that lets selected pieces grow past its edges. */
    static HorizontalScrollView strip(Context c) {
        HorizontalScrollView hs = new HorizontalScrollView(c);
        hs.setHorizontalScrollBarEnabled(false);
        hs.setClipChildren(false);
        hs.setClipToPadding(false);
        return hs;
    }

    // ---- small helpers for the pieces below --------------------------------------------------------------

    static TextView text(Context c, String s, int sp, int color) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextColor(color);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        if (sp >= 20) t.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        return t;
    }

    static GradientDrawable shape(Context c, float radiusDp, int fill, int rim) {
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(radiusDp < 0 ? px(c, 200) : px(c, radiusDp));
        g.setColor(fill);
        if (rim != 0) g.setStroke(Math.max(1, px(c, 0.75f)), rim);
        return g;
    }

    static void round(Context c, View v, final float radiusDp) {
        clip(v, radiusDp * c.getResources().getDisplayMetrics().density);
    }

    /** Clips a view to a rounded rectangle, the radius in pixels. */
    static void clip(View v, final float radiusPx) {
        v.setOutlineProvider(new android.view.ViewOutlineProvider() {
            @Override
            public void getOutline(View view, android.graphics.Outline o) {
                o.setRoundRect(0, 0, view.getWidth(), view.getHeight(), radiusPx);
            }
        });
        v.setClipToOutline(true);
    }

    /** Clips a view to the oval that fills it: a round face. */
    static void oval(View v) {
        v.setOutlineProvider(new android.view.ViewOutlineProvider() {
            @Override
            public void getOutline(View view, android.graphics.Outline o) {
                o.setOval(0, 0, view.getWidth(), view.getHeight());
            }
        });
        v.setClipToOutline(true);
    }

    /** Nothing, as a background. Swapping a background for none asks for a layout; swapping it for this does not. */
    static GradientDrawable clear() {
        return new GradientDrawable();
    }

    // ---- IPTV's picture cards: Continue Watching and episodes ----------------------------------------------


    /**
     * A wide card for Continue Watching: the picture, with a play mark, how far along and what is left written on
     * the picture itself, and the name under it. Selected, the picture grows and lifts; nothing turns white.
     */
    static View stillCard(Context c, String name, String line, String icon, float done, final Runnable press) {
        final LinearLayout card = new LinearLayout(c);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setFocusable(true);
        card.setClickable(true);
        card.setClipChildren(false);
        final FrameLayout frame = new FrameLayout(c);
        frame.setBackground(shape(c, 12, 0x24FFFFFF, 0));
        round(c, frame, 12);
        Art pic = new Art(c);
        pic.setScaleType(ImageView.ScaleType.CENTER_CROP);
        frame.addView(pic, new FrameLayout.LayoutParams(-1, -1));
        IptvStore.picture(icon, pic, px(c, 240));
        View fade = new View(c);
        fade.setBackground(new GradientDrawable(GradientDrawable.Orientation.BOTTOM_TOP, new int[]{0xD9000000, 0x00000000}));
        frame.addView(fade, new FrameLayout.LayoutParams(-1, px(c, 60), Gravity.BOTTOM));
        LinearLayout foot = new LinearLayout(c);
        foot.setGravity(Gravity.CENTER_VERTICAL);
        ImageView mark = new ImageView(c);
        mark.setImageDrawable(new Glyph(Glyph.PLAY, 0xFFFFFFFF));
        foot.addView(mark, new LinearLayout.LayoutParams(px(c, 11), px(c, 11)));
        if (done > 0f) {
            LinearLayout.LayoutParams ll = new LinearLayout.LayoutParams(px(c, 30), px(c, 3));
            ll.setMarginStart(px(c, 6));
            foot.addView(new Line(c, done), ll);
        }
        TextView t = text(c, line, 11, 0xFFFFFFFF);
        t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        t.setSingleLine(true);
        t.setPadding(px(c, 6), 0, 0, 0);
        foot.addView(t);
        FrameLayout.LayoutParams fl = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.START);
        fl.setMargins(px(c, 10), 0, px(c, 10), px(c, 9));
        frame.addView(foot, fl);
        card.addView(frame, new LinearLayout.LayoutParams(px(c, 224), px(c, 126)));
        TextView n = text(c, name, 13, 0xD9FFFFFF);
        n.setSingleLine(true);
        n.setEllipsize(TextUtils.TruncateAt.END);
        n.setPadding(px(c, 2), px(c, 9), px(c, 2), 0);
        card.addView(n, new LinearLayout.LayoutParams(px(c, 224), -2));
        card.setOnFocusChangeListener((v, f) -> {
            frame.animate().scaleX(f ? 1.07f : 1f).scaleY(f ? 1.07f : 1f).translationZ(f ? px(c, 10) : 0f).setDuration(Ui.FOCUS_MS).start();
            n.setTextColor(f ? 0xFFFFFFFF : 0xD9FFFFFF);
        });
        card.setOnClickListener(v -> press.run());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.setMargins(px(c, 4), px(c, 4), px(c, 18), 0);
        card.setLayoutParams(lp);
        return card;
    }

    /** An episode's card: built once per place in the list, filled by bindEpisode. */
    static View episodeCard(Context c) {
        final LinearLayout card = new LinearLayout(c);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setFocusable(true);
        card.setClickable(true);
        card.setClipChildren(false);
        final FrameLayout frame = new FrameLayout(c);
        frame.setBackground(shape(c, 12, 0x24FFFFFF, 0));
        round(c, frame, 12);
        Art pic = new Art(c);
        pic.setScaleType(ImageView.ScaleType.CENTER_CROP);
        frame.addView(pic, new FrameLayout.LayoutParams(-1, -1));
        View fade = new View(c);
        fade.setBackground(new GradientDrawable(GradientDrawable.Orientation.BOTTOM_TOP, new int[]{0xD9000000, 0x00000000}));
        frame.addView(fade, new FrameLayout.LayoutParams(-1, px(c, 56), Gravity.BOTTOM));
        LinearLayout foot = new LinearLayout(c);
        foot.setGravity(Gravity.CENTER_VERTICAL);
        FrameLayout.LayoutParams fl = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.START);
        fl.setMargins(px(c, 10), 0, px(c, 10), px(c, 8));
        frame.addView(foot, fl);
        card.addView(frame, new LinearLayout.LayoutParams(px(c, 236), px(c, 133)));
        final LinearLayout words = new LinearLayout(c);
        words.setOrientation(LinearLayout.VERTICAL);
        words.setPadding(px(c, 10), px(c, 8), px(c, 10), px(c, 10));
        words.setBackground(clear());
        TextView num = text(c, "", 11, 0x8CFFFFFF);
        num.setLetterSpacing(0.06f);
        num.setSingleLine(true);
        words.addView(num);
        TextView t = text(c, "", 14, 0xFFFFFFFF);
        t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        t.setSingleLine(true);
        t.setEllipsize(TextUtils.TruncateAt.END);
        words.addView(t);
        TextView plot = text(c, "", 12, 0xA6FFFFFF);
        plot.setLines(3);
        plot.setEllipsize(TextUtils.TruncateAt.END);
        plot.setPadding(0, px(c, 3), 0, 0);
        words.addView(plot);
        LinearLayout.LayoutParams wl = new LinearLayout.LayoutParams(px(c, 236), -2);
        wl.topMargin = px(c, 6);
        card.addView(words, wl);
        card.setOnFocusChangeListener((v, f) -> {
            frame.animate().scaleX(f ? 1.05f : 1f).scaleY(f ? 1.05f : 1f).translationZ(f ? px(c, 10) : 0f).setDuration(Ui.FOCUS_MS).start();
            words.setBackground(f ? shape(c, 12, 0x29FFFFFF, 0) : clear());
        });
        RecyclerView.LayoutParams lp = new RecyclerView.LayoutParams(-2, -2);
        lp.setMarginEnd(px(c, 18));
        card.setLayoutParams(lp);
        return card;
    }
    static void bindEpisode(Context c, String seriesName, View card, Xtream.Episode e, IptvStore.Seen s, String fallback, final Runnable press) {
        LinearLayout cardCol = (LinearLayout) card;
        FrameLayout frame = (FrameLayout) cardCol.getChildAt(0);
        LinearLayout words = (LinearLayout) cardCol.getChildAt(1);
        IptvStore.picture(e.image.isEmpty() ? fallback : e.image, (ImageView) frame.getChildAt(0), px(c, 240));
        LinearLayout foot = (LinearLayout) frame.getChildAt(2);
        foot.removeAllViews();
        boolean finished = s != null && s.finished(), going = s != null && s.dur > 0 && !finished && s.pos > 30_000;
        ImageView mark = new ImageView(c);
        mark.setImageDrawable(new Glyph(finished ? Glyph.CHECK : Glyph.PLAY, 0xFFFFFFFF));
        foot.addView(mark, new LinearLayout.LayoutParams(px(c, 11), px(c, 11)));
        if (going) {
            LinearLayout.LayoutParams ll = new LinearLayout.LayoutParams(px(c, 30), px(c, 3));
            ll.setMarginStart(px(c, 6));
            foot.addView(new Line(c, s.pos / (float) s.dur), ll);
        }
        String when = finished ? "Watched" : going ? IptvActivity.shortLeft(s.dur - s.pos) + " left" : e.secs > 0 ? IptvActivity.shortLeft(e.secs * 1000L) : "";
        TextView t = text(c, when, 11, 0xFFFFFFFF);
        t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        t.setPadding(px(c, 6), 0, 0, 0);
        foot.addView(t);
        ((TextView) words.getChildAt(0)).setText("EPISODE " + e.num);
        ((TextView) words.getChildAt(1)).setText(IptvStore.episodeName(e.title, seriesName, e.num));
        ((TextView) words.getChildAt(2)).setText(e.plot.isEmpty() ? " " : e.plot);
        card.setOnClickListener(v -> press.run());
    }
}
