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
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.PorterDuff;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.view.View;
import android.widget.TextView;

import java.util.List;

/** Shows a live preview of the clock and lets you add, remove and preview the widgets on it. */
public class LayoutEditorActivity extends Activity {
    private LinearLayout box;
    private FrameLayout previewHolder;
    private LinearLayout listCard;
    /** The widget whose resize controls are open, or -1. */
    private int expandedId = -1;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(Ui.BG);
        box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = Ui.dp(this, 20);
        box.setPadding(pad, Ui.dp(this, 48), pad, Ui.dp(this, 28));
        sv.addView(box);
        setContentView(sv);

        LinearLayout head = Ui.row(this);
        ImageButton back = new ImageButton(this);
        back.setImageResource(R.drawable.ic_close);
        back.setColorFilter(Ui.TEXT, PorterDuff.Mode.SRC_IN);
        back.setBackground(Ui.shape(this, Ui.SURFACE, 22, 0));
        back.setContentDescription("Close");
        back.setOnClickListener(v -> finish());
        head.addView(back, new LinearLayout.LayoutParams(Ui.dp(this, 44), Ui.dp(this, 44)));
        TextView title = Ui.display(this, "Edit layout", 22);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(0, -2, 1f);
        tp.leftMargin = Ui.dp(this, 12);
        head.addView(title, tp);
        Button done = Ui.pill(this, "Done", true);
        done.setOnClickListener(v -> finish());
        head.addView(done);
        box.addView(head, new LinearLayout.LayoutParams(-1, -2));

        previewHolder = new FrameLayout(this);
        previewHolder.setBackground(Ui.shape(this, 0xFF08090B, 28, Ui.LINE));
        box.addView(previewHolder, Ui.lp(-1, Ui.dp(this, 300), Ui.dp(this, 18)));

        box.addView(Ui.gap(this, 18));
        box.addView(Ui.label(this, "ON THE LOCK CLOCK"));
        listCard = Ui.card(this);
        box.addView(listCard, Ui.lp(-1, -2, Ui.dp(this, 8)));

