package com.gathin.tvhome;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.CornerPathEffect;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * Shared pieces of the viewer's own pages (worked out in YoursData, drawn by Yours): genre names and colours, the
 * code that carries a watchlist to another TV, and the small charts the pages draw. Nothing is sent anywhere.
 */
final class Taste {

    /** Genre code -> {name, colour}. */
    private static final Object[][] GENRES = {
            {"act", "Action", Ui.RED}, {"cmy", "Comedy", Ui.YELLOW}, {"drm", "Drama", Ui.BLUE}, {"trl", "Thriller", Ui.INDIGO},
            {"scf", "Sci-Fi", Ui.CYAN}, {"doc", "Documentary", Ui.GREEN}, {"hrr", "Horror", Ui.PINK}, {"rma", "Romance", 0xFFFF7AA8},
            {"crm", "Crime", Ui.PURPLE}, {"fnt", "Fantasy", Ui.MINT}, {"ani", "Animation", Ui.ORANGE}, {"fml", "Family", Ui.TEAL},
            {"hst", "History", 0xFFC9A46B}, {"msc", "Music", 0xFFE08BFF}, {"war", "War", 0xFF9AA5B1}, {"wsn", "Western", 0xFFD08A4E},
            {"spt", "Sport", 0xFF8BE04E}, {"rly", "Reality", 0xFFFFB3A0}, {"eur", "European", 0xFF7FA7FF},
    };

    private Taste() {
    }

    static String genreName(String code) {
        for (Object[] g : GENRES) if (g[0].equals(code)) return (String) g[1];
        return "";
    }

    static int genreColor(String code) {
        for (Object[] g : GENRES) if (g[0].equals(code)) return (Integer) g[2];
        return Ui.GREY;
    }

    /** The keys of a count, largest first; at most `n`. */
    static List<String> top(final Map<String, Integer> m, int n) {
        List<String> keys = new ArrayList<>(m.keySet());
        Collections.sort(keys, (x, y) -> m.get(y) != m.get(x).intValue() ? m.get(y) - m.get(x) : x.compareTo(y));
        return keys.size() > n ? new ArrayList<>(keys.subList(0, n)) : keys;
    }

