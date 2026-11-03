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

/** Colour swatches for the clock, the accent (seconds, pills, highlights) and the date text, plus a size slider. */
public class ColorPanel extends LinearLayout {
    private static final int[] SWATCHES = {
        0xFFF5F5F5, 0xFFFF6B6B, 0xFFFFA94D, 0xFFFFD43B, 0xFFA9E34B, 0xFF51CF66, 0xFF63E6BE,
        0xFF3BC9DB, 0xFF4DABF7, 0xFF748FFC, 0xFFB197FC, 0xFFF783AC, 0xFFFFC9C9,
    };

    private final Runnable changed;

    ColorPanel(Context c, Runnable changed) {
        super(c);
        this.changed = changed;
        setOrientation(VERTICAL);
        swatchRow("Clock", Prefs.COLOR_MAIN);
        swatchRow("Seconds & accent", Prefs.COLOR_ACCENT);
        swatchRow("Date & text", Prefs.COLOR_TEXT);
        sizeRow();
    }

    private void swatchRow(String title, String key) {
        Context c = getContext();
        addView(Ui.text(c, title, 14, Ui.MUTED, false), Ui.lp(-2, -2, Ui.dp(c, 12)));
        LinearLayout row = new LinearLayout(c);
        row.setGravity(Gravity.CENTER_VERTICAL);
        HorizontalScrollView hs = new HorizontalScrollView(c);
        hs.setHorizontalScrollBarEnabled(false);
        hs.addView(row);
        addView(hs, Ui.lp(-1, -2, Ui.dp(c, 6)));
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
        int size = Ui.dp(c, 38);
        TextView v = new TextView(c);
        v.setGravity(Gravity.CENTER);
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.OVAL);
        if (color == 0) { // "Auto": the style's own colour
            d.setColor(0xFF1B1D21);
            v.setText("A");
            v.setTextColor(Ui.MUTED);
            v.setTextSize(14);
        } else {
            d.setColor(color);
        }
        d.setStroke(Ui.dp(c, sel ? 3 : 1), sel ? Ui.ACCENT : Ui.LINE);
        v.setBackground(d);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(size, size);
        lp.rightMargin = Ui.dp(c, 10);
        v.setLayoutParams(lp);
        v.setOnClickListener(x -> {
            Prefs.p(c).edit().putInt(key, color).apply();
            build(row, key);
            changed.run();
        });
        return v;
    }

    private void sizeRow() {
        Context c = getContext();
        LinearLayout head = Ui.row(c);
        head.addView(Ui.text(c, "Size", 14, Ui.MUTED, false), new LinearLayout.LayoutParams(0, -2, 1f));
        TextView val = Ui.text(c, Prefs.size(c) + "%", 14, Ui.ACCENT, false);
        head.addView(val);
        addView(head, Ui.lp(-1, -2, Ui.dp(c, 14)));
        SeekBar s = new SeekBar(c);
        s.setMax(60); // 60% .. 120%
        s.setProgress(Prefs.size(c) - 60);
        Ui.tint(s);
        s.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar sb, int p, boolean user) {
                val.setText((p + 60) + "%");
                if (!user) return;
                Prefs.p(c).edit().putInt(Prefs.SIZE, p + 60).apply();
                changed.run();
            }
            @Override public void onStartTrackingTouch(SeekBar sb) {}
            @Override public void onStopTrackingTouch(SeekBar sb) {}
        });
        addView(s, Ui.lp(-1, -2, Ui.dp(c, 2)));
    }
}
