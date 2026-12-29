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
import android.content.SharedPreferences;

final class Prefs {
    static final String ENABLED = "enabled";
    static final String STYLE = "style2"; // style list gained "Lock screen" at index 0
    static final String TIMEOUT = "timeout";
    static final String BRIGHTNESS = "brightness";
    static final String EXTRA_DIM = "extraDim";
    static final String DIM_LEVEL = "dimLevel";
    static final String H24 = "h24";
    static final String SECONDS = "seconds";
    static final String COLOR_MAIN = "colorMain";
    static final String COLOR_ACCENT = "colorAccent";
    static final String COLOR_TEXT = "colorText";
    static final String HAND_H = "handH";
    static final String HAND_M = "handM";
    static final String HAND_S = "handS";
    static final String ZONES = "worldZones";
    static final String UPDATE_AUTO = "updateAuto";
    static final String UPDATE_CHECKED = "updateChecked";
    static final String UPDATE_TAG = "updateTag";
    static final String UPDATE_SKIP = "updateSkip";
    static final String SIZE = "clockSize";
    static final String POS_X = "clockX";
    static final String POS_Y = "clockY";
    static final String MUSIC = "music";
    static final String POCKET = "pocket";
    static final String HOLD = "hold";
    static final String HOLD_AMOUNT = "holdAmount";
    static final String FX_CHARGE = "fxCharge";
    static final String FX_CALL = "fxCall";
    static final String FX_NOTIF = "fxNotif";
    static final String CHARGE_INFO = "chargeInfo";
    static final String SHOW_MODE = "showMode";
    static final String SCHED_START = "schedStart";
    static final String SCHED_END = "schedEnd";
    static final String SCHED_CHARGING = "schedCharging";
    static final String MUSIC_KEEP = "musicKeep";
    static final String CAPSULE = "capsuleSwap";
    static final String CAPSULE_BIG = "capsuleBig";
    static final String TOUCH_BRIGHT = "touchBright";
    static final String PLAYER_BIG = "playerBig";
    static final String M_ART = "mArt";
    static final String M_COLOR = "mColor";
    static final String M_WAVE = "mWave";
    static final String M_BAR = "mBar";
    static final String M_TIMES = "mTimes";
    static final String M_SKIP = "mSkip";
    static final String NOTIF_ICONS = "notifIcons";
    static final String LIVE_NOTIFS = "liveNotifs";
    static final String CAL_EVENT = "calEvent";
    static final String WEATHER = "weather";
    static final String WEATHER_CITY = "weatherCity";
    static final String WEATHER_F = "weatherF";
    static final String WEATHER_LOC = "weatherLoc";
    static final String TOUCH_LOCK = "touchLock";
    static final String ALARM = "alarm";
    static final String LIFT = "lift";
    static final String AUTO_DIM = "autoDim";
    static final String AUTO_DIM_AMOUNT = "autoDimAmount";
    static final String DOUBLE_TAP = "doubleTap";
    static final String W_LAT = "wLat";
    static final String W_LON = "wLon";
    static final String W_FOR = "wFor";
    static final String W_TEMP = "wTemp";
    static final String W_CODE = "wCode";
    static final String W_AT = "wAt";
    private static final String HIDDEN = "musicHidden";
    private static final String LIVE_HIDDEN = "liveHidden";
    private static final String SEEN = "musicSeen";

    private Prefs() {}

    static SharedPreferences p(Context c) {
        return c.getSharedPreferences("lockclock", Context.MODE_PRIVATE);
    }

