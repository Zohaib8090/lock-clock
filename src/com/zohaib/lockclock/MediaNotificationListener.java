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
import android.content.Intent;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

/**
 * Being an enabled notification listener is what lets the music card read the active media
 * sessions. It also tells the service when a new notification arrives, for the edge-glow effect.
 */
public class MediaNotificationListener extends NotificationListenerService {
    private long lastSent;

    @Override
    public void onNotificationPosted(StatusBarNotification sbn) {
        if (sbn == null || sbn.isOngoing() || sbn.getPackageName().equals(getPackageName())) return;
        Notification n = sbn.getNotification();
        if ((n.flags & Notification.FLAG_GROUP_SUMMARY) != 0) return;
        String cat = n.category;
        if (Notification.CATEGORY_TRANSPORT.equals(cat) || Notification.CATEGORY_PROGRESS.equals(cat)
                || Notification.CATEGORY_SERVICE.equals(cat) || Notification.CATEGORY_CALL.equals(cat)) return;
        long now = android.os.SystemClock.elapsedRealtime();
        if (now - lastSent < 4000) return; // one glow per burst of notifications
        lastSent = now;
        sendBroadcast(new Intent(ClockService.ACTION_NOTIF).setPackage(getPackageName()));
    }
}
