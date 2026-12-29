/*
 * Lock Clock - an always-on-display style clock for Android.
 * Copyright (C) 2026 Zohaib Baig
 *
 * This program is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, either version 3 of the
 * License, or (at your option) any later version. See the LICENSE file.
 */

package com.zohaib.lockclock;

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

/**
 * Sends play, pause, next and previous to a player, and checks that it listened.
 *
 * Most players (Spotify...) obey the session's transport controls. Apple Music ignores those when
 * they come from another app, so it gets headset-style media keys instead. If a player does nothing,
 * the next way is tried, and the one that worked is remembered until the app restarts.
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

    private final Handler handler;
    private Runnable check;

    PlayerButtons(Handler h) { handler = h; }

    void press(MediaController c, int button) {
        cancel();
        Integer way = WAY.get(c.getPackageName());
        attempt(c, button, way == null ? TRANSPORT : way, 1);
    }

    /** Forgets a pending check, so nothing is sent after the card is gone or another button was tapped. */
    void cancel() {
        if (check != null) handler.removeCallbacks(check);
        check = null;
    }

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
            long now = SystemClock.uptimeMillis();
            boolean down = c.dispatchMediaButtonEvent(new KeyEvent(now, now, KeyEvent.ACTION_DOWN, code, 0));
            boolean up = c.dispatchMediaButtonEvent(new KeyEvent(now, now, KeyEvent.ACTION_UP, code, 0));
            return down || up;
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
