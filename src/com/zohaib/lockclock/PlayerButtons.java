/*
 * Lock Clock - an always-on-display style clock for Android.
 * Copyright (C) 2026 Zohaib Baig
 *
 * This program is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, either version 3 of the
 * License, or (at your option) any later version. See the LICENSE file.
 */

package com.zohaib.lockclock;

import android.content.Context;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.PlaybackState;
import android.os.Handler;
import android.os.SystemClock;
import android.view.KeyEvent;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Sends play, pause, next and previous to a player, and checks that it listened.
 *
 * Most players (Spotify...) obey the session's transport controls. Apple Music ignores those when
 * they come from another app, so it gets headset-style media keys instead. If a player does nothing,
 * the next way is tried, and the one that worked is remembered until the app restarts.
 *
 * Those players also ignore seeking and their own extra buttons (shuffle, repeat, favourite...) from
 * other apps. Seeking is then done with rewind and fast-forward keys, and an extra button is pressed
 * on the player's own notification. What cannot be done at all is remembered, so the card can stop
 * offering it, until the player app is updated.
 */
final class PlayerButtons {
    static final int PLAY = 0, PAUSE = 1, NEXT = 2, PREVIOUS = 3;

    private static final int TRANSPORT = 0, KEYS = 1, NOTIFICATION = 2, WAYS = 3;
    private static final String APPLE_MUSIC = "com.apple.android.music";
    private static final long CHECK_MS = 1200;

    /** The way each player listens to; players not in here use the transport controls. */
    private static final Map<String, Integer> WAY = new HashMap<>();
    /** Players whose way is only a guess so far, so an unanswered skip may be retried another way. */
    private static final Set<String> UNSURE = new HashSet<>();
    static {
        WAY.put(APPLE_MUSIC, KEYS);
        UNSURE.add(APPLE_MUSIC);
    }

    /** What is remembered as impossible for a player when it is not one of its extra buttons. */
    static final String SEEK = "seek3"; // new name: what older builds remembered is not trusted
    private static final String EXTRA = "extra:";
    private static final long STEP_GAP_MS = 60;
    /** How long to wait for a player to report its new position: a quick look, then two slower ones. */
    private static final long[] LOOKS_MS = {900, 2700, 5500};
    /** Which of those looks each player needed. */
    private static final Map<String, Integer> LOOK = new HashMap<>();
    private static final int MAX_STEPS = 60, MAX_ROUNDS = 6;
    /** How far one fast-forward / rewind key moves each player, in ms; 0 if it does nothing. */
    private static final Map<String, Long> AHEAD = new HashMap<>(), BACK = new HashMap<>();
    /** Players that ignored a normal seek, so the keys are used right away. */
    private static final Set<String> SEEK_BY_KEYS = new HashSet<>();

    private final Context context;
    private final Handler handler;
    private Runnable check;
    /** Where a seek in progress is heading, or -1. */
    private long seekTarget = -1;
    private String seekTrack = "";

    PlayerButtons(Context c, Handler h) {
        context = c;
        handler = h;
    }

    /**
     * Lets Apple Music see that this app is a notification listener, which its media library trusts.
     *
     * Media3 1.11 looks the calling app up before it checks that, and Android hides apps from each
     * other, so the look-up fails and everything from us is dropped (androidx/media issue 3507).
     * Android shows an app to the owner of a service it binds to, so a short bind to the player's own
     * public service is enough. Without BIND_AUTO_CREATE it starts nothing. Must run before the first
     * command: the player remembers its verdict for minutes.
     */
    void introduce(MediaController c) {
        if (!APPLE_MUSIC.equals(c.getPackageName())) return;
        try {
            for (String action : new String[]{"android.media.browse.MediaBrowserService", "androidx.media3.session.MediaSessionService"}) {
                android.content.Intent i = new android.content.Intent(action).setPackage(APPLE_MUSIC);
                android.content.pm.ResolveInfo r = context.getPackageManager().resolveService(i, 0);
                if (r == null) continue;
                i.setClassName(APPLE_MUSIC, r.serviceInfo.name);
                android.content.ServiceConnection bind = new android.content.ServiceConnection() {
                    @Override public void onServiceConnected(android.content.ComponentName n, android.os.IBinder b) {}
                    @Override public void onServiceDisconnected(android.content.ComponentName n) {}
                };
                boolean ok = context.bindService(i, bind, 0);
                context.unbindService(bind);
                log("introduced to " + r.serviceInfo.name + ": " + ok);
                return;
            }
            log("no service to be introduced to");
        } catch (RuntimeException e) { // refused: the other ways still work
            log("not introduced: " + e);
        }
    }

