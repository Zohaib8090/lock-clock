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

        TextView title = Ui.text(this, ClockView.STYLES[start], 18, Ui.TEXT, true);
        TextView count = Ui.text(this, (start + 1) + " / " + ClockView.STYLES.length, 13, Ui.MUTED, false);
        TextView done = Ui.text(this, "Done", 15, Ui.INK, true);
        done.setBackground(Ui.shape(this, Ui.ACCENT, 20, 0));
        done.setPadding(Ui.dp(this, 20), Ui.dp(this, 10), Ui.dp(this, 20), Ui.dp(this, 10));
        done.setOnClickListener(v -> finish());

        StyleWheel wheel = new StyleWheel(this, ClockView.STYLES, start);
        wheel.setListener(i -> {
            clock.setStyle(i);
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
        head.addView(done);

        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setBackgroundColor(Ui.SURFACE);
        int pad = Ui.dp(this, 20);
        panel.setPadding(pad, Ui.dp(this, 16), pad, Ui.dp(this, 18));
        panel.addView(head);
        panel.addView(wheel, Ui.lp(-1, Ui.dp(this, 64), Ui.dp(this, 12)));

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.BLACK);
        root.addView(clock, new LinearLayout.LayoutParams(-1, 0, 1f));
        root.addView(panel, new LinearLayout.LayoutParams(-1, -2));
        root.setOnApplyWindowInsetsListener((v, in) -> { // keep the wheel clear of the system bars
            v.setPadding(0, in.getSystemWindowInsetTop(), 0, in.getSystemWindowInsetBottom());
            return in;
        });
        setContentView(root);
    }
}
