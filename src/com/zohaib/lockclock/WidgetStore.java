/*
 * Lock Clock - an always-on-display style clock for Android.
 * Copyright (C) 2026 Zohaib Baig
 *
 * This program is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, either version 3 of the
 * License, or (at your option) any later version. See the LICENSE file.
 */

package com.zohaib.lockclock;

import android.appwidget.AppWidgetHost;
import android.appwidget.AppWidgetHostView;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.content.Context;

import java.util.ArrayList;
import java.util.List;

/** Which app widgets are on the lock clock, and the host that draws them. */
final class WidgetStore {
    private static final int HOST_ID = 4711;
    private static final String KEY = "widgetIds";
    private static AppWidgetHost host;

    private WidgetStore() {}

    static synchronized AppWidgetHost host(Context c) {
        if (host == null) host = new AppWidgetHost(c.getApplicationContext(), HOST_ID);
        return host;
    }

    static List<Integer> ids(Context c) {
        List<Integer> out = new ArrayList<>();
        String s = Prefs.p(c).getString(KEY, "");
        for (String part : s.split(",")) {
            if (!part.isEmpty()) {
                try { out.add(Integer.parseInt(part)); } catch (NumberFormatException ignored) {}
            }
        }
        return out;
    }

    private static void save(Context c, List<Integer> ids) {
        StringBuilder sb = new StringBuilder();
        for (int id : ids) { if (sb.length() > 0) sb.append(','); sb.append(id); }
        Prefs.p(c).edit().putString(KEY, sb.toString()).apply();
    }

    static void add(Context c, int id) {
        List<Integer> l = ids(c);
        if (!l.contains(id)) l.add(id);
        save(c, l);
    }

    /** Chosen size of one widget in dp as {width, height}, or null to use the widget's own default. */
    static int[] size(Context c, int id) {
        String s = Prefs.p(c).getString("wsize_" + id, null);
        if (s == null) return null;
        try {
            String[] p = s.split(",");
            return new int[]{Integer.parseInt(p[0]), Integer.parseInt(p[1])};
        } catch (RuntimeException e) {
            return null;
        }
    }

    static void setSize(Context c, int id, int wDp, int hDp) {
        Prefs.p(c).edit().putString("wsize_" + id, wDp + "," + hDp).apply();
    }

    static void clearSize(Context c, int id) {
        Prefs.p(c).edit().remove("wsize_" + id).apply();
    }

    static void remove(Context c, int id) {
        clearSize(c, id);
        List<Integer> l = ids(c);
        l.remove(Integer.valueOf(id));
        save(c, l);
        host(c).deleteAppWidgetId(id);
    }

    /** Drops ids whose provider app was uninstalled. */
    static List<Integer> valid(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        List<Integer> ok = new ArrayList<>();
        for (int id : ids(c)) {
            if (m.getAppWidgetInfo(id) != null) ok.add(id); else host(c).deleteAppWidgetId(id);
        }
        if (ok.size() != ids(c).size()) save(c, ok);
        return ok;
    }

    static AppWidgetHostView view(Context c, int id) {
        AppWidgetProviderInfo info = AppWidgetManager.getInstance(c).getAppWidgetInfo(id);
        if (info == null) return null;
        return host(c).createView(c, id, info);
    }
}