    static boolean enabled(Context c) { return p(c).getBoolean(ENABLED, false); }
    static int style(Context c) { return p(c).getInt(STYLE, 0); }
    /** Seconds the clock keeps the screen awake before the system timeout takes over; 0 = always. */
    static int timeout(Context c) { return p(c).getInt(TIMEOUT, 15); }
    /** Window brightness in percent (0 = panel minimum). */
    static int brightness(Context c) { return p(c).getInt(BRIGHTNESS, 3); }
    static boolean extraDim(Context c) { return p(c).getBoolean(EXTRA_DIM, true); }
    static int dimLevel(Context c) { return p(c).getInt(DIM_LEVEL, 80); }
    /** Clock colour, accent colour (seconds, pills, highlights) and date/label colour; 0 = the style's own. */
    static int colorMain(Context c) { return p(c).getInt(COLOR_MAIN, 0); }
    static int colorAccent(Context c) { return p(c).getInt(COLOR_ACCENT, 0); }
    static int colorText(Context c) { return p(c).getInt(COLOR_TEXT, 0); }
    static int handH(Context c) { return p(c).getInt(HAND_H, 0); }
    static int handM(Context c) { return p(c).getInt(HAND_M, 0); }
    static int handS(Context c) { return p(c).getInt(HAND_S, 0); }
    /** Up to three time zone ids for the world-clock styles; an empty one is off. */
    static String[] zones(Context c) {
        String[] z = (p(c).getString(ZONES, "UTC,Australia/Sydney,America/New_York")).split(",", -1);
        String[] out = {"", "", ""};
        for (int i = 0; i < 3 && i < z.length; i++) out[i] = z[i];
        return out;
    }
    static void setZone(Context c, int slot, String id) {
        String[] z = zones(c);
        z[slot] = id;
        p(c).edit().putString(ZONES, z[0] + "," + z[1] + "," + z[2]).apply();
    }
    /** Update checks: whether they run on their own, when one last ran, the newest tag seen, the tag you dismissed. */
    static boolean updateAuto(Context c) { return p(c).getBoolean(UPDATE_AUTO, true); }
    static long updateChecked(Context c) { return p(c).getLong(UPDATE_CHECKED, 0); }
    static String updateTag(Context c) { return p(c).getString(UPDATE_TAG, ""); }
    static String updateSkipped(Context c) { return p(c).getString(UPDATE_SKIP, ""); }
    static void setUpdate(Context c, String tag) {
        p(c).edit().putString(UPDATE_TAG, tag).putLong(UPDATE_CHECKED, System.currentTimeMillis()).apply();
    }
    /** Clock size in percent of the style's normal size. */
    static int size(Context c) { return p(c).getInt(SIZE, 100); }
    /** Clock position offset in percent of the screen width / height (0 = where the style puts it). */
    static int posX(Context c) { return p(c).getInt(POS_X, 0); }
    static int posY(Context c) { return p(c).getInt(POS_Y, 0); }
    static boolean seconds(Context c) { return p(c).getBoolean(SECONDS, false); }
    static boolean h24(Context c) { return p(c).getBoolean(H24, true); }
    static boolean music(Context c) { return p(c).getBoolean(MUSIC, true); }
    /** Hide the clock while the phone is covered (pocket) and show it again when it is taken out. */
    static boolean pocket(Context c) { return p(c).getBoolean(POCKET, true); }
    /** Brighten a little while the phone is being moved or held. */
    static boolean hold(Context c) { return p(c).getBoolean(HOLD, true); }
    static int holdAmount(Context c) { return p(c).getInt(HOLD_AMOUNT, 15); }
    static boolean fxCharge(Context c) { return p(c).getBoolean(FX_CHARGE, true); }
    static boolean fxCall(Context c) { return p(c).getBoolean(FX_CALL, true); }
    static boolean fxNotif(Context c) { return p(c).getBoolean(FX_NOTIF, true); }

    /** A row of icons for unread notifications under the clock. */
    static boolean notifIcons(Context c) { return p(c).getBoolean(NOTIF_ICONS, true); }
    /** Ongoing notifications (navigation, rides, timers) as a card above the player. */
    static boolean liveNotifs(Context c) { return p(c).getBoolean(LIVE_NOTIFS, true); }
    /** The next calendar event under the clock (needs the calendar permission). */
    static boolean alarm(Context c) { return p(c).getBoolean(ALARM, true); }
    /** Wake the clock when the phone is picked up while its screen is off. */
    static boolean lift(Context c) { return p(c).getBoolean(LIFT, true); }
    /** Dim by itself in a dark room (light sensor), or at night when the phone has no light sensor. */
    static boolean autoDim(Context c) { return p(c).getBoolean(AUTO_DIM, true); }
    static int autoDimAmount(Context c) { return p(c).getInt(AUTO_DIM_AMOUNT, 60); }
    static boolean calEvent(Context c) { return p(c).getBoolean(CAL_EVENT, false); }
    /** Temperature and a weather icon under the clock, for the city in {@link #weatherCity}. */
    static boolean weather(Context c) { return p(c).getBoolean(WEATHER, false); }
    static String weatherCity(Context c) { return p(c).getString(WEATHER_CITY, ""); }
    /** Use the approximate location of the phone for the weather; the typed city is the fallback. */
    static boolean weatherLoc(Context c) { return p(c).getBoolean(WEATHER_LOC, false); }
    static boolean weatherF(Context c) { return p(c).getBoolean(WEATHER_F, false); }
    /** Touches on and just around the player / live area stay there and never close the clock or wake the screen. */
    static boolean touchLock(Context c) { return p(c).getBoolean(TOUCH_LOCK, true); }
    /** Tap the clock twice to wake the phone; a single tap then no longer closes the clock. */
    static boolean doubleTap(Context c) { return p(c).getBoolean(DOUBLE_TAP, false); }

    /** A music-card piece (artwork, bar, times, previous/next) shown or not; default shown. */
    static boolean flag(Context c, String key) { return p(c).getBoolean(key, true); }

    private static java.util.List<String> lines(Context c, String key) {
        java.util.List<String> out = new java.util.ArrayList<>();
        for (String l : p(c).getString(key, "").split("\n")) if (!l.isEmpty()) out.add(l);
        return out;
    }

    /** Apps the user keeps out of the live notifications card, as package names. */
    static java.util.List<String> liveHiddenList(Context c) { return lines(c, LIVE_HIDDEN); }
    static boolean liveHidden(Context c, String pkg) { return lines(c, LIVE_HIDDEN).contains(pkg); }

