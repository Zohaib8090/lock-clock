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

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;

/**
 * Current temperature and conditions from Open-Meteo (no account or key). The only thing sent is
 * the city name you typed in settings; nothing about the phone, and no location permission is used.
 */
final class WeatherInfo {
    static final int CLEAR = 0, PARTLY = 1, CLOUDY = 2, FOG = 3, RAIN = 4, SNOW = 5, STORM = 6;
    private static final long FRESH_MS = 30L * 60 * 1000;
    private static volatile boolean busy;

    private WeatherInfo() {}

    /** Maps a WMO weather code to one of the icon kinds. */
    static int kind(int code) {
        if (code == 0) return CLEAR;
        if (code <= 2) return PARTLY;
        if (code == 3) return CLOUDY;
        if (code == 45 || code == 48) return FOG;
        if (code >= 95) return STORM;
        if ((code >= 71 && code <= 77) || code == 85 || code == 86) return SNOW;
        return RAIN; // drizzle, rain, freezing rain, showers
    }

    /** The cached reading as "18°", or null when weather is off or nothing was fetched yet. */
    static String temp(Context c) {
        if (!Prefs.weather(c) || Prefs.p(c).getLong(Prefs.W_AT, 0) == 0) return null;
        return Math.round(Prefs.p(c).getFloat(Prefs.W_TEMP, 0)) + "\u00b0";
    }

    static int cachedKind(Context c) { return kind(Prefs.p(c).getInt(Prefs.W_CODE, 0)); }

    /** Fetches a new reading if the cached one is old or for another city; calls done on the main thread. */
    static void refresh(Context c, Runnable done) {
        final Context app = c.getApplicationContext();
        final String city = Prefs.weatherCity(app).trim();
        if (!Prefs.weather(app) || city.isEmpty() || busy) return;
        SharedPreferences sp = Prefs.p(app);
        boolean sameCity = city.equals(sp.getString(Prefs.W_FOR, ""));
        boolean unit = Prefs.weatherF(app);
        if (sameCity && System.currentTimeMillis() - sp.getLong(Prefs.W_AT, 0) < FRESH_MS
                && sp.getBoolean("wUnitF", false) == unit) return;
        busy = true;
        final android.os.Handler main = new android.os.Handler(android.os.Looper.getMainLooper());
        new Thread(() -> {
            try {
                double lat = sp.getFloat(Prefs.W_LAT, 0), lon = sp.getFloat(Prefs.W_LON, 0);
                if (!sameCity) {
                    JSONArray r = get("https://geocoding-api.open-meteo.com/v1/search?count=1&name="
                            + URLEncoder.encode(city, "UTF-8")).optJSONArray("results");
                    if (r == null || r.length() == 0) return;
                    lat = r.getJSONObject(0).getDouble("latitude");
                    lon = r.getJSONObject(0).getDouble("longitude");
                }
                JSONObject cur = get("https://api.open-meteo.com/v1/forecast?latitude=" + lat + "&longitude=" + lon
                        + "&current=temperature_2m,weather_code&temperature_unit=" + (unit ? "fahrenheit" : "celsius"))
                        .getJSONObject("current");
                sp.edit().putFloat(Prefs.W_LAT, (float) lat).putFloat(Prefs.W_LON, (float) lon)
                        .putString(Prefs.W_FOR, city).putBoolean("wUnitF", unit)
                        .putFloat(Prefs.W_TEMP, (float) cur.getDouble("temperature_2m"))
                        .putInt(Prefs.W_CODE, cur.getInt("weather_code"))
                        .putLong(Prefs.W_AT, System.currentTimeMillis()).apply();
                if (done != null) main.post(done);
            } catch (Exception ignored) {
                // offline or unknown city: keep showing the last reading, if any
            } finally {
                busy = false;
            }
        }, "weather").start();
    }

    private static JSONObject get(String url) throws Exception {
        HttpURLConnection h = (HttpURLConnection) new URL(url).openConnection();
        h.setConnectTimeout(8000);
        h.setReadTimeout(8000);
        h.setRequestProperty("User-Agent", "LockClock");
        StringBuilder sb = new StringBuilder();
        try (BufferedReader in = new BufferedReader(new InputStreamReader(h.getInputStream()))) {
            for (String line; (line = in.readLine()) != null; ) sb.append(line).append('\n');
        }
        return new JSONObject(sb.toString());
    }
}
