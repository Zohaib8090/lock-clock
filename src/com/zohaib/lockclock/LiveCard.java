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
import android.graphics.PorterDuff;
import android.text.TextUtils;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import java.util.List;

/** Ongoing notifications (navigation, rides, timers, a running chat) as a card above the player. */
public class LiveCard extends LinearLayout {
    public LiveCard(Context c) {
        super(c);
        setOrientation(VERTICAL);
        setBackground(Ui.shape(c, Ui.SURFACE, 24, Ui.LINE));
        setPadding(Ui.dp(c, 16), Ui.dp(c, 6), Ui.dp(c, 16), Ui.dp(c, 6));
        setVisibility(GONE);
    }

    void setItems(List<MediaNotificationListener.Live> items) {
        removeAllViews();
        setVisibility(items == null || items.isEmpty() ? GONE : VISIBLE);
        if (items == null) return;
        Context c = getContext();
        for (MediaNotificationListener.Live it : items) {
            LinearLayout row = Ui.row(c);
            row.setPadding(0, Ui.dp(c, 8), 0, Ui.dp(c, 8));
            ImageView icon = new ImageView(c);
            if (it.icon != null) icon.setImageDrawable(it.icon);
            icon.setColorFilter(Ui.ACCENT, PorterDuff.Mode.SRC_IN);
            row.addView(icon, new LayoutParams(Ui.dp(c, 22), Ui.dp(c, 22)));

            LinearLayout col = new LinearLayout(c);
            col.setOrientation(VERTICAL);
            TextView title = Ui.text(c, it.title.isEmpty() ? it.app : it.title, 15, Ui.TEXT, true);
            title.setSingleLine(true);
            title.setEllipsize(TextUtils.TruncateAt.END);
            col.addView(title);
            String sub = it.text.isEmpty() ? (it.title.isEmpty() ? "" : it.app) : it.text;
            if (!sub.isEmpty()) {
                TextView t = Ui.text(c, sub, 13, Ui.MUTED, false);
                t.setMaxLines(2);
                t.setEllipsize(TextUtils.TruncateAt.END);
                col.addView(t);
            }
            if (it.chrono > 0) { // how long the chat or ride has been running, or the time left
                android.widget.Chronometer ch = new android.widget.Chronometer(c);
                long now = System.currentTimeMillis(), real = android.os.SystemClock.elapsedRealtime();
                ch.setCountDown(it.countDown);
                ch.setBase(it.countDown ? real + (it.chrono - now) : real - (now - it.chrono));
                ch.setTextColor(Ui.ACCENT);
                ch.setTextSize(13);
                ch.start();
                col.addView(ch);
            }
            if (it.max > 0) {
                ProgressBar pb = new ProgressBar(c, null, android.R.attr.progressBarStyleHorizontal);
                pb.setMax(it.max);
                pb.setProgress(Math.min(it.max, it.progress));
                pb.setProgressTintList(android.content.res.ColorStateList.valueOf(Ui.ACCENT));
                pb.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(Ui.LINE));
                col.addView(pb, Ui.lp(-1, Ui.dp(c, 4), Ui.dp(c, 6)));
            }
            LayoutParams cp = new LayoutParams(0, -2, 1f);
            cp.leftMargin = Ui.dp(c, 12);
            row.addView(col, cp);
            addView(row, new LayoutParams(-1, -2));
        }
    }
}
