/*
 * Lock Clock - an always-on-display style clock for Android.
 * Copyright (C) 2026 Zohaib Baig
 *
 * This program is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, either version 3 of the
 * License, or (at your option) any later version. See the LICENSE file.
 */

package com.zohaib.lockclock;

import android.app.Notification;
import android.content.Context;
import android.content.Intent;
import android.graphics.drawable.Drawable;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Being an enabled notification listener is what lets the music card read the active media
 * sessions. It also tells the service when a new notification arrives, for the edge-glow effect,
 * and lists the apps with notifications waiting, for the icon row under the clock.
 */
public class MediaNotificationListener extends NotificationListenerService {
    /** Sent to the clock when the set of unread notifications changed. */
    static final String ACTION_CHANGED = "com.zohaib.lockclock.NOTIFS_CHANGED";
    private static final int MAX_ICONS = 6;
    private static volatile MediaNotificationListener instance;
    private long lastSent;

    /** Notifications worth showing (or glowing for): not ongoing, not our own, not a summary or call/progress. */
    private boolean relevant(StatusBarNotification sbn) {
        if (sbn == null || sbn.isOngoing() || sbn.getPackageName().equals(getPackageName())) return false;
        Notification n = sbn.getNotification();
        if ((n.flags & Notification.FLAG_GROUP_SUMMARY) != 0) return false;
        String cat = n.category;
        return !(Notification.CATEGORY_TRANSPORT.equals(cat) || Notification.CATEGORY_PROGRESS.equals(cat)
                || Notification.CATEGORY_SERVICE.equals(cat) || Notification.CATEGORY_CALL.equals(cat));
    }

    /** One ongoing notification, for the live card. */
    static final class Live {
        Drawable icon;
        String key = "", app = "", title = "", text = "";
        int progress, max;
        /** Busy with no known percentage: the bar should just keep moving. */
        boolean indeterminate;
        long when;
        /** Shows a running timer from this time (ms since epoch), counting up, or down to it. */
        long chrono;
        boolean countDown;
        /** A running timer: when it rings (ms since epoch) and its full length; 0 if not known. */
        long timerEnd, timerTotal;
        /** A paused timer: frozen, with this much time left (ms). */
        boolean timerPaused;
        long timerLeft;
        /** The notification's own buttons (Hang up, Mute...). Reply-with-text buttons are left out. */
        List<Action> actions = new ArrayList<>();
    }

    static final class Action {
        String title;
        android.app.PendingIntent intent;
    }

