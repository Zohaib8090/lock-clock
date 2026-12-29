/*
 * Lock Clock - an always-on-display style clock for Android.
 * Copyright (C) 2026 Zohaib Baig
 *
 * This program is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, either version 3 of the
 * License, or (at your option) any later version. See the LICENSE file.
 */

package com.zohaib.lockclock;

import android.animation.ArgbEvaluator;
import android.animation.ValueAnimator;
import android.content.ComponentName;
import android.content.Context;
import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.PorterDuff;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * Now-playing card for whatever app is playing. One compact row holds the transport buttons and
 * the player's own extra buttons (Spotify: shuffle, repeat, like, DJ ...). Which pieces show is
 * chosen in the music card settings. Hidden when nothing is playing.
 */
public class MusicCard extends LinearLayout {
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final ImageView art;
    private final TextView title, subtitle, elapsed, total;
    private final ScrubBar bar;
    private final LinearLayout timesRow, leftBox, rightBox, top, controls, mini;
    private final ImageButton miniPrev, miniPlay, miniNext;
    private boolean expanded;
    private final ImageButton prev, play, next;
    private final FlowLayout overflow;
    private String extrasKey = "";
    private MediaController controller;
    private final PlayerButtons buttons;
    private boolean running;
    private long duration;
    private boolean lastPlaying;
    private Runnable onPlayChange;
    private int accent = Ui.ACCENT;
    private Bitmap lastArt;
    private ValueAnimator accentAnim;

