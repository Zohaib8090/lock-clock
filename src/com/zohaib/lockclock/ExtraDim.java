/*
 * Lock Clock - an always-on-display style clock for Android.
 * Copyright (C) 2026 Zohaib Baig
 *
 * This program is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, either version 3 of the
 * License, or (at your option) any later version. See the LICENSE file.
 */

package com.zohaib.lockclock;

import android.content.ContentResolver;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.provider.Settings;
import android.util.Log;

/**
 * Drives Android's Extra Dim (reduce_bright_colors) while the clock is showing and puts the
 * user's own values back afterwards. Needs WRITE_SECURE_SETTINGS, which can only be granted
 * over adb: pm grant com.zohaib.lockclock android.permission.WRITE_SECURE_SETTINGS
 */
final class ExtraDim {
    private static final String ACTIVE = "reduce_bright_colors_activated";
    private static final String LEVEL = "reduce_bright_colors_level";
    /** The one-time grant, shown in the app with a copy button. */
    static final String ADB_GRANT = "adb shell pm grant com.zohaib.lockclock android.permission.WRITE_SECURE_SETTINGS";

    private ExtraDim() {}

    static boolean canWrite(Context c) {
        return c.checkSelfPermission("android.permission.WRITE_SECURE_SETTINGS")
                == PackageManager.PERMISSION_GRANTED;
    }

    static void apply(Context c, int level) {
        if (!canWrite(c)) { Log.w("LockClock", "ExtraDim: no WRITE_SECURE_SETTINGS"); return; }
        try {
            ContentResolver r = c.getContentResolver();
            SharedPreferences p = Prefs.p(c);
            if (!p.getBoolean("dimApplied", false)) {
                // Apps cannot read these hidden settings, so assume Extra Dim was off at its
                // default strength and put it back to that afterwards.
                p.edit().putBoolean("dimApplied", true)
                        .putInt("prevActive", 0)
                        .putInt("prevLevel", 100)
                        .apply();
            }
            boolean a = Settings.Secure.putInt(r, LEVEL, level);
            boolean b = Settings.Secure.putInt(r, ACTIVE, 1);
            Log.w("LockClock", "ExtraDim apply level=" + level + " ok=" + a + "/" + b);
        } catch (RuntimeException e) {
            Log.w("LockClock", "ExtraDim apply failed", e);
        }
    }

    static void restore(Context c) {
        SharedPreferences p = Prefs.p(c);
        if (!p.getBoolean("dimApplied", false) || !canWrite(c)) return;
        try {
            ContentResolver r = c.getContentResolver();
            Settings.Secure.putInt(r, LEVEL, p.getInt("prevLevel", 100));
            Settings.Secure.putInt(r, ACTIVE, p.getInt("prevActive", 0));
            p.edit().putBoolean("dimApplied", false).apply();
        } catch (RuntimeException ignored) {
        }
    }
}
