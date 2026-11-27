package com.gathin.tvhome;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.SurfaceView;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.media3.common.C;
import androidx.media3.common.Format;
import androidx.media3.common.MediaItem;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.common.TrackSelectionOverride;
import androidx.media3.common.Tracks;
import androidx.media3.common.VideoSize;
import androidx.media3.common.text.Cue;
import androidx.media3.common.text.CueGroup;
import androidx.media3.datasource.DefaultDataSource;
import androidx.media3.datasource.DefaultHttpDataSource;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The IPTV player. The picture is always full screen; everything else is glass that floats over it and fades
 * away: a transport bar along the bottom, an options sheet from the right (audio, subtitles, picture, speed,
 * timer), a channel list for live TV, and a "next episode" capsule.
 *
 * Remote: OK plays and pauses. Left and Right scrub (hold to go faster; the picture jumps when you let go).
 * Down or Menu opens the options. On live TV, Up and Down change channel, OK shows the channel list and Left
 * returns to the previous channel. Where a film or episode was left is remembered.
 */
public class IptvPlayer extends Activity implements Player.Listener {

    /** One thing to play, with what is needed to show it, remember it, and fall back if it will not start. */
    static final class Entry {
        String url = "", alt = "", title = "", sub = "", key = "", itemKey = "", icon = "";
        boolean live, fromStart;
        int num;

        static Entry live(Context c, Xtream.Item x) {
            Entry e = new Entry();
            e.url = Xtream.url(c, x, false);
            e.alt = Xtream.url(c, x, true);
            e.title = x.name;
            e.sub = "Channel " + x.num;
            e.num = x.num;
            e.key = e.itemKey = x.key();
            e.icon = x.icon;
            e.live = true;
            return e;
        }

        static Entry film(Context c, Xtream.Item x) {
            Entry e = new Entry();
            e.url = Xtream.url(c, x, false);
            e.title = x.clean;
            e.sub = x.year;
            e.key = e.itemKey = x.key();
            e.icon = x.icon;
            return e;
        }

        static Entry episode(Context c, Xtream.Item series, Xtream.Episode ep) {
            Entry e = new Entry();
            e.url = Xtream.url(c, ep);
            e.title = series.clean;
            e.sub = "S" + ep.season + " E" + ep.num + (ep.title.isEmpty() ? "" : "   ·   " + ep.title);
            e.key = "e:" + ep.id;
            e.itemKey = series.key();
            e.icon = series.icon;
            return e;
        }
    }

    private static final String TAG = "IptvPlayer";
    private static List<Entry> queue = new ArrayList<>();
    private static int index;

    static void start(Context c, List<Entry> entries, int at) {
        queue = entries;
        index = at;
        c.startActivity(new Intent(c, IptvPlayer.class));
        if (c instanceof Activity) ((Activity) c).overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
    }

    @Override
    public void finish() {
        super.finish();
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
    }

    private final Handler main = new Handler(Looper.getMainLooper());
    private float d;
    private FrameLayout root;
    private SurfaceView surface;
    private ExoPlayer player;
    private Entry now;
    private TextView subtitles, title, sub, timeNow, timeAll, bubble, status, nextCard;
    private LinearLayout keys, quick;
    /** Which round button of the quick row is selected; -1 while the row is closed. */
    private int quickAt = -1;
    private final List<Runnable> quickDo = new ArrayList<>();
    private Bar bar;
    private View top, bottom;
    private LinearLayout sheet, channels;
    private boolean controlsShown, scrubbing, stopAfter, triedAlt;
    private long scrubTo;
    private int retries, aspect, subSize = 1;
    private float speed = 1f;
    private VideoSize size = VideoSize.UNKNOWN;
    private long sleepAt;
    /** The small picture of where a scrub will land, and what fetches it. */
    private android.widget.ImageView preview;
    private final java.util.concurrent.ExecutorService thumbs = java.util.concurrent.Executors.newSingleThreadExecutor();
    private android.media.MediaMetadataRetriever frames;
    private String framesFor = "";
    private volatile long wantFrame = -1;
    private boolean noPreviews;

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        UiAudit.attach(this);
        d = getResources().getDisplayMetrics().density;
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        Ui.FOCUS = Extras.themeColor(Profiles.prefs(this));
        if (queue.isEmpty()) {
            finish();
            return;
        }
        root = new FrameLayout(this);
        root.setBackgroundColor(0xFF000000);
        setContentView(root);
        surface = new SurfaceView(this);
        root.addView(surface, new FrameLayout.LayoutParams(-1, -1, Gravity.CENTER));