        LinearLayout buttons = Ui.row(this);
        Button add = Ui.pill(this, "Add widget", false);
        add.setOnClickListener(v -> startActivity(new Intent(this, WidgetPickerActivity.class)));
        Button preview = Ui.pill(this, "Preview", true);
        preview.setOnClickListener(v -> startActivity(new Intent(this, ClockActivity.class)));
        LinearLayout.LayoutParams a = new LinearLayout.LayoutParams(0, -2, 1f);
        a.rightMargin = Ui.dp(this, 5);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -2, 1f);
        p.leftMargin = Ui.dp(this, 5);
        buttons.addView(add, a);
        buttons.addView(preview, p);
        box.addView(buttons, Ui.lp(-1, -2, Ui.dp(this, 18)));
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
    }

    private void refresh() {
        // Preview: the same ClockView the lock screen uses, at the chosen style.
        previewHolder.removeAllViews();
        ClockView cv = new ClockView(this);
        cv.setStyle(Prefs.style(this));
        cv.setUse24h(Prefs.h24(this));
        cv.applyPrefs(this);
        previewHolder.addView(cv, new FrameLayout.LayoutParams(-1, -1));

        listCard.removeAllViews();
        PackageManager pm = getPackageManager();
        List<Integer> ids = WidgetStore.valid(this);
        AppWidgetManager mgr = AppWidgetManager.getInstance(this);
        for (int id : ids) {
            AppWidgetProviderInfo info = mgr.getAppWidgetInfo(id);
            if (info == null) continue;
            LinearLayout row = Ui.row(this);
            row.setPadding(Ui.dp(this, 16), Ui.dp(this, 10), Ui.dp(this, 8), Ui.dp(this, 10));
            LinearLayout t = new LinearLayout(this);
            t.setOrientation(LinearLayout.VERTICAL);
            CharSequence l = info.loadLabel(pm);
            t.addView(Ui.text(this, l == null ? "Widget" : l.toString(), 15, Ui.TEXT, false));
            String app = info.provider.getPackageName();
            try { app = pm.getApplicationLabel(pm.getApplicationInfo(app, 0)).toString(); } catch (Exception ignored) {}
            t.addView(Ui.text(this, app + " \u00b7 tap to resize", 12, Ui.MUTED, false));
            row.addView(t, new LinearLayout.LayoutParams(0, -2, 1f));
            ImageButton rm = new ImageButton(this);
            rm.setImageResource(R.drawable.ic_close);
            rm.setColorFilter(Ui.MUTED, PorterDuff.Mode.SRC_IN);
            rm.setBackground(null);
            rm.setContentDescription("Remove " + l);
            final int wid = id;
            rm.setOnClickListener(v -> { WidgetStore.remove(this, wid); refresh(); });
            row.addView(rm, new LinearLayout.LayoutParams(Ui.dp(this, 44), Ui.dp(this, 44)));
            row.setOnClickListener(v -> { expandedId = expandedId == wid ? -1 : wid; refresh(); });
            listCard.addView(row);
            if (id == expandedId) listCard.addView(resizePanel(id, info));
        }
        if (ids.isEmpty()) {
            TextView empty = Ui.text(this, "No widgets yet. Tap Add widget to choose from everything installed on your phone.", 14, Ui.MUTED, false);
            empty.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 16), Ui.dp(this, 14));
            listCard.addView(empty);
        }
        LinearLayout musicRow = new LinearLayout(this);
        musicRow.setOrientation(LinearLayout.VERTICAL);
        musicRow.setPadding(Ui.dp(this, 16), Ui.dp(this, 4), Ui.dp(this, 16), Ui.dp(this, 4));
        Switch s = Ui.switchRow(this, musicRow, "Music card (controls any player)", Prefs.music(this));
        s.setOnCheckedChangeListener((v, on) -> Prefs.p(this).edit().putBoolean(Prefs.MUSIC, on).apply());
        listCard.addView(musicRow);
    }

    private int[] defaultSizeDp(AppWidgetProviderInfo info) {
        float d = getResources().getDisplayMetrics().density;
        int w = Math.max(72, Math.round(info.minWidth / d));
        int h = Math.max(72, Math.round(info.minHeight / d));
        return new int[]{w, h};
    }

    /** Width and height sliders (any aspect ratio), quick presets and a reset button. */
    private LinearLayout resizePanel(final int id, AppWidgetProviderInfo info) {
        final float d = getResources().getDisplayMetrics().density;
        final int maxW = Math.round(getResources().getDisplayMetrics().widthPixels / d) - 40;
        final int maxH = 420;
        int[] cur = WidgetStore.size(this, id);
        if (cur == null) cur = defaultSizeDp(info);
        final int[] size = {Math.min(maxW, Math.max(60, cur[0])), Math.min(maxH, Math.max(60, cur[1]))};

        LinearLayout p = new LinearLayout(this);
        p.setOrientation(LinearLayout.VERTICAL);
        p.setPadding(Ui.dp(this, 16), Ui.dp(this, 4), Ui.dp(this, 16), Ui.dp(this, 14));
        p.setBackgroundColor(0xFF0E0F12);

        final TextView readout = Ui.text(this, "", 13, Ui.ACCENT, true);
        // A small box that keeps the chosen shape so you can see the aspect ratio as you drag.
        final FrameLayout holder = new FrameLayout(this);
        final View shape = new View(this);
        shape.setBackground(Ui.shape(this, Ui.SURFACE, 14, Ui.ACCENT));
        holder.addView(shape);
        final Runnable[] redraw = new Runnable[1];
        final SeekBar[] bars = new SeekBar[2];
        redraw[0] = () -> {
            readout.setText(size[0] + " \u00d7 " + size[1] + " dp");
            float k = Math.min(1f, Math.min(200f / maxW, 100f / maxH)) ;
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                    Ui.dp(this, Math.max(8, size[0] * k)), Ui.dp(this, Math.max(8, size[1] * k)));
            shape.setLayoutParams(lp);
        };
        p.addView(readout);
        p.addView(holder, Ui.lp(-1, Ui.dp(this, 108), Ui.dp(this, 8)));

        p.addView(Ui.text(this, "Width", 13, Ui.MUTED, false), Ui.lp(-2, -2, Ui.dp(this, 6)));
        bars[0] = bar(maxW, size[0], v -> { size[0] = v; WidgetStore.setSize(this, id, size[0], size[1]); redraw[0].run(); });
        p.addView(bars[0]);
        p.addView(Ui.text(this, "Height", 13, Ui.MUTED, false), Ui.lp(-2, -2, Ui.dp(this, 4)));
        bars[1] = bar(maxH, size[1], v -> { size[1] = v; WidgetStore.setSize(this, id, size[0], size[1]); redraw[0].run(); });
        p.addView(bars[1]);

        FlowLayout presets = new FlowLayout(this, Ui.dp(this, 8), false);
        addPreset(presets, "Square", id, 110, 110);
        addPreset(presets, "Wide", id, 232, 110);
        addPreset(presets, "Full width", id, maxW, 110);
        addPreset(presets, "Large", id, 232, 232);
        addPreset(presets, "Full large", id, maxW, 232);
        addPreset(presets, "Tall", id, 110, 232);
        TextView reset = Ui.chip(this, "Reset", false);
        reset.setOnClickListener(v -> { WidgetStore.clearSize(this, id); refresh(); });
        presets.addView(reset);
        p.addView(presets, Ui.lp(-1, -2, Ui.dp(this, 10)));
        redraw[0].run();
        return p;
    }

    private void addPreset(FlowLayout row, String name, final int id, final int w, final int h) {
        TextView chip = Ui.chip(this, name, false);
        chip.setOnClickListener(v -> { WidgetStore.setSize(this, id, w, h); refresh(); });
        row.addView(chip);
    }

    private interface IntConsumer { void accept(int v); }

    private SeekBar bar(int max, int value, final IntConsumer onChange) {
        SeekBar s = new SeekBar(this);
        s.setMax(max - 60);
        s.setProgress(value - 60);
        Ui.tint(s);
        s.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar sb, int p, boolean user) { if (user) onChange.accept(p + 60); }
            @Override public void onStartTrackingTouch(SeekBar sb) {}
            @Override public void onStopTrackingTouch(SeekBar sb) {}
        });
        return s;
    }
}
