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
import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Picks the clock style: the clock itself fills the top, a looping wheel of style names sits at
 * the bottom, and scrolling the wheel changes the preview and the saved style straight away.
 */
public class StyleActivity extends Activity {
    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        int start = Prefs.style(this);

        ClockView clock = new ClockView(this);
        clock.setBackgroundColor(Color.BLACK);
        clock.setStyle(start);
        clock.setUse24h(Prefs.h24(this));
        clock.setShowSeconds(Prefs.seconds(this));
        clock.applyPrefs(this);
        clock.setDesignSize(getResources().getDisplayMetrics().widthPixels, getResources().getDisplayMetrics().heightPixels);

        TextView title = Ui.text(this, ClockView.STYLES[start], 18, Ui.TEXT, true);
        TextView count = Ui.text(this, (start + 1) + " / " + ClockView.STYLES.length, 13, Ui.MUTED, false);
        TextView done = Ui.text(this, "Done", 15, Ui.INK, true);
        done.setBackground(Ui.shape(this, Ui.ACCENT, 20, 0));
        done.setPadding(Ui.dp(this, 20), Ui.dp(this, 10), Ui.dp(this, 20), Ui.dp(this, 10));
        done.setOnClickListener(v -> finish());

        android.widget.ScrollView colorScroll = new android.widget.ScrollView(this);
        final Runnable[] enterMove = new Runnable[1];
        final int[] cur = {start};
        colorScroll.addView(new ColorPanel(this, start, () -> clock.applyPrefs(this), () -> enterMove[0].run()));
        colorScroll.setVisibility(View.GONE);
        TextView paint = Ui.text(this, "Customize", 15, Ui.TEXT, true);
        paint.setBackground(Ui.shape(this, Ui.SURFACE, 20, Ui.LINE));
        paint.setPadding(Ui.dp(this, 16), Ui.dp(this, 10), Ui.dp(this, 16), Ui.dp(this, 10));
        paint.setOnClickListener(v -> {
            boolean open = colorScroll.getVisibility() != View.VISIBLE;
            if (open) { // rebuild so the tabs match the style the wheel is on now
                colorScroll.removeAllViews();
                colorScroll.addView(new ColorPanel(this, cur[0], () -> clock.applyPrefs(this), () -> enterMove[0].run()));
            }
            colorScroll.setVisibility(open ? View.VISIBLE : View.GONE);
            paint.setText(open ? "Hide" : "Customize");
        });

        StyleWheel wheel = new StyleWheel(this, ClockView.STYLES, start);
        wheel.setListener(i -> {
            clock.setStyle(i);
            cur[0] = i;
            if (colorScroll.getVisibility() == View.VISIBLE) { // the tabs depend on the style
                colorScroll.removeAllViews();
                colorScroll.addView(new ColorPanel(this, i, () -> clock.applyPrefs(this), () -> enterMove[0].run()));
            }
            title.setText(ClockView.STYLES[i]);
            count.setText((i + 1) + " / " + ClockView.STYLES.length);
            Prefs.p(this).edit().putInt(Prefs.STYLE, i).apply();
        });