    /**
     * Ongoing notifications worth showing: navigation, a ride, a timer, a running chat and so on.
     * Music (the player shows it), our own, and the silent "app is running" ones are left out.
     */
    /** A notification that keeps changing: a running timer, a progress bar, navigation, a call, a stopwatch. */
    private static boolean updatesLive(Notification n) {
        android.os.Bundle x = n.extras;
        if (x.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER) && n.when > 0) return true;
        if (x.getInt(Notification.EXTRA_PROGRESS_MAX, 0) > 0 || x.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE)) return true;
        if (x.getBoolean("android.requestPromotedOngoing")) return true; // Android 16 live updates
        if (samsungLive(n)) return true;
        String tpl = x.getString(Notification.EXTRA_TEMPLATE);
        if (tpl != null && tpl.endsWith("CallStyle")) return true;
        String cat = n.category;
        return "navigation".equals(cat) || "progress".equals(cat) || "stopwatch".equals(cat) || Notification.CATEGORY_CALL.equals(cat);
    }

    /**
     * One UI's own "ongoing activity" notifications (Samsung Clock timer and stopwatch, and the like,
     * which One UI shows as live items in the Now Bar). They carry no chronometer, progress or
     * category; the only sign is Samsung's own "android.ongoingActivityNoti.*" extras.
     */
    private static boolean samsungLive(Notification n) {
        String ch = n.getChannelId();
        // An upcoming alarm ("alarm at 12:00") belongs with the notification icons, not here.
        if (Notification.CATEGORY_ALARM.equals(n.category) || (ch != null && ch.toLowerCase().contains("alarm"))) return false;
        // Only items that run a clock of their own (timer, stopwatch) count.
        for (String k : n.extras.keySet()) if (k.startsWith("android.ongoingActivityNoti.chronometer")) return true;
        return false;
    }

    private static final java.util.regex.Pattern RING = java.util.regex.Pattern.compile("^(.*?)\\s*/\\s*(\\d{1,2}):(\\d{2})\\s*([AaPp][Mm])?\\s*$");
    private static final java.util.regex.Pattern PART = java.util.regex.Pattern.compile("(\\d+)\\s*(h|hr|hrs|hour|hours|m|min|mins|minute|minutes|s|sec|secs|second|seconds)\\b", java.util.regex.Pattern.CASE_INSENSITIVE);

    /**
     * Samsung Clock's timer says "1 m / 06:37": its full length, then the time it rings. From those
     * (and the time the notification was posted, which is when the timer started) work out when it
     * rings and how long it is, so the card can count down and fill a progress bar.
     */
    /** Per timer notification: when it rings, its length, and (while paused) the time left. */
    private static final java.util.Map<String, long[]> TIMERS = new java.util.HashMap<>();

    private static boolean resumeAction(Notification n) {
        if (n.actions == null) return false;
        boolean resume = false;
        for (Notification.Action a : n.actions) {
            if (a.title == null) continue;
            String t = a.title.toString().toLowerCase();
            if (t.contains("pause") || t.contains("stop")) return false;
            if (t.contains("resume") || t.contains("start") || t.contains("continue") || t.contains("play")) resume = true;
        }
        return resume;
    }

    private static void samsungTimer(Live it, Notification n, StatusBarNotification sbn) {
        String t = samsungText(n.extras, "android.ongoingActivityNoti.secondaryInfo");
        java.util.regex.Matcher m = RING.matcher(t);
        boolean parsed = m.matches();
        long[] cache = TIMERS.get(sbn.getKey()); // {end, total, left while paused or -1}
        long total = 0;
        if (parsed) {
            java.util.regex.Matcher p = PART.matcher(m.group(1));
            while (p.find()) {
                long v = Long.parseLong(p.group(1));
                char u = Character.toLowerCase(p.group(2).charAt(0));
                total += v * (u == 'h' ? 3600_000L : u == 'm' ? 60_000L : 1000L);
            }
        }
        if (total <= 0 && cache != null) total = cache[1];
        if (total <= 0) return;
        long now = System.currentTimeMillis();
        long posted = sbn.getPostTime();
        boolean paused = resumeAction(n);
        if (paused) {
            long left;
            if (cache != null && cache[2] >= 0) left = cache[2];            // already frozen: stays frozen
            else if (cache != null) left = Math.max(0, cache[0] - posted);  // frozen at the time of the pause
            else left = Math.max(0, ringEnd(parsed ? m : null, n, total, now) - posted);
            TIMERS.put(sbn.getKey(), new long[]{0, total, left});
            it.timerPaused = true;
            it.timerLeft = Math.min(left, total);
            it.timerTotal = total;
            return;
        }
        long end = 0;
        if (cache != null && cache[2] >= 0) {                                // just resumed: it rings "left" from now
            long cand = posted + cache[2];
            if (!parsed || sameMinute(cand, m)) end = cand;
        }
        if (end == 0) end = ringEnd(parsed ? m : null, n, total, now);
        if (end == 0 && cache != null && cache[0] > 0) end = cache[0];
        if (end <= now) { TIMERS.remove(sbn.getKey()); return; }             // already rang
        TIMERS.put(sbn.getKey(), new long[]{end, total, -1});
        it.timerEnd = end;
        it.timerTotal = Math.max(total, end - now);
        it.chrono = end;
        it.countDown = true;
    }

    private static boolean sameMinute(long ms, java.util.regex.Matcher m) {
        int[] hm = ringHm(m);
        java.util.Calendar c = java.util.Calendar.getInstance();
        c.setTimeInMillis(ms);
        return c.get(java.util.Calendar.HOUR_OF_DAY) == hm[0] && c.get(java.util.Calendar.MINUTE) == hm[1];
    }

    private static int[] ringHm(java.util.regex.Matcher m) {
        int hh = Integer.parseInt(m.group(2)), mm = Integer.parseInt(m.group(3));
        if (m.group(4) != null) hh = hh % 12 + (m.group(4).equalsIgnoreCase("pm") ? 12 : 0);
        return new int[]{hh, mm};
    }

    /** When it rings: post time plus its length if that agrees with the ring time shown, else the ring time itself. */
    private static long ringEnd(java.util.regex.Matcher m, Notification n, long total, long now) {
        long end = n.when > 0 ? n.when + total : 0;
        if (m == null) return end;
        if (end > 0 && sameMinute(end, m)) return end;
        int[] hm = ringHm(m);
        java.util.Calendar c = java.util.Calendar.getInstance();
        c.setTimeInMillis(now);
        c.set(java.util.Calendar.HOUR_OF_DAY, hm[0]);
        c.set(java.util.Calendar.MINUTE, hm[1]);
        c.set(java.util.Calendar.SECOND, 0);
        c.set(java.util.Calendar.MILLISECOND, 0);
        long e = c.getTimeInMillis();
        return e < now - 60_000 ? e + 24L * 3600_000 : e;
    }

    private static String samsungText(android.os.Bundle x, String... keys) {
        for (String k : keys) {
            CharSequence v = x.getCharSequence(k);
            if (v != null && v.toString().trim().length() > 0) return v.toString().trim();
        }
        return "";
    }

    /** Apps that currently have an ongoing notification, as {package, label}, for the hide list. */
    static List<String[]> ongoingApps(Context c) {
        List<String[]> out = new ArrayList<>();
        MediaNotificationListener l = instance;
        if (l == null) return out;
        try {
            StatusBarNotification[] all = l.getActiveNotifications();
            Set<String> seen = new HashSet<>();
            android.content.pm.PackageManager pm = c.getPackageManager();
            if (all != null) for (StatusBarNotification sbn : all) {
                if (!sbn.isOngoing() || sbn.getPackageName().equals(c.getPackageName()) || !seen.add(sbn.getPackageName())) continue;
                String label = sbn.getPackageName();
                try { label = pm.getApplicationLabel(pm.getApplicationInfo(sbn.getPackageName(), 0)).toString(); } catch (Exception ignored) {}
                out.add(new String[]{sbn.getPackageName(), label});
            }
        } catch (RuntimeException ignored) {
        }
        return out;
    }

    private boolean liveWorthy(StatusBarNotification sbn) {
        if (sbn == null || !sbn.isOngoing() || sbn.getPackageName().equals(getPackageName())) return false;
        Notification n = sbn.getNotification();
        if (Notification.CATEGORY_TRANSPORT.equals(n.category)) return false;
        if (!updatesLive(n) || Prefs.liveHidden(this, sbn.getPackageName())) return false; // static ones stay out
        // Anything with a media session (music, and apps like Maps or a ride app that register one)
        // already shows in the player; listing it again here would put it twice on the screen.
        String tpl = n.extras.getString(Notification.EXTRA_TEMPLATE);
        if (n.extras.containsKey(Notification.EXTRA_MEDIA_SESSION) || (tpl != null && tpl.endsWith("MediaStyle"))) return false;
        try {
            RankingMap rm = getCurrentRanking();
            Ranking r = new Ranking();
            if (rm != null && rm.getRanking(sbn.getKey(), r) && r.getImportance() <= android.app.NotificationManager.IMPORTANCE_MIN) return false;
        } catch (RuntimeException ignored) {
        }
        return true;
    }

    /** Live notifications, newest first. Empty without notification access. */
    static List<Live> live(Context c) {
        List<Live> out = new ArrayList<>();
        MediaNotificationListener l = instance;
        if (l == null) return out;
        try {
            StatusBarNotification[] all = l.getActiveNotifications();
            if (all == null) return out;
            java.util.Arrays.sort(all, (a, b) -> Long.compare(b.getPostTime(), a.getPostTime()));
            android.content.pm.PackageManager pm = c.getPackageManager();
            for (StatusBarNotification sbn : all) {
                if (out.size() >= 8) break;
                if (!l.liveWorthy(sbn)) continue;
                Notification n = sbn.getNotification();
                Live it = new Live();
                it.key = sbn.getKey();
                CharSequence t = n.extras.getCharSequence(Notification.EXTRA_TITLE);
                CharSequence x = n.extras.getCharSequence(Notification.EXTRA_TEXT);
                it.title = t == null ? "" : t.toString().trim();
                it.text = x == null ? "" : x.toString().trim();
                if (samsungLive(n)) { // Samsung Clock and others keep their text in Samsung's own extras
                    if (it.title.isEmpty()) it.title = samsungText(n.extras, "android.ongoingActivityNoti.primaryInfo", "android.ongoingActivityNoti.nowbarPrimaryInfo");
                    if (it.text.isEmpty()) it.text = samsungText(n.extras, "android.ongoingActivityNoti.secondaryInfo", "android.ongoingActivityNoti.nowbarSecondaryInfo");
                }
                if (it.title.isEmpty() && it.text.isEmpty()) continue;
                try {
                    it.app = pm.getApplicationLabel(pm.getApplicationInfo(sbn.getPackageName(), 0)).toString();
                } catch (Exception e) {
                    it.app = sbn.getPackageName();
                }
                if (n.extras.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER) && n.when > 0) {
                    it.chrono = n.when;
                    it.countDown = n.extras.getBoolean(Notification.EXTRA_CHRONOMETER_COUNT_DOWN);
                }
                if (n.actions != null) {
                    for (Notification.Action a : n.actions) {
                        if (it.actions.size() >= 3 || a.actionIntent == null || a.title == null) continue;
                        android.app.RemoteInput[] ri = a.getRemoteInputs();
                        if (ri != null && ri.length > 0) continue; // needs typed text: not from here
                        Action act = new Action();
                        act.title = a.title.toString();
                        act.intent = a.actionIntent;
                        it.actions.add(act);
                    }
                }
                it.max = n.extras.getInt(Notification.EXTRA_PROGRESS_MAX, 0);
                it.progress = n.extras.getInt(Notification.EXTRA_PROGRESS, 0);
                it.indeterminate = n.extras.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE);
                if (samsungLive(n)) samsungTimer(it, n, sbn);
                android.graphics.drawable.Icon ic = n.getSmallIcon();
                Drawable d = ic == null ? null : ic.loadDrawable(c);
                it.icon = d == null ? null : d.mutate();
                out.add(it);
            }
        } catch (RuntimeException ignored) {
        }
        return out;
    }

    /** Small icons of the apps with notifications waiting, one per app, newest first. Empty without access. */
    static List<Drawable> icons(Context c) {
        List<Drawable> out = new ArrayList<>();
        MediaNotificationListener l = instance;
        if (l == null) return out;
        try {
            StatusBarNotification[] all = l.getActiveNotifications();
            if (all == null) return out;
            java.util.Arrays.sort(all, (a, b) -> Long.compare(b.getPostTime(), a.getPostTime()));
            Set<String> seen = new HashSet<>();
            for (StatusBarNotification sbn : all) {
                if (out.size() >= MAX_ICONS) break;
                if (!l.relevant(sbn) || !seen.add(sbn.getPackageName())) continue;
                android.graphics.drawable.Icon ic = sbn.getNotification().getSmallIcon();
                Drawable d = ic == null ? null : ic.loadDrawable(c);
                if (d != null) out.add(d.mutate());
            }
        } catch (RuntimeException ignored) {
        }
        return out;
    }

    @Override
    public void onListenerConnected() { instance = this; }

    @Override
    public void onListenerDisconnected() { if (instance == this) instance = null; }

    @Override
    public void onNotificationRemoved(StatusBarNotification sbn) {
        if (relevant(sbn) || liveWorthy(sbn)) sendBroadcast(new Intent(ACTION_CHANGED).setPackage(getPackageName()));
    }

    @Override
    public void onNotificationPosted(StatusBarNotification sbn) {
        if (liveWorthy(sbn)) { // progress and route updates arrive often: no glow, just refresh the card
            sendBroadcast(new Intent(ACTION_CHANGED).setPackage(getPackageName()));
            return;
        }
        if (!relevant(sbn)) return;
        sendBroadcast(new Intent(ACTION_CHANGED).setPackage(getPackageName()));
        long now = android.os.SystemClock.elapsedRealtime();
        if (now - lastSent < 4000) return; // one glow per burst of notifications
        lastSent = now;
        sendBroadcast(new Intent(ClockService.ACTION_NOTIF).setPackage(getPackageName()));
    }

    /**
     * Presses a button on the player's own media notification, as if it was tapped in the shade.
     * False if the player has no such notification or button.
     */
    static boolean pressMediaButton(android.media.session.MediaController c, int button) {
        MediaNotificationListener l = instance;
        if (l == null) return false;
        try {
            for (StatusBarNotification sbn : l.getActiveNotifications()) {
                Notification n = sbn.getNotification();
                if (!playerNotification(sbn, c)) continue;
                Notification.Action a = mediaAction(n, button);
                if (a == null || a.actionIntent == null) continue;
                a.actionIntent.send();
                return true;
            }
        } catch (RuntimeException | android.app.PendingIntent.CanceledException ignored) {}
        return false;
    }

    /** Is this extra player button (shuffle, repeat...) also on the player's own notification? */
    static boolean hasExtraButton(android.media.session.MediaController c, android.media.session.PlaybackState.CustomAction a) {
        return extraButton(c, a) != null;
    }

    /** Presses an extra player button on the player's own notification. False if it is not there. */
    static boolean pressExtraButton(android.media.session.MediaController c, android.media.session.PlaybackState.CustomAction a) {
        Notification.Action n = extraButton(c, a);
        if (n == null) return false;
        try {
            n.actionIntent.send();
            return true;
        } catch (android.app.PendingIntent.CanceledException e) {
            return false;
        }
    }

    /** The notification button with the same icon or the same name as this player button. */
    private static Notification.Action extraButton(android.media.session.MediaController c, android.media.session.PlaybackState.CustomAction a) {
        MediaNotificationListener l = instance;
        if (l == null) return null;
        try {
            for (StatusBarNotification sbn : l.getActiveNotifications()) {
                Notification n = sbn.getNotification();
                if (!playerNotification(sbn, c)) continue;
                String name = String.valueOf(a.getName()).trim();
                for (Notification.Action b : n.actions) {
                    if (b.actionIntent != null && b.title != null && b.title.toString().trim().equalsIgnoreCase(name)) return b;
                }
                for (Notification.Action b : n.actions) {
                    android.graphics.drawable.Icon i = b.getIcon();
                    if (b.actionIntent != null && a.getIcon() != 0 && i != null
                            && i.getType() == android.graphics.drawable.Icon.TYPE_RESOURCE && i.getResId() == a.getIcon()) return b;
                }
            }
        } catch (RuntimeException ignored) {}
        return null;
    }

    /** The buttons on the player's own notification, for the log. */
    static String playerButtonNames(android.media.session.MediaController c) {
        MediaNotificationListener l = instance;
        StringBuilder b = new StringBuilder();
        if (l == null) return "no access";
        try {
            for (StatusBarNotification sbn : l.getActiveNotifications()) {
                if (!sbn.getPackageName().equals(c.getPackageName())) continue;
                b.append(playerNotification(sbn, c) ? "(player)" : "(other)");
                if (sbn.getNotification().actions == null) continue;
                for (Notification.Action a : sbn.getNotification().actions) b.append('[').append(a.title).append(']');
            }
        } catch (RuntimeException e) {
            b.append(e.getClass().getSimpleName());
        }
        return b.toString();
    }

    private static boolean playerNotification(StatusBarNotification sbn, android.media.session.MediaController c) {
        Notification n = sbn.getNotification();
        return sbn.getPackageName().equals(c.getPackageName()) && n.actions != null
                && c.getSessionToken().equals(n.extras.getParcelable(Notification.EXTRA_MEDIA_SESSION));
    }

    /** Finds a media button by its name, or else by the usual order: previous, play/pause, next. */
    private static Notification.Action mediaAction(Notification n, int button) {
        String want = button == PlayerButtons.PLAY ? "play" : button == PlayerButtons.PAUSE ? "pause"
                : button == PlayerButtons.NEXT ? "next" : "previous";
        for (Notification.Action a : n.actions) {
            if (a.title != null && a.title.toString().toLowerCase(java.util.Locale.ROOT).contains(want)) return a;
        }
        int[] compact = n.extras.getIntArray(Notification.EXTRA_COMPACT_ACTIONS);
        if (compact == null || compact.length != 3) return null;
        int i = compact[button == PlayerButtons.PREVIOUS ? 0 : button == PlayerButtons.NEXT ? 2 : 1];
        return i >= 0 && i < n.actions.length ? n.actions[i] : null;
    }
}