    /** "Drama", "Drama and Thriller", "Drama, Thriller and Crime". */
    static String join(List<String> names) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < names.size(); i++) {
            b.append(i == 0 ? "" : i == names.size() - 1 ? " and " : ", ").append(names.get(i));
        }
        return b.toString();
    }

    // ---- the watchlist code ----------------------------------------------------------------------------

    /** A watchlist as a short code: each title's number at the source, in base 36, behind "WN1". */
    static String code(List<String[]> titles, int most) {
        StringBuilder b = new StringBuilder("WN1");
        int n = 0;
        for (String[] t : titles) {
            if (n >= most) break;
            try {
                long id = Long.parseLong(t[3].substring(2));
                b.append('-').append(Long.toString(id * 2 + (t[3].startsWith("ts") ? 1 : 0), 36).toUpperCase(java.util.Locale.US));
                n++;
            } catch (Exception ignored) {
            }
        }
        return b.toString();
    }

    /** The title ids in a code; empty if it is not one. Spaces, case and stray punctuation are forgiven. */
    static List<String> decode(String code) {
        List<String> out = new ArrayList<>();
        String c = code.toUpperCase(java.util.Locale.US).replaceAll("[^A-Z0-9-]", "");
        int at = c.indexOf("WN1-");
        if (at < 0) return out;
        for (String part : c.substring(at + 4).split("-")) {
            try {
                long v = Long.parseLong(part.toLowerCase(java.util.Locale.US), 36);
                String id = (v % 2 == 1 ? "ts" : "tm") + v / 2;
                if (v > 1 && !out.contains(id) && out.size() < 60) out.add(id);
            } catch (Exception ignored) {
            }
        }
        return out;
    }

    /**
     * What a phone reads off the screen: the watchlist as plain text, then the code. As many titles are named
     * as fit in a code a phone can still read from the sofa; the code itself always carries up to forty.
     */
    static String shareText(String owner, List<String[]> titles) {
        String code = code(titles, 40);
        String head = "Watchlist from " + owner + "'s TV\n", tail = "\nCode for another TV with this home screen:\n" + code;
        StringBuilder list = new StringBuilder();
        int n = 0;
        for (String[] t : titles) {
            String line = (n + 1) + ". " + t[0] + (t[1].isEmpty() ? "" : " (" + t[1] + ")") + "\n";
            if ((head + list + line + tail).getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 900 || n >= 40) break;
            list.append(line);
            n++;
        }
        return head + list + tail;
    }

    // ---- small charts ----------------------------------------------------------------------------------

    /**
     * The taste wheel: one petal per genre, as long as the viewer favours it, each in its genre's colour, with
     * the name outside. The petals grow out from the middle when the page opens.
     */
    static final class Wheel extends View {
        private final String[] names;
        private final float[] values;
        private final int[] colors;
        private final float d;
        private float grown = 0f;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG), label = new Paint(Paint.ANTI_ALIAS_FLAG);

        Wheel(Context c, String[] names, float[] values, int[] colors, boolean animate) {
            super(c);
            this.names = names;
            this.values = values;
            this.colors = colors;
            d = c.getResources().getDisplayMetrics().density;
            paint.setPathEffect(new CornerPathEffect(5 * d));
            label.setColor(0xF2FFFFFF);
            label.setTextSize(11.5f * d);
            label.setShadowLayer(6f, 0f, 1f, 0x73000000);
            if (animate) {
                ValueAnimator a = ValueAnimator.ofFloat(0f, 1f).setDuration(900);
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
            int n = names.length;
            if (n == 0) return;
            float cx = getWidth() / 2f, cy = getHeight() / 2f, outer = getHeight() / 2f - 26 * d, inner = outer * 0.2f;
            float each = 360f / n, gap = n == 1 ? 0 : 5f;
            for (int i = 0; i < n; i++) {
                float start = -90 + i * each + gap / 2, sweep = each - gap;
                paint.setShader(null);
                paint.setColor(0x14FFFFFF);
                c.drawPath(wedge(cx, cy, inner, outer, start, sweep), paint);
                float reach = inner + (outer - inner) * Math.max(0.12f, values[i]) * grown;
                double mid = Math.toRadians(start + sweep / 2);
                float mx = (float) Math.cos(mid), my = (float) Math.sin(mid);
                paint.setColor(0xFFFFFFFF);
                paint.setShader(new LinearGradient(cx + mx * inner, cy + my * inner, cx + mx * reach, cy + my * reach,
                        (colors[i] & 0x00FFFFFF) | 0x80000000, colors[i], Shader.TileMode.CLAMP));
                c.drawPath(wedge(cx, cy, inner, reach, start, sweep), paint);
                label.setTextAlign(Math.abs(mx) < 0.3f ? Paint.Align.CENTER : mx > 0 ? Paint.Align.LEFT : Paint.Align.RIGHT);
                float lr = outer + 10 * d;
                c.drawText(names[i], cx + mx * lr, cy + my * lr + (my > 0.3f ? 10 * d : my < -0.3f ? 0 : 4 * d), label);
            }
        }

        private static Path wedge(float cx, float cy, float r0, float r1, float start, float sweep) {
            Path p = new Path();
            p.arcTo(new RectF(cx - r1, cy - r1, cx + r1, cy + r1), start, sweep, true);
            p.arcTo(new RectF(cx - r0, cy - r0, cx + r0, cy + r0), start + sweep, -sweep, false);
            p.close();
            return p;
        }
    }

    /** A row of upright bars with a count above each and a name below: months of the year, or decades. */
    static final class Columns extends View {
        private final int[] values;
        private final String[] names;
        private final int color;
        private final float d;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG), text = new Paint(Paint.ANTI_ALIAS_FLAG);

        Columns(Context c, int[] values, String[] names, int color) {
            super(c);
            this.values = values;
            this.names = names;
            this.color = color;
            d = c.getResources().getDisplayMetrics().density;
            text.setTextAlign(Paint.Align.CENTER);
            text.setTextSize(10 * d);
        }

        @Override
        protected void onDraw(Canvas c) {
            int n = values.length, max = 1;
            for (int v : values) max = Math.max(max, v);
            float slot = getWidth() / (float) n, w = Math.min(slot * 0.62f, 34 * d), base = getHeight() - 18 * d, top = 16 * d;
            for (int i = 0; i < n; i++) {
                float x = slot * i + slot / 2, h = (base - top) * values[i] / max;
                paint.setShader(null);
                paint.setColor(0x14FFFFFF);
                c.drawRoundRect(new RectF(x - w / 2, top, x + w / 2, base), 5 * d, 5 * d, paint);
                if (values[i] > 0) {
                    h = Math.max(h, 6 * d);
                    paint.setColor(0xFFFFFFFF);
                    paint.setShader(new LinearGradient(0, base - h, 0, base, color, (color & 0x00FFFFFF) | 0x80000000, Shader.TileMode.CLAMP));
                    c.drawRoundRect(new RectF(x - w / 2, base - h, x + w / 2, base), 5 * d, 5 * d, paint);
                    text.setColor(0xF2FFFFFF);
                    c.drawText(String.valueOf(values[i]), x, base - h - 4 * d, text);
                }
                text.setColor(0x99FFFFFF);
                c.drawText(names[i], x, getHeight() - 4 * d, text);
            }
        }
    }

    /**
     * A badge: a medallion with its mark in the middle. Earned, it is filled with light; not yet, it is an
     * outline with a ring showing how far along it is.
     */
    static final class Medal extends View {
        private final String mark;
        private final float done;
        private final int color;
        private final float d;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG), text = new Paint(Paint.ANTI_ALIAS_FLAG);

        Medal(Context c, String mark, float done, int color) {
            super(c);
            this.mark = mark;
            this.done = done;
            this.color = color;
            d = c.getResources().getDisplayMetrics().density;
            text.setTextAlign(Paint.Align.CENTER);
            text.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        }

        @Override
        protected void onDraw(Canvas c) {
            float cx = getWidth() / 2f, cy = getHeight() / 2f, r = Math.min(cx, cy) - 3 * d;
            boolean earned = done >= 1f;
            paint.setShader(null);
            if (earned) {
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(0xFFFFFFFF);
                paint.setShader(new LinearGradient(cx - r, cy - r, cx + r, cy + r, lighten(color), color, Shader.TileMode.CLAMP));
                c.drawCircle(cx, cy, r, paint);
                paint.setShader(null);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(1.5f * d);
                paint.setColor(0x99FFFFFF);
                c.drawCircle(cx, cy, r - 3.5f * d, paint);
            } else {
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(0x14FFFFFF);
                c.drawCircle(cx, cy, r, paint);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(2.5f * d);
                paint.setColor(0x26FFFFFF);
                c.drawCircle(cx, cy, r, paint);
                if (done > 0) {
                    paint.setStrokeCap(Paint.Cap.ROUND);
                    paint.setColor(color);
                    c.drawArc(new RectF(cx - r, cy - r, cx + r, cy + r), -90, 360 * done, false, paint);
                }
            }
            text.setColor(earned ? 0xFFFFFFFF : 0x80FFFFFF);
            text.setTextSize((mark.length() >= 3 ? 13 : mark.length() == 2 ? 16 : 20) * d);
            if (earned) text.setShadowLayer(4f, 0f, 1f, 0x66000000);
            c.drawText(mark, cx, cy - (text.ascent() + text.descent()) / 2, text);
        }

        private static int lighten(int color) {
            int r = (color >> 16) & 0xFF, g = (color >> 8) & 0xFF, b = color & 0xFF;
            return 0xFF000000 | (r + (255 - r) / 2) << 16 | (g + (255 - g) / 2) << 8 | (b + (255 - b) / 2);
        }
    }

    /** A QR code as a view: dark modules on a white card with the quiet margin the standard asks for. */
    static final class Code extends View {
        private final Qr qr;
        private final Paint paint = new Paint();

        Code(Context c, Qr qr) {
            super(c);
            this.qr = qr;
        }

        @Override
        protected void onDraw(Canvas c) {
            float r = getWidth() * 0.035f;
            paint.setAntiAlias(true);
            paint.setColor(0xFFFFFFFF);
            c.drawRoundRect(new RectF(0, 0, getWidth(), getHeight()), r, r, paint);
            if (qr == null) return;
            // Whole pixels per module, so every edge is sharp for the phone's camera.
            int cell = Math.max(1, Math.min(getWidth(), getHeight()) / (qr.size + 8));
            float ox = (getWidth() - cell * qr.size) / 2f, oy = (getHeight() - cell * qr.size) / 2f;
            paint.setAntiAlias(false);
            paint.setColor(0xFF000000);
            for (int y = 0; y < qr.size; y++) {
                for (int x = 0; x < qr.size; x++) {
                    if (qr.dark[y][x]) c.drawRect(ox + x * cell, oy + y * cell, ox + (x + 1) * cell, oy + (y + 1) * cell, paint);
                }
            }
        }
    }
}
