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
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;

/** Colors and small view builders shared by the settings, editor and picker screens. */
final class Ui {
    static final int BG = 0xFF000000;
    static final int SURFACE = 0xFF121316;
    static final int LINE = 0xFF23262B;
    static final int TEXT = 0xFFF2F4F7;
    static final int MUTED = 0xFFA5AEB9;
    static final int ACCENT = 0xFF9CCBFF;
    static final int INK = 0xFF04213D;

    private Ui() {}

    static int dp(Context c, float v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    static GradientDrawable shape(Context c, int fill, float radiusDp, int stroke) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(dp(c, radiusDp));
        if (stroke != 0) g.setStroke(dp(c, 1), stroke);
        return g;
    }

    static TextView text(Context c, String s, float sp, int color, boolean medium) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setTypeface(Typeface.create(medium ? "sans-serif-medium" : "sans-serif", Typeface.NORMAL));
        return t;
    }

    static TextView display(Context c, String s, float sp) {
        TextView t = text(c, s, sp, TEXT, false);
        t.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        return t;
    }

    static TextView label(Context c, String s) {
        TextView t = text(c, s, 12, MUTED, true);
        t.setLetterSpacing(0.12f);
        t.setPadding(dp(c, 4), 0, 0, 0);
        return t;
    }

    static LinearLayout card(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setBackground(shape(c, SURFACE, 24, LINE));
        return l;
    }

    static LinearLayout.LayoutParams lp(int w, int h, int top) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, h);
        p.topMargin = top;
        return p;
    }

    static Button pill(Context c, String label, boolean primary) {
        Button b = new Button(c);
        b.setAllCaps(false);
        b.setText(label);
        b.setTextSize(15);
        b.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        b.setTextColor(primary ? INK : TEXT);
        b.setBackground(primary ? shape(c, ACCENT, 26, 0) : shape(c, 0, 26, 0xFF2E3339));
        b.setStateListAnimator(null);
        b.setMinHeight(dp(c, 48));
        b.setPadding(dp(c, 20), 0, dp(c, 20), 0);
        return b;
    }

    static TextView chip(Context c, String label, boolean selected) {
        TextView t = text(c, label, 14, selected ? INK : TEXT, selected);
        t.setBackground(selected ? shape(c, ACCENT, 20, 0) : shape(c, SURFACE, 20, LINE));
        t.setPadding(dp(c, 16), dp(c, 10), dp(c, 16), dp(c, 10));
        return t;
    }

    static void tint(Switch s) {
        int[][] st = {{android.R.attr.state_checked}, {}};
        s.setThumbTintList(new ColorStateList(st, new int[]{INK, 0xFF8A93A0}));
        s.setTrackTintList(new ColorStateList(st, new int[]{ACCENT, 0xFF2A2E34}));
    }

    static void tint(SeekBar s) {
        s.setProgressTintList(ColorStateList.valueOf(ACCENT));
        s.setThumbTintList(ColorStateList.valueOf(ACCENT));
        s.setProgressBackgroundTintList(ColorStateList.valueOf(LINE));
    }

    /** Row with a title on the left and a switch on the right. */
    static Switch switchRow(Context c, LinearLayout parent, String title, boolean on) {
        Switch s = new Switch(c);
        s.setText(title);
        s.setTextColor(TEXT);
        s.setTextSize(15);
        s.setChecked(on);
        tint(s);
        s.setPadding(0, dp(c, 8), 0, dp(c, 8));
        parent.addView(s, new LinearLayout.LayoutParams(-1, -2));
        return s;
    }

    static View gap(Context c, int dp) {
        View v = new View(c);
        v.setLayoutParams(new ViewGroup.LayoutParams(1, dp(c, dp)));
        return v;
    }

    static LinearLayout row(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }
}