    /** False once this player is known to ignore the usual controls from other apps. */
    private static boolean obeysApps(String pkg) {
        Integer way = WAY.get(pkg);
        return way == null || way == TRANSPORT;
    }

    /** Where the bar should stay while a seek is still being carried out, or -1. */
    long seekTarget() { return seekTarget; }

    /**
     * Whether to offer a movable bar. A player that ignores other apps may not list seeking at all and
     * still take the fast-forward and rewind keys, so there it is offered until it is known not to work.
     */
    boolean canSeek(MediaController c) {
        String pkg = c.getPackageName();
        if (!listsSeek(c) && (obeysApps(pkg) || duration(c) <= 0)) return false;
        return debug() || !Prefs.noWay(context, pkg, SEEK);
    }

    private static boolean listsSeek(MediaController c) {
        PlaybackState s = c.getPlaybackState();
        return s != null && (s.getActions() & PlaybackState.ACTION_SEEK_TO) != 0;
    }

    /** Off unless switched on from a computer: adb shell setprop log.tag.LockClock DEBUG */
    static boolean debug() { return android.util.Log.isLoggable("LockClock", android.util.Log.DEBUG); }

    static void log(String s) { if (debug()) android.util.Log.d("LockClock", s); }

    /** What this player offers, for the log. No song names. */
    static String describe(MediaController c) {
        PlaybackState s = c.getPlaybackState();
        StringBuilder b = new StringBuilder(c.getPackageName());
        if (s != null) {
            b.append(" state=").append(s.getState()).append(" actions=0x").append(Long.toHexString(s.getActions()))
                    .append(" position=").append(position(c)).append(" extras=");
            for (PlaybackState.CustomAction a : s.getCustomActions()) b.append('[').append(a.getName()).append(']');
        }
        return b.append(" duration=").append(duration(c)).append(" notification=")
                .append(MediaNotificationListener.playerButtonNames(c)).toString();
    }

    boolean canPress(MediaController c, PlaybackState.CustomAction a) {
        return !Prefs.noWay(context, c.getPackageName(), EXTRA + a.getAction()) || MediaNotificationListener.hasExtraButton(c, a);
    }

    void press(MediaController c, int button) {
        cancel();
        Integer way = WAY.get(c.getPackageName());
        attempt(c, button, way == null ? TRANSPORT : way, 1);
    }

    /** Forgets a pending check, so nothing is sent after the card is gone or another button was tapped. */
    void cancel() {
        if (check != null) handler.removeCallbacks(check);
        check = null;
        seekTarget = -1;
    }

    private void later(long ms, Runnable r) {
        check = () -> { check = null; r.run(); };
        handler.postDelayed(check, ms);
    }

    // ---- The player's own extra buttons ----

    /** Presses one of the player's extra buttons. {@code noWay} runs if this player will not take it from us. */
    void pressExtra(MediaController c, PlaybackState.CustomAction a, Runnable noWay) {
        cancel();
        String pkg = c.getPackageName();
        if (debug()) log("extra \"" + a.getName() + "\" on " + describe(c));
        if (!obeysApps(pkg) && MediaNotificationListener.pressExtraButton(c, a)) {
            log("extra pressed on the notification");
            return;
        }
        String before = extrasState(c);
        c.getTransportControls().sendCustomAction(a, null);
        if (obeysApps(pkg)) return;
        later(2000, () -> {
            log("extra sent directly, player reacted: " + !before.equals(extrasState(c)));
            if (!before.equals(extrasState(c))) return;
            Prefs.setNoWay(context, pkg, EXTRA + a.getAction());
            noWay.run();
        });
    }

