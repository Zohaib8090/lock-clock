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
        String app = "", title = "", text = "";
        int progress, max;
        long when;
        /** Shows a running timer from this time (ms since epoch), counting up, or down to it. */
        long chrono;
        boolean countDown;
    }

    /**
     * Ongoing notifications worth showing: navigation, a ride, a timer, a running chat and so on.
     * Music (the player shows it), our own, and the silent "app is running" ones are left out.
     */
    private boolean liveWorthy(StatusBarNotification sbn) {
        if (sbn == null || !sbn.isOngoing() || sbn.getPackageName().equals(getPackageName())) return false;
        Notification n = sbn.getNotification();
        if (Notification.CATEGORY_TRANSPORT.equals(n.category)) return false;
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

    /** Up to two live notifications, newest first. Empty without notification access. */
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
                if (out.size() >= 2) break;
                if (!l.liveWorthy(sbn)) continue;
                Notification n = sbn.getNotification();
                Live it = new Live();
                CharSequence t = n.extras.getCharSequence(Notification.EXTRA_TITLE);
                CharSequence x = n.extras.getCharSequence(Notification.EXTRA_TEXT);
                it.title = t == null ? "" : t.toString().trim();
                it.text = x == null ? "" : x.toString().trim();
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
                it.max = n.extras.getInt(Notification.EXTRA_PROGRESS_MAX, 0);
                it.progress = n.extras.getInt(Notification.EXTRA_PROGRESS, 0);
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
