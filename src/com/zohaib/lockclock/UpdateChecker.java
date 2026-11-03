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
import android.os.Handler;
import android.os.Looper;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;

/**
 * Looks for a newer release on GitHub. It makes one anonymous request to the public releases API,
 * sends nothing about you or your phone, and only ever tells you - installing is up to you.
 */
final class UpdateChecker {
    static final String REPO = "Zohaib8090/lock-clock";
    static final String REPO_URL = "https://github.com/" + REPO;
    private static final long EVERY_MS = 12L * 60 * 60 * 1000;

    private UpdateChecker() {}

    static final class Result {
        boolean failed, newer;
        String tag = "", page = REPO_URL + "/releases/latest", notes = "";
    }

    interface Callback { void done(Result r); }

    static String installed(Context c) {
        try {
            return c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionName;
        } catch (Exception e) {
            return "0";
        }
    }

    /** True once the automatic check is due again. */
    static boolean due(Context c) {
        return Prefs.updateAuto(c) && System.currentTimeMillis() - Prefs.updateChecked(c) > EVERY_MS;
    }

    /** Is the release tag we last saw newer than this install, and not dismissed? */
    static boolean pending(Context c) {
        String tag = Prefs.updateTag(c);
        return !tag.isEmpty() && isNewer(tag, installed(c)) && !tag.equals(Prefs.updateSkipped(c));
    }

    static void check(Context c, Callback cb) {
        final Context app = c.getApplicationContext();
        final Handler main = new Handler(Looper.getMainLooper());
        new Thread(() -> {
            Result r = new Result();
            try {
                HttpURLConnection h = (HttpURLConnection) new URL("https://api.github.com/repos/" + REPO + "/releases/latest").openConnection();
                h.setConnectTimeout(8000);
                h.setReadTimeout(8000);
                h.setRequestProperty("Accept", "application/vnd.github+json");
                h.setRequestProperty("User-Agent", "LockClock");
                if (h.getResponseCode() == 404) { // no release published yet: nothing newer
                    h.disconnect();
                } else {
                    StringBuilder sb = new StringBuilder();
                    try (BufferedReader in = new BufferedReader(new InputStreamReader(h.getInputStream()))) {
                        for (String line; (line = in.readLine()) != null; ) sb.append(line).append('\n');
                    }
                    JSONObject j = new JSONObject(sb.toString());
                    r.tag = j.optString("tag_name", "");
                    r.page = j.optString("html_url", r.page);
                    r.notes = j.optString("body", "");
                    r.newer = isNewer(r.tag, installed(app));
                }
            } catch (Exception e) {
                r.failed = true;
            }
            if (!r.failed) Prefs.setUpdate(app, r.newer ? r.tag : "");
            main.post(() -> cb.done(r));
        }, "update-check").start();
    }

    /** Compares dotted versions such as v1.2.0 and 1.10: numbers only, anything after a dash is ignored. */
    static boolean isNewer(String latest, String current) {
        int[] a = parse(latest), b = parse(current);
        for (int i = 0; i < Math.max(a.length, b.length); i++) {
            int x = i < a.length ? a[i] : 0, y = i < b.length ? b[i] : 0;
            if (x != y) return x > y;
        }
        return false;
    }

    private static int[] parse(String v) {
        String s = v == null ? "" : v.trim().replaceFirst("^[vV]", "");
        int dash = s.indexOf('-');
        if (dash >= 0) s = s.substring(0, dash);
        String[] parts = s.split("\\.");
        int[] out = new int[parts.length];
        for (int i = 0; i < parts.length; i++) {
            try { out[i] = Integer.parseInt(parts[i].replaceAll("\\D", "")); } catch (Exception e) { out[i] = 0; }
        }
        return out;
    }
}