    /** What would change if an extra button did something: the buttons' looks, the track or the state. */
    private static String extrasState(MediaController c) {
        PlaybackState s = c.getPlaybackState();
        StringBuilder b = new StringBuilder(Snapshot.track(c));
        if (s != null) {
            b.append('|').append(s.getState());
            for (PlaybackState.CustomAction a : s.getCustomActions()) {
                b.append('|').append(a.getAction()).append(a.getName()).append(a.getIcon());
            }
        }
        return b.toString();
    }

    // ---- Seeking ----

    /** Moves the song to this position. {@code done} gets false if this player cannot be moved by us. */
    void seek(MediaController c, long target, Consumer<Boolean> done) {
        cancel();
        if (debug()) log("seek to " + target + " on " + describe(c));
        String pkg = c.getPackageName();
        if (obeysApps(pkg)) {
            c.getTransportControls().seekTo(target);
            return;
        }
        seekTarget = target;
        seekTrack = Snapshot.track(c);
        if (SEEK_BY_KEYS.contains(pkg) || !listsSeek(c)) {
            seekByKeys(c, 0, done);
            return;
        }
        long from = position(c);
        c.getTransportControls().seekTo(target);
        later(LOOKS_MS[1], () -> {
            long moved = position(c) - from - (playing(c) ? LOOKS_MS[1] : 0);
            log("direct seek moved it by " + moved);
            if (Math.abs(moved) > 2500) {
                finishSeek(done, true);
                return;
            }
            if (Math.abs(target - from) > 4000) SEEK_BY_KEYS.add(pkg); // a shorter move proves nothing
            seekByKeys(c, 0, done);
        });
    }

    private void finishSeek(Consumer<Boolean> done, boolean ok) {
        log("seek finished: " + ok);
        seekTarget = -1;
        done.accept(ok);
    }

    /**
     * Gets as close to the target as whole fast-forward and rewind steps allow. How far a step goes
     * is up to the player, so the first press of each key is measured.
     */
    private void seekByKeys(MediaController c, int round, Consumer<Boolean> done) {
        String pkg = c.getPackageName();
        long delta = seekTarget - position(c);
        Long ahead = AHEAD.get(pkg), back = BACK.get(pkg);
        if ((ahead != null && ahead == 0) || (back != null && back == 0)) { // it ignores these keys too
            log("keys do nothing: ahead=" + ahead + " back=" + back);
            Prefs.setNoWay(context, pkg, SEEK);
            AHEAD.remove(pkg);
            BACK.remove(pkg);
            finishSeek(done, false);
            return;
        }
        if (round >= MAX_ROUNDS || Math.abs(delta) < 2500 || !seekTrack.equals(Snapshot.track(c))) {
            finishSeek(done, true);
            return;
        }
        boolean forward = delta > 0;
        if ((forward ? ahead : back) == null) { // measure this key
            long left = duration(c) - position(c);
            if (forward && left > 0 && left < 35_000) { // an unknown step could run past the end of the song
                finishSeek(done, true);
                return;
            }
            long before = position(c), at = SystemClock.elapsedRealtime();
            boolean playing = playing(c);
            key(c, forward ? KeyEvent.KEYCODE_MEDIA_FAST_FORWARD : KeyEvent.KEYCODE_MEDIA_REWIND);
            measureStep(c, forward, before, at, playing, 0, round, done);
            return;
        }
        int[] n = steps(delta, ahead == null ? 0 : ahead, back == null ? 0 : back, position(c), duration(c));
        if (n[0] + n[1] == 0) { // as close as it gets
            finishSeek(done, true);
            return;
        }
        sendSteps(c, n[0], n[1], () -> later(LOOKS_MS[LOOK.getOrDefault(pkg, 0)], () -> seekByKeys(c, round + 1, done)));
    }