        LinearLayout names = new LinearLayout(this);
        names.setOrientation(LinearLayout.VERTICAL);
        names.addView(title);
        names.addView(count);
        LinearLayout head = Ui.row(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.addView(names, new LinearLayout.LayoutParams(0, -2, 1f));
        head.addView(paint);
        LinearLayout.LayoutParams dl = new LinearLayout.LayoutParams(-2, -2);
        dl.leftMargin = Ui.dp(this, 8);
        head.addView(done, dl);

        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setBackgroundColor(Ui.SURFACE);
        int pad = Ui.dp(this, 20);
        panel.setPadding(pad, Ui.dp(this, 16), pad, Ui.dp(this, 18));
        panel.addView(head);
        panel.addView(wheel, Ui.lp(-1, Ui.dp(this, 64), Ui.dp(this, 12)));
        int maxH = (int) (getResources().getDisplayMetrics().heightPixels * 0.34f);
        panel.addView(colorScroll, Ui.lp(-1, -2, Ui.dp(this, 6)));
        colorScroll.getViewTreeObserver().addOnPreDrawListener(() -> { // keep the colour list from eating the preview
            if (colorScroll.getHeight() > maxH) colorScroll.getLayoutParams().height = maxH;
            return true;
        });

        // Preview mode: the panel goes away and you drag the clock itself where you want it.
        android.widget.FrameLayout stage = new android.widget.FrameLayout(this);
        stage.addView(clock, new android.widget.FrameLayout.LayoutParams(-1, -1));
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.VERTICAL);
        bar.setGravity(Gravity.CENTER_HORIZONTAL);
        bar.setVisibility(View.GONE);
        TextView hint = Ui.text(this, "Drag the clock to move it", 14, Ui.MUTED, false);
        TextView ok = Ui.text(this, "Done", 15, Ui.INK, true);
        ok.setBackground(Ui.shape(this, Ui.ACCENT, 20, 0));
        ok.setPadding(Ui.dp(this, 28), Ui.dp(this, 12), Ui.dp(this, 28), Ui.dp(this, 12));
        bar.addView(hint);
        bar.addView(ok, Ui.lp(-2, -2, Ui.dp(this, 10)));
        android.widget.FrameLayout.LayoutParams bl = new android.widget.FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM);
        bl.bottomMargin = Ui.dp(this, 24);
        stage.addView(bar, bl);

        final float[] last = new float[2];
        final boolean[] moving = {false};
        clock.setOnTouchListener((v, e) -> {
            if (!moving[0]) return false;
            float vw = getResources().getDisplayMetrics().widthPixels, vh = getResources().getDisplayMetrics().heightPixels;
            float fit = Math.min(clock.getWidth() / vw, clock.getHeight() / vh);
            switch (e.getActionMasked()) {
                case android.view.MotionEvent.ACTION_DOWN:
                    last[0] = e.getX();
                    last[1] = e.getY();
                    return true;
                case android.view.MotionEvent.ACTION_MOVE: {
                    int x = Prefs.posX(this) + Math.round((e.getX() - last[0]) / (fit * vw) * 100f);
                    int y = Prefs.posY(this) + Math.round((e.getY() - last[1]) / (fit * vh) * 100f);
                    x = Math.max(-40, Math.min(40, x));
                    y = Math.max(-15, Math.min(50, y));
                    if (x != Prefs.posX(this) || y != Prefs.posY(this)) {
                        Prefs.p(this).edit().putInt(Prefs.POS_X, x).putInt(Prefs.POS_Y, y).apply();
                        clock.applyPrefs(this);
                    }
                    // keep the remainder so slow drags still add up
                    if (Math.round((e.getX() - last[0]) / (fit * vw) * 100f) != 0) last[0] = e.getX();
                    if (Math.round((e.getY() - last[1]) / (fit * vh) * 100f) != 0) last[1] = e.getY();
                    return true;
                }
                default:
                    return true;
            }
        });

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.BLACK);
        root.addView(stage, new LinearLayout.LayoutParams(-1, 0, 1f));
        root.addView(panel, new LinearLayout.LayoutParams(-1, -2));
        root.setOnApplyWindowInsetsListener((v, in) -> { // keep the wheel clear of the system bars
            v.setPadding(0, in.getSystemWindowInsetTop(), 0, in.getSystemWindowInsetBottom());
            return in;
        });
        enterMove[0] = () -> {
            moving[0] = true;
            panel.setVisibility(View.GONE);
            bar.setVisibility(View.VISIBLE);
        };
        ok.setOnClickListener(v -> {
            moving[0] = false;
            bar.setVisibility(View.GONE);
            panel.setVisibility(View.VISIBLE);
            colorScroll.removeAllViews(); // so the sliders show the new position
            colorScroll.addView(new ColorPanel(this, cur[0], () -> clock.applyPrefs(this), () -> enterMove[0].run()));
        });
        setContentView(root);
    }
}