        subtitles = text("", 22, 0xFFFFFFFF);
        subtitles.setGravity(Gravity.CENTER);
        subtitles.setShadowLayer(8f, 0f, 2f, 0xFF000000);
        subtitles.setPadding(px(120), 0, px(120), 0);
        FrameLayout.LayoutParams sl = new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM);
        sl.bottomMargin = px(52);
        root.addView(subtitles, sl);

        buildControls();
        DefaultHttpDataSource.Factory http = new DefaultHttpDataSource.Factory().setAllowCrossProtocolRedirects(true)
                .setUserAgent("Mozilla/5.0 (Linux; Android 7.1) tvhome-iptv").setConnectTimeoutMs(15000).setReadTimeoutMs(20000);
        player = new ExoPlayer.Builder(this)
                .setMediaSourceFactory(new DefaultMediaSourceFactory(this).setDataSourceFactory(new DefaultDataSource.Factory(this, http)))
                .build();
        player.setVideoSurfaceView(surface);
        player.addListener(this);
        root.getViewTreeObserver().addOnPreDrawListener(() -> {
            Ui.keepInk();                  // the selected row: white with dark words, as everywhere else
            return true;
        });
        // The audio and subtitles every title starts with (IPTV Settings); a title's own remembered choice still wins.
        android.content.SharedPreferences langs = Profiles.prefs(this);
        String audio = langs.getString("iptv_audio_lang", ""), subs = langs.getString("iptv_sub_lang", "");
        if (!audio.isEmpty() || !subs.isEmpty()) {
            androidx.media3.common.TrackSelectionParameters.Builder tb = player.getTrackSelectionParameters().buildUpon();
            if (!audio.isEmpty()) tb.setPreferredAudioLanguage(audio);
            if (!subs.isEmpty()) tb.setPreferredTextLanguage(subs).setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false);
            player.setTrackSelectionParameters(tb.build());
        }
        play(index);
        main.post(tick);
    }

    // ---- building blocks -------------------------------------------------------------------------------

    private int px(float dp) {
        return (int) (dp * d);
    }

    private TextView text(String s, int sp, int color) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextColor(color);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        return t;
    }

    /** Glass that floats over moving video: a dark, slightly clear surface with a hairline of light at its rim. */
    private GradientDrawable glass(float radiusDp, int fill) {
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(px(radiusDp));
        g.setColor(fill);
        g.setStroke(Math.max(1, px(0.75f)), 0x40FFFFFF);
        return g;
    }

    private void buildControls() {
        // Top: what is playing, on a soft shade so it reads over a bright picture.
        LinearLayout t = new LinearLayout(this);
        t.setOrientation(LinearLayout.VERTICAL);
        t.setPadding(px(60), px(34), px(60), px(46));
        GradientDrawable shade = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{0xB3000000, 0x00000000});
        t.setBackground(shade);
        title = text("", 26, 0xFFFFFFFF);
        title.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        title.setSingleLine(true);
        t.addView(title);
        sub = text("", 14, 0xD9FFFFFF);
        sub.setPadding(0, px(4), 0, 0);
        t.addView(sub);
        top = t;
        root.addView(t, new FrameLayout.LayoutParams(-1, -2, Gravity.TOP));

        // Bottom: the transport bar, a capsule of glass.
        LinearLayout b = new LinearLayout(this);
        b.setOrientation(LinearLayout.VERTICAL);
        b.setPadding(px(26), px(14), px(26), px(12));
        b.setBackground(glass(26, 0xA6101016));
        LinearLayout line = new LinearLayout(this);
        line.setGravity(Gravity.CENTER_VERTICAL);
        timeNow = text("0:00", 14, 0xFFFFFFFF);
        line.addView(timeNow, new LinearLayout.LayoutParams(px(74), -2));
        bar = new Bar(this);
        line.addView(bar, new LinearLayout.LayoutParams(0, px(22), 1f));
        timeAll = text("", 14, 0xD9FFFFFF);
        timeAll.setGravity(Gravity.END);
        line.addView(timeAll, new LinearLayout.LayoutParams(px(74), -2));
        b.addView(line);
        // Under the line: the keys, each as its own button's picture with one or two words.
        keys = new LinearLayout(this);
        keys.setGravity(Gravity.CENTER);
        keys.setPadding(0, px(8), 0, 0);
        b.addView(keys, new LinearLayout.LayoutParams(-1, -2));
        bottom = b;

        // Above the bar, when Menu is pressed: round buttons for subtitles, audio, favourite and the rest.
        quick = new LinearLayout(this);
        quick.setGravity(Gravity.CENTER);
        quick.setVisibility(View.GONE);
        FrameLayout.LayoutParams ql = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        ql.bottomMargin = px(136);
        root.addView(quick, ql);
        FrameLayout.LayoutParams bl = new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM);
        bl.setMargins(px(60), 0, px(60), px(34));
        root.addView(b, bl);

        // The time the picture will jump to, shown above the bar while scrubbing.
        bubble = text("", 30, 0xFFFFFFFF);
        bubble.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        bubble.setPadding(px(24), px(10), px(24), px(12));
        bubble.setBackground(glass(24, 0xC0101016));
        bubble.setVisibility(View.GONE);
        FrameLayout.LayoutParams ul = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        ul.bottomMargin = px(128);
        root.addView(bubble, ul);

        // A small picture of the moment the scrub will land on, above the time.
        preview = new android.widget.ImageView(this);
        preview.setScaleType(android.widget.ImageView.ScaleType.CENTER_CROP);
        preview.setBackground(glass(14, 0xFF101016));
        preview.setPadding(px(2), px(2), px(2), px(2));
        preview.setOutlineProvider(new android.view.ViewOutlineProvider() {
            @Override
            public void getOutline(View v, android.graphics.Outline o) {
                o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), px(14));
            }
        });
        preview.setClipToOutline(true);
        preview.setVisibility(View.GONE);
        FrameLayout.LayoutParams vl = new FrameLayout.LayoutParams(px(256), px(144), Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        vl.bottomMargin = px(196);
        root.addView(preview, vl);

        // Loading, and anything that went wrong.
        status = text("", 15, 0xFFFFFFFF);
        status.setPadding(px(22), px(11), px(22), px(12));
        status.setBackground(glass(22, 0xC0101016));
        status.setVisibility(View.GONE);
        root.addView(status, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));

        nextCard = text("", 15, 0xFFFFFFFF);
        nextCard.setPadding(px(22), px(12), px(22), px(13));
        nextCard.setBackground(glass(22, 0xD0101016));
        nextCard.setVisibility(View.GONE);
        FrameLayout.LayoutParams nl = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.END);
        nl.setMargins(0, 0, px(60), px(128));
        root.addView(nextCard, nl);
        top.setAlpha(0f);
        bottom.setAlpha(0f);
    }

    /** The line of the film: what has loaded, what has played, and (while scrubbing) where it will jump to. */
    private static final class Bar extends View {
        float played, loaded, target = -1f;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        Bar(Context c) {
            super(c);
        }

        @Override
        protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), mid = h / 2f, thick = h * 0.22f, r = thick / 2f;
            p.setColor(0x40FFFFFF);
            c.drawRoundRect(new RectF(0, mid - r, w, mid + r), r, r, p);
            p.setColor(0x73FFFFFF);
            c.drawRoundRect(new RectF(0, mid - r, w * Math.min(1f, loaded), mid + r), r, r, p);
            float at = target >= 0 ? target : played;
            p.setColor(Ui.FOCUS | 0xFF000000);
            c.drawRoundRect(new RectF(0, mid - r, w * Math.min(1f, at), mid + r), r, r, p);
            p.setColor(0xFFFFFFFF);
            c.drawCircle(Math.max(h * 0.35f, Math.min(w - h * 0.35f, w * at)), mid, target >= 0 ? h * 0.42f : h * 0.3f, p);
        }
    }

    // ---- playing ---------------------------------------------------------------------------------------

    private void play(int at) {
        index = Math.max(0, Math.min(queue.size() - 1, at));
        now = queue.get(index);
        retries = 0;
        triedAlt = false;
        noPreviews = false;
        cancelNext();
        title.setText(now.title);
        sub.setText(now.sub);
        subtitles.setText("");
        setKeys();
        closeQuick();
        timeAll.setVisibility(now.live ? View.INVISIBLE : View.VISIBLE);
        bar.setVisibility(now.live ? View.INVISIBLE : View.VISIBLE);
        timeNow.setText(now.live ? "LIVE" : "0:00");
        bar.played = bar.loaded = 0f;            // a new title starts with an empty line
        bar.target = -1f;
        bar.invalidate();
        open(now.url);
        showControls(true);
    }

    private void open(String address) {
        say("Loading…");
        player.setMediaItem(MediaItem.fromUri(address));
        player.setPlaybackSpeed(now.live ? 1f : speed);
        player.prepare();
        if (!now.live && !now.fromStart) {
            IptvStore.Seen left = IptvStore.seen(this, now.key);
            if (left != null && !left.finished() && left.pos > 30_000) {
                player.seekTo(left.pos);
                flash("Resumed at " + IptvActivity.clock(left.pos));
            }
        }
        now.fromStart = false;
        player.play();
    }

    private void say(String s) {
        status.setText(s);
        status.setVisibility(s.isEmpty() ? View.GONE : View.VISIBLE);
    }

    /** A message that goes away by itself. */
    private void flash(final String s) {
        say(s);
        main.postDelayed(() -> {
            if (s.contentEquals(status.getText())) say("");
        }, 2600);
    }

    @Override
    public void onPlaybackStateChanged(int state) {
        if (state == Player.STATE_BUFFERING) {
            if (status.getVisibility() != View.VISIBLE) say("Loading…");
        } else if (state == Player.STATE_READY) {
            if ("Loading…".contentEquals(status.getText())) say("");
            retries = 0;
        } else if (state == Player.STATE_ENDED && !now.live) {
            remember();
            if (stopAfter || index + 1 >= queue.size()) finish();
            else offerNext();
        }
    }

    // ---- the audio and subtitles chosen for a film or a series are kept for next time --------------------

    private String choiceFor = "";

    private List<Object[]> tracksOf(Tracks tracks, int type) {
        List<Object[]> found = new ArrayList<>();
        for (Tracks.Group g : tracks.getGroups()) {
            if (g.getType() != type) continue;
            for (int i = 0; i < g.length; i++) if (g.isTrackSupported(i)) found.add(new Object[]{g, i});
        }
        return found;
    }

    private static String langOf(Format f) {
        return f.language == null || f.language.equals("und") ? "" : f.language;
    }

    /** Keeps a choice of audio (type audio) or subtitles (type text; place -1 is Off) for this film or series. */
    private void keepChoice(int type, String lang, int place) {
        if (now == null) return;
        Profiles.prefs(this).edit().putString("iptv_track_" + (type == C.TRACK_TYPE_TEXT ? "s_" : "a_") + now.itemKey, lang + "\t" + place).apply();
    }

    @Override
    public void onTracksChanged(Tracks tracks) {
        if (now == null || player == null || tracks.isEmpty() || now.key.equals(choiceFor)) return;
        choiceFor = now.key;
        try {
            androidx.media3.common.TrackSelectionParameters.Builder b = player.getTrackSelectionParameters().buildUpon();
            boolean changed = false;
            for (int type : new int[]{C.TRACK_TYPE_AUDIO, C.TRACK_TYPE_TEXT}) {
                String kept = Profiles.prefs(this).getString("iptv_track_" + (type == C.TRACK_TYPE_TEXT ? "s_" : "a_") + now.itemKey, null);
                if (kept == null || kept.indexOf('\t') < 0) continue;
                String lang = kept.substring(0, kept.indexOf('\t'));
                int place = Integer.parseInt(kept.substring(kept.indexOf('\t') + 1));
                if (type == C.TRACK_TYPE_TEXT && place < 0) {
                    b.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true);
                    changed = true;
                    continue;
                }
                List<Object[]> found = tracksOf(tracks, type);
                String[] langs = new String[found.size()];
                for (int i = 0; i < langs.length; i++) langs[i] = langOf(((Tracks.Group) found.get(i)[0]).getTrackFormat((Integer) found.get(i)[1]));
                int at = IptvStore.pickTrack(langs, lang, place);
                if (at < 0) continue;
                Tracks.Group g = (Tracks.Group) found.get(at)[0];
                int i = (Integer) found.get(at)[1];
                if (g.isTrackSelected(i)) continue;
                b.setTrackTypeDisabled(type, false).setOverrideForType(new TrackSelectionOverride(g.getMediaTrackGroup(), i));
                changed = true;
            }
            if (changed) player.setTrackSelectionParameters(b.build());
        } catch (Exception e) {
            Log.w(TAG, "kept tracks not applied: " + e);
        }
    }

    @Override
    public void onPlayerError(PlaybackException error) {
        Log.w(TAG, "playback error: " + error.getErrorCodeName() + " " + error.getMessage());
        // A channel that will not start as a segmented stream is tried once as a plain one; otherwise two retries.
        if (now.live && !triedAlt && !now.alt.isEmpty()) {
            triedAlt = true;
            open(now.alt);
            return;
        }
        if (retries++ < 2) {
            say("Reconnecting…");
            main.postDelayed(() -> {
                if (player != null) {
                    long at = player.getCurrentPosition();
                    player.prepare();
                    if (!now.live && at > 0) player.seekTo(at);
                    player.play();
                }
            }, 1500);
            return;
        }
        int http = 0;
        for (Throwable t = error; t != null && http == 0; t = t.getCause())
            if (t instanceof androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException)
                http = ((androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException) t).responseCode;
        say(IptvStore.failWords(error.errorCode, http, now.live));
    }

    @Override
    public void onVideoSizeChanged(VideoSize s) {
        size = s;
        fit();
    }

    /** Sizes the picture: 0 fit (whole picture, bars if needed), 1 fill (no bars, edges cropped), 2 stretch. */
    private void fit() {
        int w = root.getWidth(), h = root.getHeight();
        if (w == 0 || h == 0 || size.width == 0 || size.height == 0) return;
        float video = size.width * size.pixelWidthHeightRatio / size.height, screen = w / (float) h;
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) surface.getLayoutParams();
        if (aspect == 2) {
            lp.width = w;
            lp.height = h;
        } else if ((video > screen) == (aspect == 0)) {
            lp.width = w;
            lp.height = Math.round(w / video);
        } else {
            lp.height = h;
            lp.width = Math.round(h * video);
        }
        surface.setLayoutParams(lp);
    }

    @Override
    public void onCues(CueGroup group) {
        StringBuilder b = new StringBuilder();
        for (Cue c : group.cues) if (c.text != null) b.append(b.length() > 0 ? "\n" : "").append(c.text);
        subtitles.setText(b.toString());
    }

    /** Every half second: the clock and the bar; every few seconds: where this was left; the sleep timer. */
    private final Runnable tick = new Runnable() {
        private int n;

        @Override
        public void run() {
            if (player == null) return;
            if (!now.live) {
                long pos = player.getCurrentPosition(), dur = player.getDuration();
                if (dur > 0 && dur != C.TIME_UNSET) {
                    bar.played = pos / (float) dur;
                    bar.loaded = player.getBufferedPosition() / (float) dur;
                    timeAll.setText(IptvActivity.clock(dur));
                }
                if (!scrubbing) timeNow.setText(IptvActivity.clock(pos));
                bar.invalidate();
            }
            if (++n % 10 == 0 && player.isPlaying()) remember();
            if (sleepAt > 0 && System.currentTimeMillis() >= sleepAt) {
                finish();
                return;
            }
            main.postDelayed(this, 500);
        }
    };

    private void remember() {
        if (player == null || now == null) return;
        long dur = player.getDuration();
        long pos = now.live ? 0 : player.getCurrentPosition();
        IptvStore.mark(this, now.key, now.itemKey, now.title, now.sub, now.icon, pos,
                now.live || dur == C.TIME_UNSET ? 0 : dur);
        // An episode watched to its end: the series stays in Continue Watching, on the episode after it ("Up next").
        if (!now.live && dur > 0 && dur != C.TIME_UNSET && pos > dur * 0.93 && index + 1 < queue.size()) {
            Entry next = queue.get(index + 1);
            if (next.itemKey.equals(now.itemKey) && !next.key.equals(now.key))
                IptvStore.mark(this, next.key, next.itemKey, next.title, next.sub, next.icon, IptvStore.UP_NEXT, 1);
        }
    }

    // ---- the next episode ------------------------------------------------------------------------------

    private int countdown;
    private final Runnable count = new Runnable() {
        @Override
        public void run() {
            if (countdown <= 0) {
                play(index + 1);
                return;
            }
            Entry next = queue.get(index + 1);
            nextCard.setText("Next   ·   " + next.sub + "\nStarts in " + countdown + "      OK: play now      Back: stop here");
            countdown--;
            main.postDelayed(this, 1000);
        }
    };

    private void offerNext() {
        countdown = 8;
        nextCard.setVisibility(View.VISIBLE);
        main.post(count);
    }

    private void cancelNext() {
        main.removeCallbacks(count);
        nextCard.setVisibility(View.GONE);
    }

    // ---- controls --------------------------------------------------------------------------------------

    private final Runnable hide = () -> showControls(false);

    private void showControls(boolean show) {
        main.removeCallbacks(hide);
        if (show != controlsShown) {
            controlsShown = show;
            top.animate().alpha(show ? 1f : 0f).setDuration(220).start();
            bottom.animate().alpha(show ? 1f : 0f).translationY(show ? 0f : px(18)).setDuration(220).start();
        }
        // They go away by themselves whenever the picture is meant to be running: right after a seek or after
        // un-pausing the player is not "playing" yet, but it has been told to play, and that is what counts.
        if (show && player != null && player.getPlayWhenReady() && !scrubbing && sheet == null && channels == null && quickAt < 0) {
            main.postDelayed(hide, 3500);
        }
    }

    @Override
    public void onIsPlayingChanged(boolean playing) {
        // The picture has started moving (again): the controls leave it clear a moment later.
        if (playing && controlsShown && !scrubbing && sheet == null && channels == null && quickAt < 0) {
            main.removeCallbacks(hide);
            main.postDelayed(hide, 3000);
        }
    }

    private final Runnable commit = this::commitScrub;

    /** One step of scrubbing. The longer the key is held, the bigger the steps; the picture moves on release. */
    private void scrub(int direction, int repeat, int base) {
        long dur = player.getDuration();
        if (dur <= 0 || dur == C.TIME_UNSET) return;
        if (!scrubbing) {
            scrubbing = true;
            scrubTo = player.getCurrentPosition();
            bubble.setVisibility(View.VISIBLE);
        }
        // A press moves 5 seconds; holding moves 10, then 30, then 60, then 180 at a time.
        int step = repeat < 5 ? base : repeat < 12 ? base * 2 : repeat < 24 ? base * 6 : repeat < 40 ? base * 12 : base * 36;
        scrubTo = Math.max(0, Math.min(dur - 2000, scrubTo + direction * step * 1000L));
        bar.target = scrubTo / (float) dur;
        bar.invalidate();
        long by = scrubTo - player.getCurrentPosition();
        bubble.setText(IptvActivity.clock(scrubTo) + "   " + (by >= 0 ? "+" : "−") + IptvActivity.clock(Math.abs(by)));
        timeNow.setText(IptvActivity.clock(scrubTo));
        showControls(true);
        askFrame(scrubTo);
        main.removeCallbacks(commit);
        main.postDelayed(commit, 900);
    }

    /**
     * Asks for the picture at a moment of the film, to show above the bar. It is read over a second connection
     * to the provider, so it is only done when the account allows two streams and the owner has not switched it
     * off; segmented streams cannot be read this way. Only the newest request is served.
     */
    private void askFrame(final long ms) {
        android.content.SharedPreferences store = Profiles.prefs(this);
        boolean allowed = Xtream.connections(this) >= 2 ? store.getBoolean("iptv_previews", true) : store.getBoolean("iptv_previews_try", false);
        if (noPreviews || now.live || now.url.contains(".m3u8") || !allowed) return;
        wantFrame = ms;
        final String url = now.url;
        thumbs.execute(() -> {
            if (ms != wantFrame) return;
            try {
                if (frames == null || !url.equals(framesFor)) {
                    if (frames != null) frames.release();
                    frames = new android.media.MediaMetadataRetriever();
                    java.util.Map<String, String> headers = new java.util.HashMap<>();
                    headers.put("User-Agent", "Mozilla/5.0 (Linux; Android 7.1) tvhome-iptv");
                    frames.setDataSource(url, headers);
                    framesFor = url;
                }
                android.graphics.Bitmap full = frames.getFrameAtTime(ms * 1000, android.media.MediaMetadataRetriever.OPTION_CLOSEST_SYNC);
                if (full == null) return;
                int w = 384, h = Math.max(1, Math.round(384f * full.getHeight() / Math.max(1, full.getWidth())));
                final android.graphics.Bitmap small = android.graphics.Bitmap.createScaledBitmap(full, w, h, true);
                if (small != full) full.recycle();
                main.post(() -> {
                    if (!scrubbing || now == null || !url.equals(now.url)) return;
                    preview.setImageBitmap(small);
                    preview.setVisibility(View.VISIBLE);
                });
            } catch (Throwable t) {
                Log.w(TAG, "no preview pictures for this title: " + t);
                noPreviews = true;
            }
        });
    }

    private void commitScrub() {
        main.removeCallbacks(commit);
        if (!scrubbing) return;
        scrubbing = false;
        bar.target = -1f;
        bubble.setVisibility(View.GONE);
        preview.setVisibility(View.GONE);
        wantFrame = -1;
        player.seekTo(scrubTo);
        player.play();
        showControls(true);
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent e) {
        int key = e.getKeyCode();
        boolean down = e.getAction() == KeyEvent.ACTION_DOWN, first = down && e.getRepeatCount() == 0;
        if (sheet != null || channels != null) {
            if (key == KeyEvent.KEYCODE_BACK || key == KeyEvent.KEYCODE_MENU || (key == KeyEvent.KEYCODE_DPAD_LEFT && sheet != null)
                    || (key == KeyEvent.KEYCODE_DPAD_RIGHT && channels != null)) {
                if (first) closePanels();
                return true;
            }
            return super.dispatchKeyEvent(e);
        }
        if (quickAt >= 0) {
            if (!first) return true;
            if (key == KeyEvent.KEYCODE_DPAD_LEFT || key == KeyEvent.KEYCODE_DPAD_RIGHT) {
                quickAt = Math.max(0, Math.min(quickDo.size() - 1, quickAt + (key == KeyEvent.KEYCODE_DPAD_LEFT ? -1 : 1)));
                paintQuick();
            } else if (key == KeyEvent.KEYCODE_DPAD_CENTER || key == KeyEvent.KEYCODE_ENTER) {
                quickDo.get(quickAt).run();
            } else if (key == KeyEvent.KEYCODE_BACK || key == KeyEvent.KEYCODE_MENU || key == KeyEvent.KEYCODE_DPAD_UP
                    || key == KeyEvent.KEYCODE_DPAD_DOWN) {
                closeQuick();
                showControls(true);
            }
            return true;
        }
        if (nextCard.getVisibility() == View.VISIBLE) {
            if (first && (key == KeyEvent.KEYCODE_DPAD_CENTER || key == KeyEvent.KEYCODE_ENTER || key == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)) play(index + 1);
            else if (first && key == KeyEvent.KEYCODE_BACK) finish();
            return true;
        }
        // Live TV, on a remote or keyboard with number keys: type a channel's number, and it tunes after a pause.
        int digit = key >= KeyEvent.KEYCODE_0 && key <= KeyEvent.KEYCODE_9 ? key - KeyEvent.KEYCODE_0
                : key >= KeyEvent.KEYCODE_NUMPAD_0 && key <= KeyEvent.KEYCODE_NUMPAD_9 ? key - KeyEvent.KEYCODE_NUMPAD_0 : -1;
        if (digit >= 0 && now != null && now.live) {
            if (first) {
                typed = typed >= 10_000 ? digit : typed * 10 + digit;
                say("Channel " + typed);
                main.removeCallbacks(tune);
                main.postDelayed(tune, 1500);
            }
            return true;
        }
        switch (key) {
            case KeyEvent.KEYCODE_BACK:
                if (first) {
                    if (scrubbing) {                     // Back while scrubbing: stay where the film is
                        scrubbing = false;
                        bar.target = -1f;
                        bubble.setVisibility(View.GONE);
                        preview.setVisibility(View.GONE);
                        wantFrame = -1;
                        main.removeCallbacks(commit);
                    } else {
                        finish();
                    }
                }
                return true;
            case KeyEvent.KEYCODE_DPAD_CENTER:
            case KeyEvent.KEYCODE_ENTER:
            case KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE:
            case KeyEvent.KEYCODE_MEDIA_PLAY:
            case KeyEvent.KEYCODE_MEDIA_PAUSE:
                if (!first) return true;
                if (status.getVisibility() == View.VISIBLE && status.getText().toString().contains("try again")) {
                    retries = 0;
                    triedAlt = false;
                    open(now.url);
                } else if (scrubbing) {
                    commitScrub();
                } else if (now.live && key != KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) {
                    showChannels();
                } else {
                    if (player.isPlaying()) player.pause();
                    else player.play();
                    showControls(true);
                }
                return true;
            case KeyEvent.KEYCODE_DPAD_LEFT:
            case KeyEvent.KEYCODE_DPAD_RIGHT:
            case KeyEvent.KEYCODE_MEDIA_REWIND:
            case KeyEvent.KEYCODE_MEDIA_FAST_FORWARD:
                if (!down) return true;
                boolean back = key == KeyEvent.KEYCODE_DPAD_LEFT || key == KeyEvent.KEYCODE_MEDIA_REWIND;
                if (now.live) {
                    if (first && back) previousChannel();
                    return true;
                }
                scrub(back ? -1 : 1, e.getRepeatCount(), key == KeyEvent.KEYCODE_DPAD_LEFT || key == KeyEvent.KEYCODE_DPAD_RIGHT ? 5 : 30);
                return true;
            case KeyEvent.KEYCODE_DPAD_UP:
            case KeyEvent.KEYCODE_DPAD_DOWN:
            case KeyEvent.KEYCODE_CHANNEL_UP:
            case KeyEvent.KEYCODE_CHANNEL_DOWN:
                if (!first) return true;
                if (now.live) {
                    boolean up = key == KeyEvent.KEYCODE_DPAD_UP || key == KeyEvent.KEYCODE_CHANNEL_UP;
                    play((index + (up ? -1 : 1) + queue.size()) % queue.size());
                } else if (key == KeyEvent.KEYCODE_DPAD_DOWN) {
                    openQuick();
                } else {
                    showControls(true);
                }
                return true;
            case KeyEvent.KEYCODE_MENU:
                if (first) openQuick();
                return true;
            default:
                return super.dispatchKeyEvent(e);
        }
    }

    // ---- the keys line and the quick row -----------------------------------------------------------------

    /** One key's hint: the key's own picture and a word or two. */
    private View keyChip(int glyph, String words) {
        LinearLayout c = new LinearLayout(this);
        c.setGravity(Gravity.CENTER_VERTICAL);
        android.widget.ImageView k = new android.widget.ImageView(this);
        k.setImageDrawable(new Glyph(glyph, 0xD9FFFFFF));
        c.addView(k, new LinearLayout.LayoutParams(px(16), px(16)));
        TextView t = text(words, 11, 0xB3FFFFFF);
        t.setPadding(px(6), 0, 0, 0);
        c.addView(t);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.setMargins(px(14), 0, px(14), 0);
        c.setLayoutParams(lp);
        return c;
    }

    /** The keys line under the bar, for a channel or for a film. */
    private void setKeys() {
        keys.removeAllViews();
        if (now.live) {
            keys.addView(keyChip(Glyph.KEY_DPAD, "Up / Down  Channel"));
            keys.addView(keyChip(Glyph.KEY_DPAD, "Left  Last channel"));
            keys.addView(keyChip(Glyph.KEY_OK, "Channel list"));
            keys.addView(keyChip(Glyph.KEY_MENU, "Subtitles, audio, favourite"));
        } else {
            keys.addView(keyChip(Glyph.KEY_OK, "Play / Pause"));
            keys.addView(keyChip(Glyph.KEY_DPAD, "Left / Right  5 s, hold for more"));
            keys.addView(keyChip(Glyph.KEY_MENU, "Subtitles, audio, more"));
        }
    }

    /** A round button of the quick row: its picture, and under it what it is set to now. */
    private View quickButton(int glyph, String words) {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        FrameLayout disc = new FrameLayout(this);
        android.widget.ImageView k = new android.widget.ImageView(this);
        k.setImageDrawable(new Glyph(glyph, 0xFFFFFFFF));
        FrameLayout.LayoutParams kl = new FrameLayout.LayoutParams(px(26), px(26), Gravity.CENTER);
        disc.addView(k, kl);
        col.addView(disc, new LinearLayout.LayoutParams(px(56), px(56)));
        TextView t = text(words, 12, 0xE6FFFFFF);
        t.setGravity(Gravity.CENTER);
        t.setSingleLine(true);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        t.setMaxWidth(px(130));
        t.setPadding(0, px(8), 0, 0);
        t.setShadowLayer(px(4), 0, 0, 0xCC000000);
        col.addView(t);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(px(130), -2);
        col.setLayoutParams(lp);
        return col;
    }

    /** The selected round button is white with a dark picture; the rest are dark glass with white ones. */
    private void paintQuick() {
        for (int i = 0; i < quick.getChildCount(); i++) {
            LinearLayout col = (LinearLayout) quick.getChildAt(i);
            FrameLayout disc = (FrameLayout) col.getChildAt(0);
            boolean on = i == quickAt;
            GradientDrawable g = new GradientDrawable();
            g.setShape(GradientDrawable.OVAL);
            g.setColor(on ? 0xFFFFFFFF : 0xB3101016);
            g.setStroke(Math.max(1, px(0.75f)), on ? 0xFFFFFFFF : 0x40FFFFFF);
            disc.setBackground(g);
            ((android.widget.ImageView) disc.getChildAt(0)).setColorFilter(on ? Ui.INK : 0xFFFFFFFF);
            disc.animate().scaleX(on ? 1.08f : 1f).scaleY(on ? 1.08f : 1f).setDuration(Ui.FOCUS_MS).start();
        }
    }

    /**
     * Menu (or Down on a film): a row of round buttons over the picture, so the common choices need no list.
     * Subtitles and Audio show what is on and step to the next choice on each OK; Favourite (on a channel)
     * switches; More opens every option.
     */
    private void openQuick() {
        if (player == null || now == null) return;
        quick.removeAllViews();
        quickDo.clear();
        Tracks tracks = player.getCurrentTracks();
        final List<Object[]> texts = tracksOf(tracks, C.TRACK_TYPE_TEXT), audios = tracksOf(tracks, C.TRACK_TYPE_AUDIO);
        if (!texts.isEmpty()) {
            final View b = quickButton(Glyph.SUBTITLES, subtitleNow(texts));
            quick.addView(b);
            quickDo.add(() -> {
                int at = -1;                                             // -1: Off
                for (int i = 0; i < texts.size(); i++) {
                    Tracks.Group g = (Tracks.Group) texts.get(i)[0];
                    if (g.isTrackSelected((Integer) texts.get(i)[1])) at = i;
                }
                int next = at + 1 >= texts.size() ? -1 : at + 1;
                if (next < 0) {
                    player.setTrackSelectionParameters(player.getTrackSelectionParameters().buildUpon().setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true).build());
                    keepChoice(C.TRACK_TYPE_TEXT, "", -1);
                    subtitles.setText("");
                } else {
                    Tracks.Group g = (Tracks.Group) texts.get(next)[0];
                    int i = (Integer) texts.get(next)[1];
                    keepChoice(C.TRACK_TYPE_TEXT, langOf(g.getTrackFormat(i)), next);
                    player.setTrackSelectionParameters(player.getTrackSelectionParameters().buildUpon().setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                            .setOverrideForType(new TrackSelectionOverride(g.getMediaTrackGroup(), i)).build());
                }
                ((TextView) ((LinearLayout) b).getChildAt(1)).setText(next < 0 ? "Subtitles off"
                        : trackName(((Tracks.Group) texts.get(next)[0]).getTrackFormat((Integer) texts.get(next)[1]), next + 1, true));
            });
        }
        if (audios.size() > 1) {
            final View b = quickButton(Glyph.AUDIO, audioNow(audios));
            quick.addView(b);
            quickDo.add(() -> {
                int at = 0;
                for (int i = 0; i < audios.size(); i++) {
                    Tracks.Group g = (Tracks.Group) audios.get(i)[0];
                    if (g.isTrackSelected((Integer) audios.get(i)[1])) at = i;
                }
                int next = (at + 1) % audios.size();
                Tracks.Group g = (Tracks.Group) audios.get(next)[0];
                int i = (Integer) audios.get(next)[1];
                keepChoice(C.TRACK_TYPE_AUDIO, langOf(g.getTrackFormat(i)), next);
                player.setTrackSelectionParameters(player.getTrackSelectionParameters().buildUpon().setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
                        .setOverrideForType(new TrackSelectionOverride(g.getMediaTrackGroup(), i)).build());
                ((TextView) ((LinearLayout) b).getChildAt(1)).setText(trackName(g.getTrackFormat(i), next + 1, false));
            });
        }
        if (now.live) {
            final boolean[] fav = {IptvStore.favourite(this, now.key)};
            final View b = quickButton(fav[0] ? Glyph.HEART_FULL : Glyph.HEART, fav[0] ? "Favourite" : "Add to favourites");
            quick.addView(b);
            quickDo.add(() -> {
                fav[0] = IptvStore.toggleFavourite(this, now.key);
                LinearLayout col = (LinearLayout) b;
                ((android.widget.ImageView) ((FrameLayout) col.getChildAt(0)).getChildAt(0)).setImageDrawable(new Glyph(fav[0] ? Glyph.HEART_FULL : Glyph.HEART, 0xFFFFFFFF));
                ((TextView) col.getChildAt(1)).setText(fav[0] ? "Favourite" : "Add to favourites");
                paintQuick();
                flash(now.title + (fav[0] ? " added to favourites" : " removed from favourites"));
            });
        }
        quick.addView(quickButton(Glyph.DOTS, "More"));
        quickDo.add(() -> {
            closeQuick();
            showSheet();
        });
        quickAt = 0;
        paintQuick();
        quick.setAlpha(0f);
        quick.setTranslationY(px(10));
        quick.setVisibility(View.VISIBLE);
        quick.animate().alpha(1f).translationY(0f).setDuration(Ui.REVEAL_MS).start();
        showControls(true);
    }

    private void closeQuick() {
        if (quick == null) return;
        quickAt = -1;
        quick.setVisibility(View.GONE);
    }

    private String subtitleNow(List<Object[]> texts) {
        for (int i = 0; i < texts.size(); i++) {
            Tracks.Group g = (Tracks.Group) texts.get(i)[0];
            int k = (Integer) texts.get(i)[1];
            if (g.isTrackSelected(k)) return trackName(g.getTrackFormat(k), i + 1, true);
        }
        return "Subtitles off";
    }

    private String audioNow(List<Object[]> audios) {
        for (int i = 0; i < audios.size(); i++) {
            Tracks.Group g = (Tracks.Group) audios.get(i)[0];
            int k = (Integer) audios.get(i)[1];
            if (g.isTrackSelected(k)) return trackName(g.getTrackFormat(k), i + 1, false);
        }
        return "Audio";
    }

    private int typed;
    private final Runnable tune = () -> {
        int[] nums = new int[queue.size()];
        for (int i = 0; i < nums.length; i++) nums[i] = queue.get(i).live ? queue.get(i).num : -1;
        int at = IptvStore.channelAt(nums, typed), asked = typed;
        typed = 0;
        if (at >= 0) play(at);
        else flash("No channel " + asked + " in this list");
    };

    private void previousChannel() {
        String key = IptvStore.lastChannel(this, now.key);
        for (int i = 0; key != null && i < queue.size(); i++) {
            if (queue.get(i).key.equals(key)) {
                play(i);
                return;
            }
        }
        flash("No previous channel in this list");
    }

    // ---- the options sheet and the channel list ----------------------------------------------------------

    private void closePanels() {
        for (final LinearLayout p : new LinearLayout[]{sheet, channels}) {
            if (p == null) continue;
            p.animate().translationX(p == sheet ? px(380) : -px(380)).alpha(0f).setDuration(200).withEndAction(() -> root.removeView(p)).start();
        }
        sheet = null;
        channels = null;
        showControls(true);
    }

    private LinearLayout panel(boolean right, String heading) {
        LinearLayout p = new LinearLayout(this);
        p.setOrientation(LinearLayout.VERTICAL);
        p.setPadding(px(22), px(24), px(22), px(18));
        p.setBackground(glass(30, 0xF5101014));        // solid enough that a film's own words never show through
        TextView h = text(heading, 22, 0xFFFFFFFF);
        h.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        h.setPadding(px(6), 0, 0, px(10));
        p.addView(h);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(px(360), -1, right ? Gravity.END : Gravity.START);
        lp.setMargins(px(24), px(24), px(24), px(24));
        root.addView(p, lp);
        p.setTranslationX(right ? px(380) : -px(380));
        p.animate().translationX(0f).setDuration(260).setInterpolator(new android.view.animation.DecelerateInterpolator(2f)).start();
        main.removeCallbacks(hide);
        return p;
    }

    private LinearLayout listIn(LinearLayout p) {
        ScrollView s = new ScrollView(this);
        s.setVerticalScrollBarEnabled(false);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(0, 0, 0, px(20));
        s.addView(body);
        p.addView(s, new LinearLayout.LayoutParams(-1, 0, 1f));
        return body;
    }

    private void label(LinearLayout body, String s) {
        TextView t = text(s, 11, 0xB3FFFFFF);
        t.setLetterSpacing(0.14f);
        t.setPadding(px(8), px(body.getChildCount() == 0 ? 2 : 16), 0, px(6));
        body.addView(t);
    }

    private View row(LinearLayout body, String name, boolean chosen, final Runnable pick) {
        final LinearLayout r = new LinearLayout(this);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(px(14), px(9), px(14), px(9));
        r.setFocusable(true);
        r.setClickable(true);
        TextView n = text(name, 15, 0xFFFFFFFF);
        n.setSingleLine(true);
        n.setEllipsize(android.text.TextUtils.TruncateAt.END);
        r.addView(n, new LinearLayout.LayoutParams(0, -2, 1f));
        r.addView(text(chosen ? "✓" : "", 15, Ui.GREEN));
        r.setOnFocusChangeListener((v, f) -> r.setBackground(f ? Ui.select(r, px(12)) : new android.graphics.drawable.ColorDrawable(0)));
        r.setOnClickListener(v -> pick.run());
        body.addView(r);
        return r;
    }

    /** Audio, subtitles, picture, speed, timer: everything about how this is playing, in one sheet. */
    private void showSheet() {
        final CharSequence was = sheet != null && sheet.findFocus() instanceof LinearLayout
                ? ((TextView) ((LinearLayout) sheet.findFocus()).getChildAt(0)).getText() : null;
        if (sheet != null) root.removeView(sheet);
        channels = null;
        sheet = panel(true, "Options");
        if (was != null) sheet.setTranslationX(0f);
        LinearLayout body = listIn(sheet);
        View first = null, again = null;
        Tracks tracks = player.getCurrentTracks();
        // A live channel can be made a favourite from here, without going back to the list.
        if (now.live) {
            label(body, "CHANNEL");
            final boolean fav = IptvStore.favourite(this, now.key);
            row(body, fav ? "♥  Favourite" : "♡  Add to favourites", fav, () -> {
                boolean on = IptvStore.toggleFavourite(this, now.key);
                flash(now.title + (on ? " added to favourites" : " removed from favourites"));
                showSheet();
            });
        }

        for (final int type : new int[]{C.TRACK_TYPE_AUDIO, C.TRACK_TYPE_TEXT}) {
            boolean text = type == C.TRACK_TYPE_TEXT, any = false, anySelected = false;
            List<Object[]> found = new ArrayList<>();
            for (Tracks.Group g : tracks.getGroups()) {
                if (g.getType() != type) continue;
                for (int i = 0; i < g.length; i++) {
                    if (!g.isTrackSupported(i)) continue;
                    found.add(new Object[]{g, i});
                    if (g.isTrackSelected(i)) anySelected = true;
                }
            }
            if (found.isEmpty() && !text) continue;
            label(body, text ? "SUBTITLES" : "AUDIO");
            if (text) {
                final boolean off = !anySelected;
                View v = row(body, "Off", off, () -> {
                    player.setTrackSelectionParameters(player.getTrackSelectionParameters().buildUpon().setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true).build());
                    keepChoice(C.TRACK_TYPE_TEXT, "", -1);
                    subtitles.setText("");
                    main.postDelayed(this::showSheet, 250);
                });
                if (first == null) first = v;
                if (found.isEmpty()) {
                    TextView none = text("This stream carries no subtitles.", 12, 0x99FFFFFF);
                    none.setPadding(px(14), px(4), 0, 0);
                    body.addView(none);
                }
            }
            int n = 0;
            for (final Object[] f : found) {
                final Tracks.Group g = (Tracks.Group) f[0];
                final int i = (Integer) f[1];
                final int place = n;
                View v = row(body, trackName(g.getTrackFormat(i), ++n, text), g.isTrackSelected(i), () -> {
                    keepChoice(type, langOf(g.getTrackFormat(i)), place);
                    player.setTrackSelectionParameters(player.getTrackSelectionParameters().buildUpon().setTrackTypeDisabled(type, false)
                            .setOverrideForType(new TrackSelectionOverride(g.getMediaTrackGroup(), i)).build());
                    main.postDelayed(this::showSheet, 250);
                });
                if (first == null) first = v;
                any = true;
            }
            if (text && !found.isEmpty()) {
                final String[] sizes = {"Small", "Medium", "Large"};
                row(body, "Size   ·   " + sizes[subSize], false, () -> {
                    subSize = (subSize + 1) % 3;
                    subtitles.setTextSize(TypedValue.COMPLEX_UNIT_SP, new int[]{17, 22, 28}[subSize]);
                    showSheet();
                });
            }
        }
        // Sound: a few shapes of the stick's own equaliser, and a boost for quiet streams.
        label(body, "SOUND");
        for (int i = 0; i < SOUNDS.length; i++) {
            final int at = i;
            row(body, SOUNDS[i], sound == i, () -> {
                setSound(at);
                showSheet();
            });
        }
        label(body, "PICTURE");
        final String[] shapes = {"Fit the screen", "Fill the screen", "Stretch"};
        for (int i = 0; i < shapes.length; i++) {
            final int a = i;
            View v = row(body, shapes[i], aspect == i, () -> {
                aspect = a;
                fit();
                showSheet();
            });
            if (first == null) first = v;
        }
        if (!now.live) {
            label(body, "SPEED");
            final float[] speeds = {0.75f, 1f, 1.25f, 1.5f};
            for (final float s : speeds) {
                row(body, s == 1f ? "Normal" : s + "×", speed == s, () -> {
                    speed = s;
                    player.setPlaybackSpeed(s);
                    showSheet();
                });
            }
        }
        label(body, "TIMER");
        final int[] mins = {0, 30, 60, 90};
        int left = sleepAt == 0 ? 0 : (int) Math.max(1, (sleepAt - System.currentTimeMillis()) / 60000);
        for (final int m : mins) {
            row(body, m == 0 ? "Off" : "Stop in " + m + " minutes", m == 0 ? sleepAt == 0 && !stopAfter : left > m - 30 && left <= m && sleepAt > 0, () -> {
                sleepAt = m == 0 ? 0 : System.currentTimeMillis() + m * 60000L;
                if (m == 0) stopAfter = false;
                showSheet();
            });
        }
        if (!now.live) {
            row(body, index + 1 < queue.size() ? "Stop after this episode" : "Stop at the end", stopAfter, () -> {
                stopAfter = !stopAfter;
                showSheet();
            });
            if (index + 1 < queue.size()) {
                label(body, "EPISODES");
                row(body, "Next   ·   " + queue.get(index + 1).sub, false, () -> {
                    remember();
                    closePanels();
                    play(index + 1);
                });
                if (index > 0) row(body, "Previous   ·   " + queue.get(index - 1).sub, false, () -> {
                    remember();
                    closePanels();
                    play(index - 1);
                });
            }
            row(body, "Start from the beginning", false, () -> {
                player.seekTo(0);
                closePanels();
            });
        }
        // After a choice the sheet is rebuilt: focus returns to the same row.
        if (was != null) {
            for (int i = 0; i < body.getChildCount(); i++) {
                View v = body.getChildAt(i);
                if (v instanceof LinearLayout && ((TextView) ((LinearLayout) v).getChildAt(0)).getText().toString().split("   ")[0]
                        .equals(was.toString().split("   ")[0])) again = v;
            }
        }
        final View focus = again != null ? again : first;
        if (focus != null) focus.requestFocus();
    }

    private static final String[] SOUNDS = {"Normal", "Clear voices", "More bass", "Night: quiet and even", "Louder"};
    private int sound;
    private android.media.audiofx.Equalizer equalizer;
    private android.media.audiofx.LoudnessEnhancer louder;

    /**
     * Shapes the sound with the stick's own audio effects. Each choice sets the equaliser's bands (given here
     * as lift in decibels from the lowest band to the highest) and, where it helps, a loudness boost.
     */
    private void setSound(int which) {
        sound = which;
        try {
            int session = player.getAudioSessionId();
            if (equalizer == null) equalizer = new android.media.audiofx.Equalizer(0, session);
            if (louder == null) louder = new android.media.audiofx.LoudnessEnhancer(session);
            float[][] shapes = {{0, 0, 0, 0, 0}, {-2, 0, 3, 4, 2}, {5, 3, 0, 0, 0}, {-3, 0, 2, 2, -1}, {0, 0, 0, 0, 0}};
            int[] boost = {0, 300, 0, 600, 900};                      // hundredths of a decibel
            short bands = equalizer.getNumberOfBands();
            short[] range = equalizer.getBandLevelRange();
            for (short b = 0; b < bands; b++) {
                float lift = shapes[which][Math.min(4, Math.round(b * 4f / Math.max(1, bands - 1)))];
                equalizer.setBandLevel(b, (short) Math.max(range[0], Math.min(range[1], lift * 100)));
            }
            equalizer.setEnabled(which != 0 && which != 4);
            louder.setTargetGain(boost[which]);
            louder.setEnabled(boost[which] > 0);
        } catch (Throwable e) {
            Log.w(TAG, "sound effects not available: " + e);
            flash("This stick does not allow sound effects for this stream");
            sound = 0;
        }
    }

    private static String trackName(Format f, int n, boolean text) {
        String lang = f.language == null || f.language.equals("und") ? "" : new Locale(f.language).getDisplayLanguage(Locale.US);
        String label = f.label == null ? "" : f.label;
        String name = !label.isEmpty() ? label + (lang.isEmpty() || label.toLowerCase(Locale.US).contains(lang.toLowerCase(Locale.US)) ? "" : "   ·   " + lang)
                : !lang.isEmpty() ? lang : (text ? "Subtitles " : "Track ") + n;
        if (!text && f.channelCount > 0) name += "   ·   " + (f.channelCount >= 6 ? "surround" : f.channelCount == 2 ? "stereo" : f.channelCount + " ch");
        return name;
    }

    /** Live TV: the channels of this list over the left of the picture; OK tunes, without leaving the stream. */
    private void showChannels() {
        sheet = null;
        channels = panel(false, "Channels");
        LinearLayout body = listIn(channels);
        View here = null;
        for (int i = 0; i < queue.size(); i++) {
            final int at = i;
            Entry e = queue.get(i);
            View v = row(body, e.sub.replace("Channel ", "") + "    " + e.title, i == index, () -> {
                closePanels();
                if (at != index) play(at);
            });
            if (i == index) here = v;
        }
        final View focus = here;
        if (focus != null) focus.post(focus::requestFocus);
    }

    // ---- coming and going ------------------------------------------------------------------------------

    @Override
    protected void onPause() {
        super.onPause();
        remember();
        if (player != null) player.pause();
    }

    @Override
    protected void onStop() {
        super.onStop();
        // Leaving the player (Home, another app) ends it: nothing keeps streaming in the background.
        if (!isFinishing()) finish();
    }

    @Override
    protected void onDestroy() {
        UiAudit.detach(this);
        main.removeCallbacksAndMessages(null);
        wantFrame = -1;
        thumbs.execute(() -> {
            try {
                if (frames != null) frames.release();
            } catch (Throwable ignored) {
            }
            frames = null;
        });
        thumbs.shutdown();
        try {
            if (equalizer != null) equalizer.release();
            if (louder != null) louder.release();
        } catch (Throwable ignored) {
        }
        if (player != null) {
            player.removeListener(this);
            player.release();
            player = null;
        }
        super.onDestroy();
    }
}
