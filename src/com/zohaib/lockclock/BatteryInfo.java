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
import android.content.Intent;
import android.content.IntentFilter;
import android.os.BatteryManager;
import android.provider.Settings;

/**
 * A snapshot of the battery and charger. Samsung's battery broadcast carries extras that tell the
 * charger type apart (hv_charger, online, charge_type); those are what One UI's own label uses,
 * so they are used here instead of guessing from current and voltage.
 */
final class BatteryInfo {
    boolean plugged;
    boolean wireless;
    int percent;
    /** True for a high-voltage (fast) charger, as reported by the phone. */
    boolean highVoltage;
    /** Samsung's cable code; 38 is what a 25 W USB-PD charger shows on this phone. */
    int online;
    int chargeType;
    /** The charge limit when Protect battery is on (for example 80), else 100. */
    int limit = 100;
    /** Milliseconds until the limit (or full), or -1 when the system cannot tell. */
    long remainingMs = -1;

    static BatteryInfo read(Context c) {
        BatteryInfo b = new BatteryInfo();
        Intent i = c.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        if (i == null) return b;
        int plug = i.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0);
        b.plugged = plug != 0;
        b.wireless = (plug & BatteryManager.BATTERY_PLUGGED_WIRELESS) != 0;
        int level = i.getIntExtra(BatteryManager.EXTRA_LEVEL, 0);
        int scale = Math.max(1, i.getIntExtra(BatteryManager.EXTRA_SCALE, 100));
        b.percent = level * 100 / scale;
        b.highVoltage = i.getBooleanExtra("hv_charger", false);
        b.online = i.getIntExtra("online", 0);
        b.chargeType = i.getIntExtra("charge_type", 0);
        if (b.plugged) {
            b.remainingMs = c.getSystemService(BatteryManager.class).computeChargeTimeRemaining();
            try { // Samsung's Protect battery: charging stops at the threshold (80 by default)
                android.content.ContentResolver r = c.getContentResolver();
                if (Settings.Global.getInt(r, "protect_battery", 0) == 1) {
                    b.limit = Settings.Global.getInt(r, "battery_protection_threshold", 80);
                }
            } catch (RuntimeException ignored) {
            }
        }
        return b;
    }

    /**
     * One UI's wording for the charger. Calibrated on one charger (a 25 W adapter reports
     * hv_charger=true, online=38 and One UI says "Super fast charging"); other chargers are
     * a best guess from the same flags.
     */
    String speedLabel() {
        if (wireless) return "Wireless charging";
        if (highVoltage) return online >= 30 ? "Super fast charging" : "Fast charging";
        return "Charging";
    }

    /** "37 m until 80%", "1 h 5 m until full", or a short status. */
    String timeLabel() {
        if (percent >= 100) return "Fully charged";
        if (limit < 100 && percent >= limit) return "Charging paused at " + limit + "%";
        if (remainingMs <= 0) return null;
        long min = Math.max(1, Math.round(remainingMs / 60000.0));
        String t = min >= 60 ? (min / 60) + " h " + (min % 60) + " m" : min + " m";
        return t + " until " + (limit < 100 ? limit + "%" : "full");
    }
}
