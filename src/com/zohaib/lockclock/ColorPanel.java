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
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

/**
 * The Customize panel. It is split into tabs so only one group shows at a time, and a tab only
 * appears when the current style can use it: hand colours for clocks with hands, cities for the
 * world-clock styles.
 */
public class ColorPanel extends LinearLayout {
    private static final int TAB_COLOURS = 0, TAB_HANDS = 1, TAB_LAYOUT = 2, TAB_CITIES = 3;
    private static final String[] TAB_NAMES = {"Colours", "Hands", "Size & move", "Cities"};
    private static int lastTab = TAB_COLOURS;

    private static final int[] SWATCHES = {
        0xFFF5F5F5, 0xFFFF6B6B, 0xFFFFA94D, 0xFFFFD43B, 0xFFA9E34B, 0xFF51CF66, 0xFF63E6BE,
        0xFF3BC9DB, 0xFF4DABF7, 0xFF748FFC, 0xFFB197FC, 0xFFF783AC, 0xFFFFC9C9,
    };

    private static final String[] ZONE_IDS = {"UTC", "America/Los_Angeles", "America/Denver", "America/Chicago", "America/New_York",
        "America/Toronto", "America/Mexico_City", "America/Sao_Paulo", "America/Argentina/Buenos_Aires", "Atlantic/Reykjavik",
        "Europe/London", "Europe/Dublin", "Europe/Paris", "Europe/Berlin", "Europe/Madrid", "Europe/Rome", "Europe/Istanbul",
        "Europe/Moscow", "Africa/Cairo", "Africa/Lagos", "Africa/Nairobi", "Africa/Johannesburg", "Asia/Dubai", "Asia/Riyadh",
        "Asia/Tehran", "Asia/Karachi", "Asia/Kolkata", "Asia/Dhaka", "Asia/Bangkok", "Asia/Jakarta", "Asia/Singapore",
        "Asia/Hong_Kong", "Asia/Shanghai", "Asia/Manila", "Asia/Tokyo", "Asia/Seoul", "Australia/Perth", "Australia/Sydney",
        "Pacific/Auckland", "Pacific/Honolulu"};

    private final Runnable changed, preview;
    private final java.util.List<Integer> tabs = new java.util.ArrayList<>();
    private final LinearLayout body;
    private final LinearLayout tabRow;
    private final java.util.List<SeekBar> sliders = new java.util.ArrayList<>();

    ColorPanel(Context c, int style, Runnable changed, Runnable preview) {
        super(c);
        this.changed = changed;
        this.preview = preview;
        setOrientation(VERTICAL);
        tabs.add(TAB_COLOURS);
        if (ClockView.hasHands(style)) tabs.add(TAB_HANDS);
        tabs.add(TAB_LAYOUT);
        if (ClockView.hasCities(style)) tabs.add(TAB_CITIES);
        if (!tabs.contains(lastTab)) lastTab = TAB_COLOURS;

        tabRow = new LinearLayout(c);
        HorizontalScrollView hs = new HorizontalScrollView(c);
        hs.setHorizontalScrollBarEnabled(false);
        hs.addView(tabRow);
        addView(hs, Ui.lp(-1, -2, 0));
        body = new LinearLayout(c);
        body.setOrientation(VERTICAL);
        addView(body, Ui.lp(-1, -2, Ui.dp(c, 6)));
        show(lastTab);
    }

    private void show(int tab) {
        Context c = getContext();
        lastTab = tab;
        tabRow.removeAllViews();
        for (int t : tabs) {
            TextView chip = Ui.chip(c, TAB_NAMES[t], t == tab);
            chip.setTextSize(13);
            chip.setPadding(Ui.dp(c, 14), Ui.dp(c, 8), Ui.dp(c, 14), Ui.dp(c, 8));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
            lp.rightMargin = Ui.dp(c, 8);
            chip.setOnClickListener(v -> show(t));
            tabRow.addView(chip, lp);
        }
        body.removeAllViews();
        sliders.clear();
        switch (tab) {
            case TAB_COLOURS:
                swatchRow("Clock", Prefs.COLOR_MAIN);
                swatchRow("Seconds & accent", Prefs.COLOR_ACCENT);
                swatchRow("Date & text", Prefs.COLOR_TEXT);
                break;
            case TAB_HANDS:
                swatchRow("Hour hand", Prefs.HAND_H);
                swatchRow("Minute hand", Prefs.HAND_M);
                swatchRow("Seconds hand", Prefs.HAND_S);
                break;
            case TAB_LAYOUT:
                layoutTab();
                break;
            default:
                citiesTab();
                break;
        }
    }

    private void swatchRow(String title, String key) {
        Context c = getContext();
        body.addView(Ui.label(c, title.toUpperCase()), Ui.lp(-2, -2, Ui.dp(c, 14)));
        LinearLayout row = new LinearLayout(c);
        row.setGravity(Gravity.CENTER_VERTICAL);
        HorizontalScrollView hs = new HorizontalScrollView(c);
        hs.setHorizontalScrollBarEnabled(false);
        hs.addView(row);
        body.addView(hs, Ui.lp(-1, -2, Ui.dp(c, 8)));
        build(row, key);
    }

    private void build(LinearLayout row, String key) {
        Context c = getContext();
        row.removeAllViews();
        int cur = Prefs.p(c).getInt(key, 0);
        row.addView(swatch(0, cur == 0, key, row));
        for (int col : SWATCHES) row.addView(swatch(col, cur == col, key, row));
    }

