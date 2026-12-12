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
        long when;
        /** Shows a running timer from this time (ms since epoch), counting up, or down to it. */
        long chrono;
        boolean countDown;
        /** A running timer: when it rings (ms since epoch) and its full length; 0 if not known. */
        long timerEnd, timerTotal;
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
    private static void samsungTimer(Live it, Notification n) {
        String t = samsungText(n.extras, "android.ongoingActivityNoti.secondaryInfo");
        java.util.regex.Matcher m = RING.matcher(t);
        if (!m.matches()) return;
        long total = 0;
        java.util.regex.Matcher p = PART.matcher(m.group(1));
        while (p.find()) {
            long v = Long.parseLong(p.group(1));
            char u = Character.toLowerCase(p.group(2).charAt(0));
            total += v * (u == 'h' ? 3600_000L : u == 'm' ? 60_000L : 1000L);
        }
        if (total <= 0) return;
        int hh = Integer.parseInt(m.group(2)), mm = Integer.parseInt(m.group(3));
        if (m.group(4) != null) hh = hh % 12 + (m.group(4).equalsIgnoreCase("pm") ? 12 : 0);
        long now = System.currentTimeMillis();
        long end = n.when > 0 ? n.when + total : 0;
        java.util.Calendar c = java.util.Calendar.getInstance();
        if (end > 0) {
            c.setTimeInMillis(end);
            if (c.get(java.util.Calendar.HOUR_OF_DAY) != hh || c.get(java.util.Calendar.MINUTE) != mm) end = 0; // paused or restarted: use the ring time instead
        }
        if (end == 0) {
            c.setTimeInMillis(now);
            c.set(java.util.Calendar.HOUR_OF_DAY, hh);
            c.set(java.util.Calendar.MINUTE, mm);
            c.set(java.util.Calendar.SECOND, 0);
            c.set(java.util.Calendar.MILLISECOND, 0);
            end = c.getTimeInMillis();
            if (end < now - 60_000) end += 24L * 3600_000;
        }
        if (end <= now) return; // already rang
        it.timerEnd = end;
        it.timerTotal = Math.max(total, end - now);
        it.chrono = end;
        it.countDown = true;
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
                if (samsungLive(n)) samsungTimer(it, n);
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
}