    /** Notes how far the key just sent moved the song. A slow player gets a second look before it counts as dead. */
    private void measureStep(MediaController c, boolean forward, long before, long at, boolean playing, int look,
                             int round, Consumer<Boolean> done) {
        later(at + LOOKS_MS[look] - SystemClock.elapsedRealtime(), () -> {
            long step = position(c) - before - (playing(c) && playing ? SystemClock.elapsedRealtime() - at : 0);
            if (!forward) step = -step;
            log((forward ? "fast-forward" : "rewind") + " key moved it by " + step + ", state " + describe(c));
            if (step <= 1000 && look + 1 < LOOKS_MS.length) {
                measureStep(c, forward, before, at, playing, look + 1, round, done);
                return;
            }
            if (step > 1000) LOOK.put(c.getPackageName(), look);
            if (Math.abs(position(c) - seekTarget) < 2500) { // there already: the direct seek was only slow
                SEEK_BY_KEYS.remove(c.getPackageName());
                finishSeek(done, true);
                return;
            }
            // Rewinding close to the start is cut short, so that says nothing about a full step
            boolean cut = !forward && step > 1000 && position(c) < 2000;
            if (!cut) (forward ? AHEAD : BACK).put(c.getPackageName(), step > 1000 ? Math.round(step / 1000.0) * 1000 : 0L);
            seekByKeys(c, round + 1, done);
        });
    }

    /** How many fast-forward and rewind presses land nearest, without running past the end of the song. */
    private static int[] steps(long delta, long ahead, long back, long pos, long duration) {
        int[] best = {0, 0};
        long bestOff = Math.abs(delta) - 1000; // must be a clear gain
        for (int a = 0; a <= (ahead > 0 ? MAX_STEPS : 0); a++) {
            if (a > 0 && duration > 0 && pos + a * ahead > duration - 2000) break;
            for (int b = 0; b <= (back > 0 ? MAX_STEPS - a : 0); b++) {
                if (a > 0 && b * back > ahead + back) break; // more would only undo a forward step
                long off = Math.abs(delta - a * ahead + b * back);
                if (off < bestOff || (off == bestOff && a + b < best[0] + best[1])) {
                    bestOff = off;
                    best = new int[]{a, b};
                }
            }
        }
        return best;
    }

    private void sendSteps(MediaController c, int ahead, int back, Runnable then) {
        if (ahead + back == 0) {
            then.run();
            return;
        }
        key(c, ahead > 0 ? KeyEvent.KEYCODE_MEDIA_FAST_FORWARD : KeyEvent.KEYCODE_MEDIA_REWIND);
        later(STEP_GAP_MS, () -> sendSteps(c, ahead > 0 ? ahead - 1 : 0, ahead > 0 ? back : back - 1, then));
    }

    private static boolean key(MediaController c, int code) {
        long now = SystemClock.uptimeMillis();
        boolean down = c.dispatchMediaButtonEvent(new KeyEvent(now, now, KeyEvent.ACTION_DOWN, code, 0));
        boolean up = c.dispatchMediaButtonEvent(new KeyEvent(now, now, KeyEvent.ACTION_UP, code, 0));
        return down || up;
    }

    private static long position(MediaController c) {
        return Snapshot.position(c.getPlaybackState(), SystemClock.elapsedRealtime());
    }

    private static boolean playing(MediaController c) {
        PlaybackState s = c.getPlaybackState();
        return s != null && s.getState() == PlaybackState.STATE_PLAYING;
    }

    private static long duration(MediaController c) {
        MediaMetadata m = c.getMetadata();
        return m == null ? 0 : m.getLong(MediaMetadata.METADATA_KEY_DURATION);
    }

