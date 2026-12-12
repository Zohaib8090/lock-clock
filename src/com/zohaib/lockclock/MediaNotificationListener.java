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
        if (relevant(sbn)) sendBroadcast(new Intent(ACTION_CHANGED).setPackage(getPackageName()));
    }

    @Override
    public void onNotificationPosted(StatusBarNotification sbn) {
        if (!relevant(sbn)) return;
        sendBroadcast(new Intent(ACTION_CHANGED).setPackage(getPackageName()));
        long now = android.os.SystemClock.elapsedRealtime();
        if (now - lastSent < 4000) return; // one glow per burst of notifications
        lastSent = now;
        sendBroadcast(new Intent(ClockService.ACTION_NOTIF).setPackage(getPackageName()));
    }
}
