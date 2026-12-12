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

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;

/**
 * Saves every setting and customization to one JSON file, and loads it back, so a fresh install
 * (or one with a different signing key, which cannot be installed over the old one) can be set up
 * again in one step. Left out on purpose: the on/off switch (it needs the permissions of the new
 * install first), update-check state, the cached weather reading, and home-screen widget ids and
 * sizes, which only mean something on the install that created them.
 */
final class SettingsBackup {
    static final String APP = "lockclock-settings";
    static final int VERSION = 1;

    private SettingsBackup() {}

    private static boolean skip(String key) {
        return key.equals(Prefs.ENABLED) || key.startsWith("update") || key.equals("widgetIds")
                || key.startsWith("wsize_") || key.equals(Prefs.W_LAT) || key.equals(Prefs.W_LON)
                || key.equals(Prefs.W_FOR) || key.equals(Prefs.W_TEMP) || key.equals(Prefs.W_CODE)
                || key.equals(Prefs.W_AT) || key.equals("wUnitF");
    }

    /** Writes the settings; returns how many were saved. */
    static int export(Context c, OutputStream out) throws Exception {
        JSONObject all = new JSONObject();
        for (Map.Entry<String, ?> e : Prefs.p(c).getAll().entrySet()) {
            if (skip(e.getKey()) || e.getValue() == null) continue;
            Object v = e.getValue();
            JSONObject o = new JSONObject();
            if (v instanceof Boolean) o.put("t", "b");
            else if (v instanceof Integer) o.put("t", "i");
            else if (v instanceof Long) o.put("t", "l");
            else if (v instanceof Float) o.put("t", "f");
            else if (v instanceof String) o.put("t", "s");
            else continue;
            o.put("v", v instanceof Float ? (double) (Float) v : v);
            all.put(e.getKey(), o);
        }
        JSONObject file = new JSONObject().put("app", APP).put("version", VERSION)
                .put("appVersion", UpdateChecker.installed(c)).put("prefs", all);
        out.write(file.toString(2).getBytes(StandardCharsets.UTF_8));
        out.flush();
        return all.length();
    }

    /** Reads a file made by {@link #export}; returns how many settings were applied. Throws if it is not one. */
    static int importFrom(Context c, InputStream in) throws Exception {
        ByteArrayOutputStream buf = new ByteArrayOutputStream();
        byte[] b = new byte[8192];
        for (int n; (n = in.read(b)) > 0; ) {
            buf.write(b, 0, n);
            if (buf.size() > 1_000_000) throw new IllegalArgumentException("too large");
        }
        JSONObject file = new JSONObject(buf.toString("UTF-8"));
        if (!APP.equals(file.optString("app")) || file.optInt("version") > VERSION) {
            throw new IllegalArgumentException("not a Lock Clock settings file");
        }
        JSONObject all = file.getJSONObject("prefs");
        SharedPreferences.Editor ed = Prefs.p(c).edit();
        int count = 0;
        for (java.util.Iterator<String> it = all.keys(); it.hasNext(); ) {
            String key = it.next();
            if (skip(key)) continue;
            JSONObject o = all.getJSONObject(key);
            switch (o.getString("t")) {
                case "b": ed.putBoolean(key, o.getBoolean("v")); break;
                case "i": ed.putInt(key, o.getInt("v")); break;
                case "l": ed.putLong(key, o.getLong("v")); break;
                case "f": ed.putFloat(key, (float) o.getDouble("v")); break;
                case "s": ed.putString(key, o.getString("v")); break;
                default: continue;
            }
            count++;
        }
        ed.apply();
        return count;
    }
}