    private final MediaController.Callback callback = new MediaController.Callback() {
        @Override public void onPlaybackStateChanged(PlaybackState s) { render(); }
        @Override public void onMetadataChanged(MediaMetadata m) { render(); }
        @Override public void onSessionDestroyed() { controller = null; render(); }
    };

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            if (!running) return;
            if (controller == null) attach();
            updateProgress();
            handler.postDelayed(this, 1000);
        }
    };

    public MusicCard(Context c) {
        super(c);
        buttons = new PlayerButtons(c.getApplicationContext(), handler);
        setOrientation(VERTICAL);
        setBackground(Ui.shape(c, Ui.SURFACE, 28, Ui.LINE));
        setPadding(Ui.dp(c, 14), Ui.dp(c, 12), Ui.dp(c, 14), Ui.dp(c, 10));
        setClickable(true); // taps on the card must not dismiss the clock
        setVisibility(GONE);

        // Title row
        top = Ui.row(c);
        art = new ImageView(c);
        art.setScaleType(ImageView.ScaleType.CENTER_CROP);
        art.setClipToOutline(true);
        art.setOutlineProvider(new android.view.ViewOutlineProvider() {
            @Override public void getOutline(View v, android.graphics.Outline o) {
                o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), Ui.dp(c, 14));
            }
        });
        top.addView(art, new LayoutParams(Ui.dp(c, 52), Ui.dp(c, 52)));
        LinearLayout texts = new LinearLayout(c);
        texts.setOrientation(VERTICAL);
        title = Ui.text(c, "", 16, Ui.TEXT, true);
        title.setSingleLine();
        title.setEllipsize(android.text.TextUtils.TruncateAt.MARQUEE); // long names scroll
        title.setMarqueeRepeatLimit(-1);
        title.setSelected(true);
        subtitle = Ui.text(c, "", 12, Ui.MUTED, false);
        subtitle.setSingleLine();
        subtitle.setEllipsize(android.text.TextUtils.TruncateAt.MARQUEE);
        subtitle.setMarqueeRepeatLimit(-1);
        subtitle.setSelected(true);
        texts.addView(title);
        texts.addView(subtitle);
        LayoutParams tp = new LayoutParams(0, -2, 1f);
        tp.leftMargin = Prefs.flag(c, Prefs.M_ART) ? Ui.dp(c, 12) : 0;
        top.addView(texts, tp);
        // Mini player: previous / play / next beside the title, for the collapsed pill
        mini = Ui.row(c);
        miniPrev = button(c, R.drawable.ic_prev, 34, Color.TRANSPARENT, Ui.TEXT);
        miniPlay = button(c, R.drawable.ic_play, 42, Ui.ACCENT, Ui.INK);
        miniNext = button(c, R.drawable.ic_next, 34, Color.TRANSPARENT, Ui.TEXT);
        miniPrev.setContentDescription("Previous track");
        miniNext.setContentDescription("Next track");
        LayoutParams mpl = new LayoutParams(Ui.dp(c, 42), Ui.dp(c, 42));
        mpl.leftMargin = mpl.rightMargin = Ui.dp(c, 2);
        mini.addView(miniPrev);
        mini.addView(miniPlay, mpl);
        mini.addView(miniNext);
        top.addView(mini);
        addView(top, new LayoutParams(-1, -2));

        // Scrub bar with the times under it
        bar = new ScrubBar(c);
        addView(bar, Ui.lp(-1, Ui.dp(c, 26), Ui.dp(c, 4)));
        timesRow = Ui.row(c);
        timesRow.setPadding(Ui.dp(c, 10), 0, Ui.dp(c, 10), 0);
        elapsed = Ui.text(c, "0:00", 11, Ui.MUTED, false);
        total = Ui.text(c, "0:00", 11, Ui.MUTED, false);
        timesRow.addView(elapsed, new LayoutParams(0, -2, 1f));
        timesRow.addView(total);
        addView(timesRow, new LayoutParams(-1, -2));
        bar.setOnScrub((f, commit) -> {
            if (duration <= 0) return;
            elapsed.setText(fmt((long) (duration * f)));
            if (commit && controller != null) {
                buttons.seek(controller, (long) (duration * f), ok -> {
                    if (!ok) notAllowed("move the song");
                    render();
                });
            }
        });

        // One control row: [player buttons] prev play next [player buttons]
        controls = Ui.row(c);
        controls.setGravity(Gravity.CENTER);
        leftBox = Ui.row(c);
        rightBox = Ui.row(c);
        prev = button(c, R.drawable.ic_prev, 40, Color.TRANSPARENT, Ui.TEXT);
        play = button(c, R.drawable.ic_play, 52, Ui.ACCENT, Ui.INK);
        next = button(c, R.drawable.ic_next, 40, Color.TRANSPARENT, Ui.TEXT);
        prev.setContentDescription("Previous track");
        next.setContentDescription("Next track");
        prev.setOnClickListener(v -> { if (controller != null) buttons.press(controller, PlayerButtons.PREVIOUS); });
        next.setOnClickListener(v -> { if (controller != null) buttons.press(controller, PlayerButtons.NEXT); });
        play.setOnClickListener(v -> {
            if (controller == null) return;
            PlaybackState s = controller.getPlaybackState();
            if (s != null && s.getState() == PlaybackState.STATE_PLAYING) buttons.press(controller, PlayerButtons.PAUSE);
            else buttons.press(controller, PlayerButtons.PLAY);
        });
        controls.addView(leftBox);
        controls.addView(prev);
        LayoutParams mid = new LayoutParams(Ui.dp(c, 52), Ui.dp(c, 52));
        mid.leftMargin = mid.rightMargin = Ui.dp(c, 6);
        controls.addView(play, mid);
        controls.addView(next);
        controls.addView(rightBox);
        addView(controls, Ui.lp(-1, -2, Ui.dp(c, 2)));

        overflow = new FlowLayout(c, Ui.dp(c, 6), true);
        addView(overflow, Ui.lp(-1, -2, Ui.dp(c, 6)));

        // Pieces the user turned off in the music card settings
        bar.setWavy(Prefs.flag(c, Prefs.M_WAVE));
        art.setVisibility(Prefs.flag(c, Prefs.M_ART) ? VISIBLE : GONE);
        miniPrev.setOnClickListener(v -> prev.performClick());
        miniPlay.setOnClickListener(v -> play.performClick());
        miniNext.setOnClickListener(v -> next.performClick());
        expanded = Prefs.playerBig(c);
        applyLayoutState();
        // Tap the card to open or close it (unless "always full" is chosen)
        setOnClickListener(v -> { if (!Prefs.playerBig(getContext())) setExpanded(!expanded); });
    }

    /** Which pieces show: the mini pill, or the full card minus whatever the settings turned off. */
    private void applyLayoutState() {
        Context c = getContext();
        boolean showBar = Prefs.flag(c, Prefs.M_BAR), skip = Prefs.flag(c, Prefs.M_SKIP);
        mini.setVisibility(expanded ? GONE : VISIBLE);
        miniPrev.setVisibility(skip ? VISIBLE : GONE);
        miniNext.setVisibility(skip ? VISIBLE : GONE);
        bar.setVisibility(expanded && showBar ? VISIBLE : GONE);
        timesRow.setVisibility(expanded && showBar && Prefs.flag(c, Prefs.M_TIMES) ? VISIBLE : GONE);
        controls.setVisibility(expanded ? VISIBLE : GONE);
        overflow.setVisibility(expanded && overflow.getChildCount() > 0 ? VISIBLE : GONE);
        prev.setVisibility(skip ? VISIBLE : GONE);
        next.setVisibility(skip ? VISIBLE : GONE);
    }

    void setExpanded(boolean e) {
        if (e == expanded) return;
        expanded = e;
        android.transition.TransitionManager.beginDelayedTransition((android.view.ViewGroup) getRootView());
        applyLayoutState();
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        if (ev.getAction() == MotionEvent.ACTION_DOWN) bar.showDot(); // touching the player reveals the dot
        return super.dispatchTouchEvent(ev);
    }

    private ImageButton button(Context c, int icon, int sizeDp, int bg, int tint) {
        ImageButton b = new ImageButton(c);
        b.setImageResource(icon);
        b.setColorFilter(tint, PorterDuff.Mode.SRC_IN);
        b.setBackground(Ui.shape(c, bg, sizeDp / 2f, 0));
        b.setLayoutParams(new LayoutParams(Ui.dp(c, sizeDp), Ui.dp(c, sizeDp)));
        return b;
    }

    boolean isPlaying() { return lastPlaying; }

    void setOnPlayChange(Runnable r) { onPlayChange = r; }

    void start() {
        running = true;
        attach();
        handler.post(tick);
    }

    void stop() {
        running = false;
        handler.removeCallbacks(tick);
        buttons.cancel();
        if (controller != null) controller.unregisterCallback(callback);
        controller = null;
    }

    private void attach() {
        try {
            MediaSessionManager sm = getContext().getSystemService(MediaSessionManager.class);
            List<MediaController> list = sm.getActiveSessions(
                    new ComponentName(getContext(), MediaNotificationListener.class));
            MediaController pick = null;
            for (MediaController mc : list) {
                PlaybackState s = mc.getPlaybackState();
                if (s != null && s.getState() == PlaybackState.STATE_PLAYING) { pick = mc; break; }
                if (pick == null) pick = mc;
            }
            if (pick != null && (controller == null || !controller.getSessionToken().equals(pick.getSessionToken()))) {
                if (controller != null) controller.unregisterCallback(callback);
                controller = pick;
                controller.registerCallback(callback, handler);
                extrasKey = "";
            }
        } catch (SecurityException e) {
            controller = null; // notification access not granted yet
        }
        render();
    }

    private void render() {
        if (controller == null || controller.getMetadata() == null) {
            setVisibility(GONE);
            return;
        }
        setVisibility(VISIBLE);
        MediaMetadata m = controller.getMetadata();
        CharSequence t = m.getText(MediaMetadata.METADATA_KEY_TITLE);
        CharSequence a = m.getText(MediaMetadata.METADATA_KEY_ARTIST);
        title.setText(t != null ? t : "Playing");
        String app = "";
        try {
            app = getContext().getPackageManager().getApplicationLabel(
                    getContext().getPackageManager().getApplicationInfo(controller.getPackageName(), 0)).toString();
        } catch (Exception ignored) {}
        subtitle.setText((a != null ? a : "Unknown artist") + (app.isEmpty() ? "" : " · " + app));
        Bitmap bmp = m.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART);
        if (bmp == null) bmp = m.getBitmap(MediaMetadata.METADATA_KEY_ART);
        if (bmp != null) {
            art.clearColorFilter();
            art.setScaleType(ImageView.ScaleType.CENTER_CROP);
            art.setImageBitmap(bmp);
        } else {
            art.setImageResource(R.drawable.ic_music);
            art.setScaleType(ImageView.ScaleType.CENTER);
            art.setColorFilter(Ui.ACCENT, PorterDuff.Mode.SRC_IN);
            art.setBackground(Ui.shape(getContext(), 0xFF16202D, 14, 0));
        }
        if (Prefs.flag(getContext(), Prefs.M_COLOR)) {
            if (bmp != lastArt) { // recompute only when the artwork changed
                lastArt = bmp;
                animateAccent(bmp != null ? dominant(bmp) : Ui.ACCENT);
            }
        } else if (accent != Ui.ACCENT) {
            lastArt = null;
            animateAccent(Ui.ACCENT);
        }
        PlaybackState s = controller.getPlaybackState();
        boolean playing = s != null && s.getState() == PlaybackState.STATE_PLAYING;
        bar.setPlaying(playing);
        if (playing != lastPlaying) {
            lastPlaying = playing;
            if (onPlayChange != null) onPlayChange.run();
        }
        play.setImageResource(playing ? R.drawable.ic_pause : R.drawable.ic_play);
        miniPlay.setImageResource(playing ? R.drawable.ic_pause : R.drawable.ic_play);
        play.setContentDescription(playing ? "Pause" : "Play");
        bar.setSeekable(s != null && (s.getActions() & PlaybackState.ACTION_SEEK_TO) != 0 && buttons.canSeek(controller));
        rebuildExtras(s);
        updateProgress();
    }

    /** Puts the player's custom buttons beside the transport buttons, skipping the ones turned off. */
    private void rebuildExtras(PlaybackState s) {
        List<PlaybackState.CustomAction> acts = s == null
                ? java.util.Collections.<PlaybackState.CustomAction>emptyList() : s.getCustomActions();
        StringBuilder key = new StringBuilder();
        for (PlaybackState.CustomAction a : acts) key.append(a.getAction()).append('|').append(a.getIcon()).append(',');
        if (key.toString().equals(extrasKey)) return;
        extrasKey = key.toString();
        leftBox.removeAllViews();
        rightBox.removeAllViews();
        overflow.removeAllViews();
        Context c = getContext();
        String pkg = controller.getPackageName();
        Resources res = null;
        try { res = c.getPackageManager().getResourcesForApplication(pkg); } catch (Exception ignored) {}

        List<PlaybackState.CustomAction> shown = new ArrayList<>();
        for (PlaybackState.CustomAction a : acts) {
            Prefs.noteAction(c, pkg, a.getAction(), String.valueOf(a.getName()));
            if (!Prefs.actionHidden(c, pkg, a.getAction()) && buttons.canPress(controller, a)) shown.add(a);
        }
        // Up to three on each side of the transport buttons; any more go on a second line.
        int onSides = Math.min(shown.size(), 6);
        int leftCount = onSides / 2;
        for (int i = 0; i < shown.size(); i++) {
            View v = extraButton(c, res, shown.get(i), i >= onSides);
            if (i >= onSides) overflow.addView(v);
            else if (i < leftCount) leftBox.addView(v);
            else rightBox.addView(v);
        }
        applyLayoutState();
    }

    private View extraButton(Context c, Resources res, final PlaybackState.CustomAction a, boolean big) {
        Drawable icon = null;
        if (res != null) {
            try { icon = res.getDrawable(a.getIcon(), null); } catch (Exception ignored) {}
        }
        View v;
        if (icon != null) {
            ImageButton b = new ImageButton(c);
            b.setImageDrawable(icon);
            b.setColorFilter(Ui.TEXT, PorterDuff.Mode.SRC_IN);
            b.setBackground(Ui.shape(c, 0xFF1C1F24, 20, 0));
            int p = Ui.dp(c, 9);
            b.setPadding(p, p, p, p);
            b.setScaleType(ImageView.ScaleType.FIT_CENTER);
            LayoutParams lp = new LayoutParams(Ui.dp(c, 38), Ui.dp(c, 38));
            lp.leftMargin = lp.rightMargin = Ui.dp(c, 2);
            b.setLayoutParams(lp);
            v = b;
        } else {
            v = Ui.chip(c, String.valueOf(a.getName()), false);
        }
        v.setContentDescription(a.getName());
        v.setOnClickListener(x -> {
            if (controller == null) return;
            buttons.pressExtra(controller, a, () -> {
                notAllowed("use " + a.getName());
                extrasKey = ""; // rebuild the row without it
                render();
            });
        });
        return v;
    }

    /** Says why a control just disappeared from the card. */
    private void notAllowed(String what) {
        String app = "This player";
        try {
            app = getContext().getPackageManager().getApplicationLabel(
                    getContext().getPackageManager().getApplicationInfo(controller.getPackageName(), 0)).toString();
        } catch (Exception ignored) {}
        android.widget.Toast.makeText(getContext(), app + " doesn't let other apps " + what, android.widget.Toast.LENGTH_LONG).show();
    }

    private static int blend(int a, int b, float t) {
        return Color.rgb(Math.round(Color.red(a) * t + Color.red(b) * (1 - t)),
                Math.round(Color.green(a) * t + Color.green(b) * (1 - t)),
                Math.round(Color.blue(a) * t + Color.blue(b) * (1 - t)));
    }

    /** The most colourful hue in the artwork, nudged so it stays readable on the dark card. */
    private static int dominant(Bitmap src) {
        try {
            Bitmap soft = src.getConfig() == Bitmap.Config.HARDWARE ? src.copy(Bitmap.Config.ARGB_8888, false) : src;
            Bitmap b = Bitmap.createScaledBitmap(soft, 24, 24, true);
            float[] hsv = new float[3];
            double[] w = new double[12], r = new double[12], g = new double[12], bl = new double[12];
            for (int y = 0; y < 24; y++) {
                for (int x = 0; x < 24; x++) {
                    int px = b.getPixel(x, y);
                    Color.colorToHSV(px, hsv);
                    if (hsv[1] < 0.15f || hsv[2] < 0.2f) continue; // grey / near black says nothing about the art's colour
                    int bin = ((int) (hsv[0] / 30f)) % 12;
                    double weight = hsv[1] * hsv[2];
                    w[bin] += weight;
                    r[bin] += Color.red(px) * weight;
                    g[bin] += Color.green(px) * weight;
                    bl[bin] += Color.blue(px) * weight;
                }
            }
            int best = 0;
            for (int i = 1; i < 12; i++) if (w[i] > w[best]) best = i;
            if (w[best] < 0.5) return Ui.ACCENT; // black and white artwork
            int avg = Color.rgb((int) (r[best] / w[best]), (int) (g[best] / w[best]), (int) (bl[best] / w[best]));
            Color.colorToHSV(avg, hsv);
            hsv[1] = Math.max(0.45f, Math.min(0.9f, hsv[1]));
            hsv[2] = Math.max(0.75f, hsv[2]);
            return Color.HSVToColor(hsv);
        } catch (RuntimeException e) {
            return Ui.ACCENT;
        }
    }

    private void animateAccent(int target) {
        if (accentAnim != null) accentAnim.cancel();
        accentAnim = ValueAnimator.ofObject(new ArgbEvaluator(), accent, target);
        accentAnim.setDuration(700);
        accentAnim.addUpdateListener(a -> applyAccent((Integer) a.getAnimatedValue()));
        accentAnim.start();
    }

    /** Tints the play button, bar and card background with one colour. */
    private void applyAccent(int col) {
        accent = col;
        Context c = getContext();
        bar.setAccent(col);
        double lum = (0.299 * Color.red(col) + 0.587 * Color.green(col) + 0.114 * Color.blue(col)) / 255.0;
        int ink = lum > 0.55 ? 0xFF10131A : 0xFFFFFFFF;
        play.setBackground(Ui.shape(c, col, 26, 0));
        play.setColorFilter(ink, PorterDuff.Mode.SRC_IN);
        miniPlay.setBackground(Ui.shape(c, col, 21, 0));
        miniPlay.setColorFilter(ink, PorterDuff.Mode.SRC_IN);
        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{blend(col, Ui.SURFACE, 0.30f), Ui.SURFACE});
        bg.setCornerRadius(Ui.dp(c, 28));
        bg.setStroke(Ui.dp(c, 1), blend(col, Ui.LINE, 0.30f));
        setBackground(bg);
    }

    private void updateProgress() {
        if (controller == null || controller.getMetadata() == null) return;
        duration = controller.getMetadata().getLong(MediaMetadata.METADATA_KEY_DURATION);
        PlaybackState s = controller.getPlaybackState();
        long pos = 0;
        if (s != null) {
            pos = s.getPosition();
            if (s.getState() == PlaybackState.STATE_PLAYING) {
                pos += (long) ((SystemClock.elapsedRealtime() - s.getLastPositionUpdateTime()) * s.getPlaybackSpeed());
            }
        }
        if (buttons.seekTarget() >= 0) pos = buttons.seekTarget(); // still on its way there
        if (duration > 0) pos = Math.min(pos, duration);
        bar.setProgress(duration > 0 ? pos / (float) duration : 0f);
        elapsed.setText(fmt(pos));
        total.setText(duration > 0 ? fmt(duration) : "");
    }

    private static String fmt(long ms) {
        long s = Math.max(0, ms / 1000);
        return (s / 60) + ":" + (s % 60 < 10 ? "0" : "") + (s % 60);
    }
}