    static void setLiveHidden(Context c, String pkg, boolean hidden) {
        java.util.List<String> l = lines(c, LIVE_HIDDEN);
        l.remove(pkg);
        if (hidden) l.add(pkg);
        p(c).edit().putString(LIVE_HIDDEN, android.text.TextUtils.join("\n", l)).apply();
    }

    /** Player buttons (custom actions) the user turned off, as "package|action". */
    static boolean actionHidden(Context c, String pkg, String action) {
        return lines(c, HIDDEN).contains(pkg + "|" + action);
    }

    static void setActionHidden(Context c, String pkg, String action, boolean hidden) {
        java.util.List<String> l = lines(c, HIDDEN);
        String k = pkg + "|" + action;
        l.remove(k);
        if (hidden) l.add(k);
        p(c).edit().putString(HIDDEN, android.text.TextUtils.join("\n", l)).apply();
    }

    /**
     * Things a player will not let other apps do ("seek", or one of its extra buttons), as
     * "package|version|what". A new version of the player gets a fresh try.
     */
    private static final String NO_WAY = "noWay";

    static boolean noWay(Context c, String pkg, String what) {
        java.util.List<String> l = lines(c, NO_WAY);
        return !l.isEmpty() && l.contains(pkg + "|" + version(c, pkg) + "|" + what);
    }

    static void setNoWay(Context c, String pkg, String what) {
        java.util.List<String> l = lines(c, NO_WAY);
        String v = pkg + "|" + version(c, pkg) + "|";
        l.removeIf(e -> e.startsWith(pkg + "|") && !e.startsWith(v)); // left over from an older version
        if (!l.contains(v + what)) l.add(v + what);
        p(c).edit().putString(NO_WAY, android.text.TextUtils.join("\n", l)).apply();
    }

    private static long version(Context c, String pkg) {
        try {
            return c.getPackageManager().getPackageInfo(pkg, 0).getLongVersionCode();
        } catch (Exception e) {
            return 0;
        }
    }

    /** Remembers a player button so the settings screen can list it later. */
    static void noteAction(Context c, String pkg, String action, String name) {
        java.util.List<String> l = lines(c, SEEN);
        String prefix = pkg + "\t" + action + "\t";
        for (String e : l) if (e.startsWith(prefix)) return;
        l.add(prefix + name);
        p(c).edit().putString(SEEN, android.text.TextUtils.join("\n", l)).apply();
    }

    /** Every player button seen so far, as {package, action, name}. */
    static java.util.List<String[]> seenActions(Context c) {
        java.util.List<String[]> out = new java.util.ArrayList<>();
        for (String e : lines(c, SEEN)) {
            String[] parts = e.split("\t", 3);
            if (parts.length == 3) out.add(parts);
        }
        return out;
    }

    /** Keep the screen on for as long as music is playing on the clock screen. */
    static boolean musicKeep(Context c) { return p(c).getBoolean(MUSIC_KEEP, false); }

    /** Swipe between the player and the charging capsule in the bottom tile. */
    static boolean capsuleSwap(Context c) { return p(c).getBoolean(CAPSULE, true); }

    /** The charging capsule is always the big one (otherwise a small pill you tap to expand). */
    static boolean capsuleBig(Context c) { return p(c).getBoolean(CAPSULE_BIG, false); }
    /** Touching the player or widgets brightens the screen a little. */
    static boolean touchBright(Context c) { return p(c).getBoolean(TOUCH_BRIGHT, true); }

    /** The music player is always the full card (otherwise a mini pill you tap to expand). */
    static boolean playerBig(Context c) { return p(c).getBoolean(PLAYER_BIG, false); }

    /** What to show while plugged in: 0 nothing, 1 only right after plugging in, 2 always. */
    static int chargeInfo(Context c) { return p(c).getInt(CHARGE_INFO, 2); }

    /** When the clock appears on lock: 0 always, 1 on a schedule, 2 only while charging. */
    static int showMode(Context c) { return p(c).getInt(SHOW_MODE, 0); }
    /** Minutes after midnight. */
    static int schedStart(Context c) { return p(c).getInt(SCHED_START, 22 * 60); }
    static int schedEnd(Context c) { return p(c).getInt(SCHED_END, 7 * 60); }
    /** In schedule mode, also show whenever the phone is charging. */
    static boolean schedCharging(Context c) { return p(c).getBoolean(SCHED_CHARGING, true); }

    /** True if the clock should appear now, given the show mode, schedule and charging state. */
    static boolean showNow(Context c) {
        int mode = showMode(c);
        if (mode == 0) return true;
        boolean charging = BatteryInfo.read(c).plugged;
        if (mode == 2) return charging;
        if (schedCharging(c) && charging) return true;
        java.util.Calendar now = java.util.Calendar.getInstance();
        int m = now.get(java.util.Calendar.HOUR_OF_DAY) * 60 + now.get(java.util.Calendar.MINUTE);
        int a = schedStart(c), b = schedEnd(c);
        return a <= b ? (m >= a && m < b) : (m >= a || m < b); // a schedule can run past midnight
    }
}
