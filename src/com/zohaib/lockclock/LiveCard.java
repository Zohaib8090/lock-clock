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
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.view.View;

import java.util.ArrayList;
import java.util.List;

/**
 * Live notifications (navigation, a ride, a timer, a running chat) in the player's spot. One is
 * shown at a time; swipe sideways, or tap, to go to the next. Dots under it show how many there are.
 */
public class LiveCard extends LinearLayout {
    private final List<MediaNotificationListener.Live> items = new ArrayList<>();
    private final LinearLayout body, dots;
    private final GestureDetector swipes;
    private int index;
    private String shownKey = "";

    public LiveCard(Context c) {
        super(c);
        setOrientation(VERTICAL);
        setBackground(Ui.shape(c, Ui.SURFACE, 24, Ui.LINE));
        setPadding(Ui.dp(c, 16), Ui.dp(c, 6), Ui.dp(c, 16), Ui.dp(c, 8));
        body = new LinearLayout(c);
        body.setOrientation(VERTICAL);
        addView(body, new LayoutParams(-1, -2));
        dots = Ui.row(c);
        dots.setGravity(android.view.Gravity.CENTER);
        addView(dots, new LayoutParams(-1, -2));
        setVisibility(GONE);
        final int dist = Ui.dp(c, 40);
        swipes = new GestureDetector(c, new GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onDown(MotionEvent e) { return items.size() > 1; }
            @Override public boolean onSingleTapUp(MotionEvent e) { go(1); return true; }
            @Override
            public boolean onFling(MotionEvent a, MotionEvent b, float vx, float vy) {
                if (a == null || Math.abs(vx) < Math.abs(vy) || Math.abs(b.getX() - a.getX()) < dist) return false;
                go(b.getX() < a.getX() ? 1 : -1);
                return true;
            }
        });
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        return swipes.onTouchEvent(e) || super.onTouchEvent(e);
    }

    private void go(int by) {
        int n = items.size();
        if (n < 2) return;
        index = (index + by + n) % n;
        shownKey = items.get(index).key;
        show(by);
    }

    void setItems(List<MediaNotificationListener.Live> list) {
        items.clear();
        if (list != null) items.addAll(list);
        setVisibility(items.isEmpty() ? GONE : VISIBLE);
        if (items.isEmpty()) return;
        index = 0; // stay on the one being looked at, if it is still there
        for (int i = 0; i < items.size(); i++) if (items.get(i).key.equals(shownKey)) index = i;
        shownKey = items.get(index).key;
        show(0);
    }

    private void show(int dir) {
        Context c = getContext();
        body.removeAllViews();
        dots.removeAllViews();
        MediaNotificationListener.Live it = items.get(index);
        body.addView(row(c, it), new LayoutParams(-1, -2));
        if (dir != 0) { // slide in from the side it was swiped from
            body.setTranslationX(dir * Ui.dp(c, 60));
            body.setAlpha(0f);
            body.animate().translationX(0).alpha(1f).setDuration(180).start();
        }
        if (items.size() > 1) {
            for (int i = 0; i < items.size(); i++) {
                View d = new View(c);
                d.setBackground(Ui.shape(c, i == index ? Ui.ACCENT : Ui.LINE, 3, 0));
                LayoutParams lp = new LayoutParams(Ui.dp(c, i == index ? 14 : 6), Ui.dp(c, 6));
                lp.leftMargin = Ui.dp(c, 3);
                lp.rightMargin = Ui.dp(c, 3);
                dots.addView(d, lp);
            }
        }
    }

    private LinearLayout row(Context c, MediaNotificationListener.Live it) {
        LinearLayout row = Ui.row(c);
        row.setPadding(0, Ui.dp(c, 8), 0, Ui.dp(c, 6));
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
        return row;
    }
}
