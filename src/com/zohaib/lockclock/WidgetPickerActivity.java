/*
 * Lock Clock - an always-on-display style clock for Android.
 * Copyright (C) 2026 Zohaib Baig
 *
 * This program is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, either version 3 of the
 * License, or (at your option) any later version. See the LICENSE file.
 */

package com.zohaib.lockclock;

import android.app.Activity;
import android.appwidget.AppWidgetHost;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.PorterDuff;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Lists every widget installed on the phone and adds the chosen one to the lock clock. */
public class WidgetPickerActivity extends Activity {
    private static final int REQ_BIND = 1, REQ_CONFIG = 2;

    /** One widget the user can pick. info is null for widgets the app hides from Android's lists. */
    private static final class Item {
        ComponentName cn;
        AppWidgetProviderInfo info;
        String label, app;
        Drawable preview;
        boolean keyguard;
    }

    private final List<Item> all = new ArrayList<>();
    private final List<Item> shown = new ArrayList<>();
    private AppWidgetHost host;
    private AppWidgetManager mgr;
    private PackageManager pm;
    private String query = "";
    private boolean lockOnly;
    private BaseAdapter adapter;
    private TextView chipAll, chipLock;

    private int pendingId = -1;
    private Item pending;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        host = WidgetStore.host(this);
        mgr = AppWidgetManager.getInstance(this);
        pm = getPackageManager();
        collect();

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Ui.BG);
        int pad = Ui.dp(this, 20);
        root.setPadding(pad, Ui.dp(this, 48), pad, 0);

        LinearLayout head = Ui.row(this);
        ImageButton close = new ImageButton(this);
        close.setImageResource(R.drawable.ic_close);
        close.setColorFilter(Ui.TEXT, PorterDuff.Mode.SRC_IN);
        close.setBackground(Ui.shape(this, Ui.SURFACE, 22, 0));
        close.setContentDescription("Close");
        close.setOnClickListener(v -> finish());
        head.addView(close, new LinearLayout.LayoutParams(Ui.dp(this, 44), Ui.dp(this, 44)));
        TextView title = Ui.display(this, "Add widget", 22);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(-2, -2);
        tp.leftMargin = Ui.dp(this, 12);
        head.addView(title, tp);
        root.addView(head, new LinearLayout.LayoutParams(-1, -2));

        EditText search = new EditText(this);
        search.setHint("Search your widgets");
        search.setHintTextColor(Ui.MUTED);
        search.setTextColor(Ui.TEXT);
        search.setSingleLine();
        search.setBackground(Ui.shape(this, Ui.SURFACE, 26, Ui.LINE));
        search.setPadding(Ui.dp(this, 18), 0, Ui.dp(this, 18), 0);
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int c, int d) {}
            @Override public void onTextChanged(CharSequence s, int a, int c, int d) {}
            @Override public void afterTextChanged(Editable e) { query = e.toString().trim().toLowerCase(Locale.ROOT); refilter(); }
        });
        root.addView(search, Ui.lp(-1, Ui.dp(this, 52), Ui.dp(this, 16)));

        LinearLayout chips = Ui.row(this);
        chipAll = Ui.chip(this, "All installed", true);
        chipLock = Ui.chip(this, "Lock screen", false);
        chipAll.setOnClickListener(v -> { lockOnly = false; refilter(); });
        chipLock.setOnClickListener(v -> { lockOnly = true; refilter(); });
        chips.addView(chipAll);
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-2, -2);
        cp.leftMargin = Ui.dp(this, 8);
        chips.addView(chipLock, cp);
        root.addView(chips, Ui.lp(-1, -2, Ui.dp(this, 12)));

        ListView list = new ListView(this);
        list.setDivider(null);
        list.setSelector(android.R.color.transparent);
        adapter = new BaseAdapter() {
            @Override public int getCount() { return shown.size(); }
            @Override public Object getItem(int i) { return shown.get(i); }
            @Override public long getItemId(int i) { return i; }
            @Override public View getView(int i, View v, ViewGroup parent) { return row(shown.get(i)); }
        };
        list.setAdapter(adapter);
        list.setOnItemClickListener((p, v, i, id) -> begin(shown.get(i)));
        root.addView(list, Ui.lp(-1, 0, Ui.dp(this, 8)));
        ((LinearLayout.LayoutParams) list.getLayoutParams()).weight = 1f;

        setContentView(root);
        refilter();
    }

    private String appLabel(String pkg) {
        try {
            return pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString();
        } catch (PackageManager.NameNotFoundException e) {
            return pkg;
        }
    }

    private void addInfo(AppWidgetProviderInfo p, Set<ComponentName> seen) {
        if (!seen.add(p.provider)) return;
        Item it = new Item();
        it.cn = p.provider;
        it.info = p;
        CharSequence l = p.loadLabel(pm);
        it.label = l == null ? "" : l.toString();
        it.app = appLabel(p.provider.getPackageName());
        it.keyguard = (p.widgetCategory & AppWidgetProviderInfo.WIDGET_CATEGORY_KEYGUARD) != 0;
        try { it.preview = p.loadPreviewImage(this, 0); } catch (RuntimeException ignored) {}
        if (it.preview == null) it.preview = p.loadIcon(this, getResources().getDisplayMetrics().densityDpi);
        all.add(it);
    }

    /**
     * Three sources, merged: the all-categories list (reflection: the public call returns only
     * home-screen widgets), the normal list, and a scan for widget receivers. Apps can flag a
     * widget "hide from picker" (Spotify does for its now-playing widgets) and Android then
     * leaves it out of every list, so the scan is what finds those.
     */
    private void collect() {
        Set<ComponentName> seen = new HashSet<>();
        int cats = AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN
                | AppWidgetProviderInfo.WIDGET_CATEGORY_KEYGUARD
                | AppWidgetProviderInfo.WIDGET_CATEGORY_SEARCHBOX;
        try {
            @SuppressWarnings("unchecked")
            List<AppWidgetProviderInfo> every = (List<AppWidgetProviderInfo>) AppWidgetManager.class
                    .getMethod("getInstalledProviders", int.class).invoke(mgr, cats);
            for (AppWidgetProviderInfo p : every) addInfo(p, seen);
        } catch (ReflectiveOperationException | RuntimeException e) {
            Log.w("LockClock", "category query unavailable", e);
        }
        for (AppWidgetProviderInfo p : mgr.getInstalledProviders()) addInfo(p, seen);

        int hiddenFound = 0;
        for (ResolveInfo ri : pm.queryBroadcastReceivers(
                new Intent(AppWidgetManager.ACTION_APPWIDGET_UPDATE), PackageManager.GET_META_DATA)) {
            ActivityInfo ai = ri.activityInfo;
            if (ai.metaData == null || !ai.metaData.containsKey(AppWidgetManager.META_DATA_APPWIDGET_PROVIDER)) continue;
            ComponentName cn = new ComponentName(ai.packageName, ai.name);
            if (!seen.add(cn)) continue;
            Item it = new Item();
            it.cn = cn;
            it.app = appLabel(ai.packageName);
            CharSequence l = ai.loadLabel(pm);
            it.label = l == null ? ai.name : l.toString();
            it.preview = ai.loadIcon(pm);
            all.add(it);
            hiddenFound++;
        }
        Log.w("LockClock", "widget providers: " + all.size() + " (hidden by their apps: " + hiddenFound + ")");
        for (Item it : all) if (it.cn.getPackageName().contains("anthropic")) Log.w("LockClock", "anthropic widget: " + it.cn + " label=" + it.label);
        Collections.sort(all, (x, y) -> {
            int c = x.app.compareToIgnoreCase(y.app);
            return c != 0 ? c : x.label.compareToIgnoreCase(y.label);
        });
    }

    private void refilter() {
        shown.clear();
        for (Item i : all) {
            if (lockOnly && !i.keyguard) continue;
            if (!query.isEmpty() && !(i.label + " " + i.app).toLowerCase(Locale.ROOT).contains(query)) continue;
            shown.add(i);
        }
        chipAll.setBackground(!lockOnly ? Ui.shape(this, Ui.ACCENT, 20, 0) : Ui.shape(this, Ui.SURFACE, 20, Ui.LINE));
        chipAll.setTextColor(!lockOnly ? Ui.INK : Ui.TEXT);
        chipLock.setBackground(lockOnly ? Ui.shape(this, Ui.ACCENT, 20, 0) : Ui.shape(this, Ui.SURFACE, 20, Ui.LINE));
        chipLock.setTextColor(lockOnly ? Ui.INK : Ui.TEXT);
        adapter.notifyDataSetChanged();
    }

    private View row(Item item) {
        LinearLayout r = Ui.row(this);
        r.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));
        ImageView prev = new ImageView(this);
        prev.setScaleType(ImageView.ScaleType.FIT_CENTER);
        prev.setBackground(Ui.shape(this, Ui.SURFACE, 20, Ui.LINE));
        int padd = Ui.dp(this, 8);
        prev.setPadding(padd, padd, padd, padd);
        prev.setImageDrawable(item.preview);
        r.addView(prev, new LinearLayout.LayoutParams(Ui.dp(this, 88), Ui.dp(this, 72)));

        LinearLayout t = new LinearLayout(this);
        t.setOrientation(LinearLayout.VERTICAL);
        t.addView(Ui.text(this, item.label, 15, Ui.TEXT, true));
        String extra = item.info == null ? " · hidden by the app"
                : item.info.targetCellWidth > 0 ? " · " + item.info.targetCellWidth + " × " + item.info.targetCellHeight : "";
        t.addView(Ui.text(this, item.app + extra, 12, Ui.MUTED, false));
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(0, -2, 1f);
        tp.leftMargin = Ui.dp(this, 14);
        r.addView(t, tp);
        return r;
    }

    /** Allocates an id and binds it. The system asks the user once if the app may do that. */
    private void begin(Item item) {
        pending = item;
        pendingId = host.allocateAppWidgetId();
        if (mgr.bindAppWidgetIdIfAllowed(pendingId, item.cn)) {
            configureOrFinish();
        } else {
            Intent i = new Intent(AppWidgetManager.ACTION_APPWIDGET_BIND);
            i.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, pendingId);
            i.putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, item.cn);
            try {
                startActivityForResult(i, REQ_BIND);
            } catch (RuntimeException e) {
                fail();
            }
        }
    }

    private void configureOrFinish() {
        AppWidgetProviderInfo bound = mgr.getAppWidgetInfo(pendingId);
        if (bound == null) { fail(); return; }
        if (bound.configure != null) {
            try {
                host.startAppWidgetConfigureActivityForResult(this, pendingId, 0, REQ_CONFIG, null);
                return;
            } catch (RuntimeException e) {
                // fall through and add it unconfigured
            }
        }
        done();
    }

    private void fail() {
        host.deleteAppWidgetId(pendingId);
        pendingId = -1;
        Toast.makeText(this, "That widget can't be added here", Toast.LENGTH_LONG).show();
    }

    private void done() {
        WidgetStore.add(this, pendingId);
        Toast.makeText(this, "Added " + pending.label, Toast.LENGTH_SHORT).show();
        setResult(RESULT_OK);
        finish();
    }

    @Override
    protected void onActivityResult(int req, int result, Intent data) {
        super.onActivityResult(req, result, data);
        if (pendingId < 0) return;
        if (result != RESULT_OK) {
            host.deleteAppWidgetId(pendingId);
            pendingId = -1;
            return;
        }
        if (req == REQ_BIND) configureOrFinish();
        else if (req == REQ_CONFIG) done();
    }
}