    private View swatch(int color, boolean sel, String key, LinearLayout row) {
        Context c = getContext();
        int size = Ui.dp(c, 36);
        TextView v = new TextView(c);
        v.setGravity(Gravity.CENTER);
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.OVAL);
        if (color == 0) { // "Auto": the style's own colour
            d.setColor(0xFF1B1D21);
            v.setText("Auto");
            v.setTextColor(Ui.MUTED);
            v.setTextSize(10);
        } else {
            d.setColor(color);
        }
        d.setStroke(Ui.dp(c, sel ? 3 : 1), sel ? Ui.ACCENT : Ui.LINE);
        v.setBackground(d);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(size, size);
        lp.rightMargin = Ui.dp(c, 10);
        lp.leftMargin = Ui.dp(c, 2);
        lp.topMargin = Ui.dp(c, 2);
        lp.bottomMargin = Ui.dp(c, 2);
        v.setLayoutParams(lp);
        v.setOnClickListener(x -> {
            Prefs.p(c).edit().putInt(key, color).apply();
            build(row, key);
            changed.run();
        });
        return v;
    }

    private void layoutTab() {
        Context c = getContext();
        TextView pv = Ui.text(c, "Drag the clock on screen", 15, Ui.INK, true);
        pv.setGravity(Gravity.CENTER);
        pv.setBackground(Ui.shape(c, Ui.ACCENT, 20, 0));
        pv.setPadding(Ui.dp(c, 16), Ui.dp(c, 12), Ui.dp(c, 16), Ui.dp(c, 12));
        pv.setOnClickListener(v -> preview.run());
        body.addView(pv, Ui.lp(-1, -2, Ui.dp(c, 12)));
        slider("Size", Prefs.SIZE, 60, 120, 100);
        slider("Left / right", Prefs.POS_X, -40, 40, 0);
        slider("Up / down", Prefs.POS_Y, -15, 50, 0);
        TextView reset = Ui.text(c, "Reset size and position", 14, Ui.ACCENT, false);
        reset.setPadding(0, Ui.dp(c, 14), 0, Ui.dp(c, 6));
        reset.setOnClickListener(v -> {
            Prefs.p(c).edit().putInt(Prefs.SIZE, 100).putInt(Prefs.POS_X, 0).putInt(Prefs.POS_Y, 0).apply();
            changed.run();
            show(TAB_LAYOUT);
        });
        body.addView(reset);
    }

    /** A labelled slider that saves straight to the preference and redraws the preview. */
    private void slider(String title, String key, int min, int max, int def) {
        Context c = getContext();
        LinearLayout head = Ui.row(c);
        head.addView(Ui.text(c, title, 14, Ui.MUTED, false), new LinearLayout.LayoutParams(0, -2, 1f));
        int cur = Prefs.p(c).getInt(key, def);
        TextView val = Ui.text(c, cur + "%", 14, Ui.ACCENT, false);
        head.addView(val);
        body.addView(head, Ui.lp(-1, -2, Ui.dp(c, 12)));
        SeekBar s = new SeekBar(c);
        s.setMax(max - min);
        s.setProgress(cur - min);
        sliders.add(s);
        Ui.tint(s);
        s.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar sb, int p, boolean user) {
                val.setText((p + min) + "%");
                if (!user) return;
                Prefs.p(c).edit().putInt(key, p + min).apply();
                changed.run();
            }
            @Override public void onStartTrackingTouch(SeekBar sb) {}
            @Override public void onStopTrackingTouch(SeekBar sb) {}
        });
        body.addView(s, Ui.lp(-1, -2, Ui.dp(c, 2)));
    }

    private static String zoneName(String id) {
        if (id == null || id.isEmpty()) return "Off";
        return id.equals("UTC") ? "UTC" : id.substring(id.lastIndexOf('/') + 1).replace('_', ' ');
    }

    private void citiesTab() {
        Context c = getContext();
        body.addView(Ui.text(c, "Cities shown by this style", 13, Ui.MUTED, false), Ui.lp(-2, -2, Ui.dp(c, 10)));
        for (int slot = 0; slot < 3; slot++) {
            final int sl = slot;
            LinearLayout row = Ui.row(c);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setBackground(Ui.shape(c, Ui.SURFACE, 14, Ui.LINE));
            row.setPadding(Ui.dp(c, 16), Ui.dp(c, 14), Ui.dp(c, 16), Ui.dp(c, 14));
            row.addView(Ui.text(c, "City " + (slot + 1), 14, Ui.MUTED, false), new LinearLayout.LayoutParams(0, -2, 1f));
            TextView val = Ui.text(c, zoneName(Prefs.zones(c)[slot]) + "  ›", 15, Ui.TEXT, true);
            row.addView(val);
            row.setOnClickListener(v -> {
                String[] names = new String[ZONE_IDS.length + 1];
                names[0] = "Off";
                for (int i = 0; i < ZONE_IDS.length; i++) names[i + 1] = zoneName(ZONE_IDS[i]);
                new android.app.AlertDialog.Builder(c, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                        .setTitle("City " + (sl + 1))
                        .setItems(names, (d, which) -> {
                            Prefs.setZone(c, sl, which == 0 ? "" : ZONE_IDS[which - 1]);
                            val.setText(names[which] + "  ›");
                            changed.run();
                        }).show();
            });
            body.addView(row, Ui.lp(-1, -2, Ui.dp(c, 8)));
        }
    }
}
