/*
 * Lock Clock - an always-on-display style clock for Android.
 * Copyright (C) 2026 Zohaib Baig
 *
 * This program is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, either version 3 of the
 * License, or (at your option) any later version. See the LICENSE file.
 */

package com.zohaib.lockclock;

import android.app.AlarmManager;
import android.content.Context;

import java.util.Calendar;
import java.util.Locale;

/** The phone's next alarm as "07:30", or "Mon 07:30" when it is not within the next day. */
final class NextAlarm {
    private NextAlarm() {}

    static String find(Context c) {
        if (!Prefs.alarm(c)) return null;
        AlarmManager.AlarmClockInfo a = c.getSystemService(AlarmManager.class).getNextAlarmClock();
        if (a == null) return null;
        long when = a.getTriggerTime();
        if (when < System.currentTimeMillis()) return null;
        Calendar t = Calendar.getInstance();
        t.setTimeInMillis(when);
        int h = t.get(Calendar.HOUR_OF_DAY), m = t.get(Calendar.MINUTE);
        String time;
        if (Prefs.h24(c)) {
            time = String.format(Locale.getDefault(), "%02d:%02d", h, m);
        } else {
            time = String.format(Locale.getDefault(), "%d:%02d %s", h % 12 == 0 ? 12 : h % 12, m, h < 12 ? "AM" : "PM");
        }
        if (when - System.currentTimeMillis() < 24L * 3600_000) return time;
        return t.getDisplayName(Calendar.DAY_OF_WEEK, Calendar.SHORT, Locale.getDefault()) + " " + time;
    }
}
