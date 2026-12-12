/*
 * Lock Clock - an always-on-display style clock for Android.
 * Copyright (C) 2026 Zohaib Baig
 *
 * This program is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, either version 3 of the
 * License, or (at your option) any later version. See the LICENSE file.
 */

package com.zohaib.lockclock;

import android.content.ContentUris;
import android.content.Context;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.provider.CalendarContract;

import java.text.DateFormat;
import java.util.Calendar;
import java.util.Date;

/** Finds the next timed calendar event in the coming 24 hours, as text like "Meeting at 14:00". */
final class NextEvent {
    private NextEvent() {}

    static boolean allowed(Context c) {
        return c.checkSelfPermission(android.Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED;
    }

    /** Runs on the calling thread (a quick local query); null if there is none or no permission. */
    static String find(Context c) {
        if (!Prefs.calEvent(c) || !allowed(c)) return null;
        long now = System.currentTimeMillis();
        Uri.Builder b = CalendarContract.Instances.CONTENT_URI.buildUpon();
        ContentUris.appendId(b, now);
        ContentUris.appendId(b, now + 24L * 3600 * 1000);
        String[] cols = {CalendarContract.Instances.TITLE, CalendarContract.Instances.BEGIN,
                CalendarContract.Instances.ALL_DAY, CalendarContract.Instances.SELF_ATTENDEE_STATUS};
        try (Cursor q = c.getContentResolver().query(b.build(), cols, null, null, CalendarContract.Instances.BEGIN + " ASC")) {
            while (q != null && q.moveToNext()) {
                long begin = q.getLong(1);
                if (q.getInt(2) != 0 || begin < now) continue; // all-day or already started
                if (q.getInt(3) == CalendarContract.Attendees.ATTENDEE_STATUS_DECLINED) continue;
                String title = q.getString(0);
                if (title == null || title.trim().isEmpty()) title = "Event";
                Calendar today = Calendar.getInstance(), start = Calendar.getInstance();
                start.setTimeInMillis(begin);
                String time = DateFormat.getTimeInstance(DateFormat.SHORT).format(new Date(begin));
                boolean tomorrow = start.get(Calendar.DAY_OF_YEAR) != today.get(Calendar.DAY_OF_YEAR);
                return title.trim() + (tomorrow ? " tomorrow at " : " at ") + time;
            }
        } catch (RuntimeException ignored) {
        }
        return null;
    }
}