    // ---- Play, pause and skip ----

    private void attempt(MediaController c, int button, int way, int tries) {
        String pkg = c.getPackageName();
        Snapshot before = new Snapshot(c);
        if (!send(c, button, way)) { // this way does not exist for this player
            if (tries < WAYS) attempt(c, button, (way + 1) % WAYS, tries + 1);
            return;
        }
        check = () -> {
            check = null;
            if (before.answered(c, button)) {
                WAY.put(pkg, way);
                UNSURE.remove(pkg);
                return;
            }
            // Repeating play or pause is harmless. A skip that is only slow would skip twice, so it
            // is repeated only while it is not known what this player listens to.
            boolean skip = button == NEXT || button == PREVIOUS;
            if (tries < WAYS && (!skip || UNSURE.contains(pkg))) {
                UNSURE.add(pkg);
                attempt(c, button, (way + 1) % WAYS, tries + 1);
            }
        };
        handler.postDelayed(check, CHECK_MS);
    }

    private static boolean send(MediaController c, int button, int way) {
        if (way == NOTIFICATION) return MediaNotificationListener.pressMediaButton(c, button);
        if (way == KEYS) {
            int code = button == PLAY ? KeyEvent.KEYCODE_MEDIA_PLAY : button == PAUSE ? KeyEvent.KEYCODE_MEDIA_PAUSE
                    : button == NEXT ? KeyEvent.KEYCODE_MEDIA_NEXT : KeyEvent.KEYCODE_MEDIA_PREVIOUS;
            return key(c, code);
        }
        MediaController.TransportControls t = c.getTransportControls();
        if (button == PLAY) t.play();
        else if (button == PAUSE) t.pause();
        else if (button == NEXT) t.skipToNext();
        else t.skipToPrevious();
        return true;
    }

    /** What the player was doing just before a tap, to tell whether it reacted. */
    private static final class Snapshot {
        final long at = SystemClock.elapsedRealtime();
        final long position, queueItem;
        final int state;
        final String track;

        Snapshot(MediaController c) {
            PlaybackState s = c.getPlaybackState();
            state = s == null ? PlaybackState.STATE_NONE : s.getState();
            position = position(s, at);
            queueItem = s == null ? -1 : s.getActiveQueueItemId();
            track = track(c);
        }

        boolean answered(MediaController c, int button) {
            PlaybackState s = c.getPlaybackState();
            int now = s == null ? PlaybackState.STATE_NONE : s.getState();
            if (button == PLAY) return active(now);
            if (button == PAUSE) return !active(now);
            if (now != state || !track.equals(track(c)) || (s != null && s.getActiveQueueItemId() != queueItem)) return true;
            // Same track: "previous" may just have gone back to its start
            long t = SystemClock.elapsedRealtime();
            long expected = position + (state == PlaybackState.STATE_PLAYING ? t - at : 0);
            return Math.abs(position(s, t) - expected) > 1000 || (button == PREVIOUS && position < 2000);
        }

        private static boolean active(int state) {
            return state == PlaybackState.STATE_PLAYING || state == PlaybackState.STATE_BUFFERING
                    || state == PlaybackState.STATE_CONNECTING;
        }

        private static long position(PlaybackState s, long now) {
            if (s == null) return 0;
            if (s.getState() != PlaybackState.STATE_PLAYING) return s.getPosition();
            return s.getPosition() + (long) ((now - s.getLastPositionUpdateTime()) * s.getPlaybackSpeed());
        }

        private static String track(MediaController c) {
            MediaMetadata m = c.getMetadata();
            return m == null ? "" : m.getString(MediaMetadata.METADATA_KEY_MEDIA_ID) + "|"
                    + Objects.toString(m.getText(MediaMetadata.METADATA_KEY_TITLE)) + "|"
                    + Objects.toString(m.getText(MediaMetadata.METADATA_KEY_ARTIST));
        }
    }
}
