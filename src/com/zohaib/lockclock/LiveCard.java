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


/** One live notification (navigation, a ride, a timer, a running chat), drawn like the music card. */
public class LiveCard extends LinearLayout {
    private MediaNotificationListener.Live item;
    private boolean expanded;
    private String expandedKey = "";
    private final Runnable collapse = () -> { expanded = false; render(); };

    public LiveCard(Context c) {
        super(c);
        setOrientation(VERTICAL);
        setBackground(Ui.shape(c, Ui.SURFACE, 24, Ui.LINE));
        setPadding(Ui.dp(c, 16), Ui.dp(c, 6), Ui.dp(c, 16), Ui.dp(c, 6));
        setVisibility(GONE);
        // The action buttons (Mute, Hang up...) stay hidden until the card is tapped; tap again or wait to hide them.
        setOnClickListener(v -> {
            if (item == null || item.actions.isEmpty()) return;
            expanded = !expanded;
            expandedKey = item.key;
            removeCallbacks(collapse);
            if (expanded) postDelayed(collapse, 8000);
            render();
        });
    }

    /** Shows this notification, or hides the card when null. */
    void setItem(MediaNotificationListener.Live it) {
        item = it;
        if (it == null || !it.key.equals(expandedKey)) { // another notification: buttons hidden again
            expanded = false;
            removeCallbacks(collapse);
        }
        render();
    }

    private void render() {
        removeAllViews();
        if (item == null) {
            setVisibility(GONE);
            return;
        }
        setVisibility(VISIBLE);
        addView(row(getContext(), item, expanded), new LayoutParams(-1, -2));
    }

    private LinearLayout row(Context c, MediaNotificationListener.Live it, boolean showButtons) {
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
        android.widget.Chronometer ch = null;
        if (it.timerPaused) { // frozen: no counting, the bar stays where it stopped
            long sec = it.timerLeft / 1000;
            String left = sec >= 3600 ? String.format(java.util.Locale.US, "%d:%02d:%02d", sec / 3600, sec / 60 % 60, sec % 60)
                    : String.format(java.util.Locale.US, "%02d:%02d", sec / 60, sec % 60);
            TextView pt = Ui.text(c, "Paused \u00b7 " + left + " left", 13, Ui.ACCENT, false);
            col.addView(pt);
        }
        if (it.chrono > 0) { // how long the chat or ride has been running, or the time left
            ch = new android.widget.Chronometer(c);
            long now = System.currentTimeMillis(), real = android.os.SystemClock.elapsedRealtime();
            ch.setCountDown(it.countDown);
            ch.setBase(it.countDown ? real + (it.chrono - now) : real - (now - it.chrono));
            ch.setTextColor(Ui.ACCENT);
            ch.setTextSize(13);
            ch.start();
            col.addView(ch);
        }
        if ((it.max > 0 && !it.indeterminate) || it.timerTotal > 0 || it.timerPaused) {
            final ProgressBar pb = new ProgressBar(c, null, android.R.attr.progressBarStyleHorizontal);
            if (it.timerPaused && it.timerTotal > 0) {
                pb.setMax(1000);
                pb.setProgress((int) (1000L * (it.timerTotal - it.timerLeft) / it.timerTotal));
            } else if (it.timerTotal > 0) { // a running timer: the bar fills as the time runs out
                pb.setMax(1000);
                final MediaNotificationListener.Live t = it;
                final Runnable fill = () -> {
                    long left = Math.max(0, t.timerEnd - System.currentTimeMillis());
                    pb.setProgress((int) (1000L * (t.timerTotal - left) / t.timerTotal));
                };
                fill.run();
                if (ch != null) ch.setOnChronometerTickListener(x -> fill.run());
            } else {
                pb.setMax(it.max);
                pb.setProgress(Math.min(it.max, it.progress));
            }
            pb.setProgressTintList(android.content.res.ColorStateList.valueOf(Ui.ACCENT));
            pb.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(Ui.LINE));
            col.addView(pb, Ui.lp(-1, Ui.dp(c, 4), Ui.dp(c, 6)));
        } else if (it.indeterminate) { // busy, but the app gives no percentage
            col.addView(new SweepBar(c), Ui.lp(-1, Ui.dp(c, 4), Ui.dp(c, 6)));
        }
        if (showButtons && !it.actions.isEmpty()) { // the notification's own buttons, e.g. Hang up and Mute
            LinearLayout buttons = Ui.row(c);
            for (final MediaNotificationListener.Action a : it.actions) {
                TextView b = Ui.chip(c, a.title, false);
                b.setSingleLine(true);
                b.setGravity(android.view.Gravity.CENTER);
                b.setEllipsize(TextUtils.TruncateAt.END);
                b.setOnClickListener(v -> {
                    try {
                        a.intent.send();
                    } catch (android.app.PendingIntent.CanceledException e) {
                        android.widget.Toast.makeText(c, "That button is no longer available", android.widget.Toast.LENGTH_SHORT).show();
                    }
                });
                LayoutParams bp = new LayoutParams(0, -2, 1f);
                bp.rightMargin = Ui.dp(c, 6);
                buttons.addView(b, bp);
            }
            col.addView(buttons, Ui.lp(-1, -2, Ui.dp(c, 8)));
        }
        LayoutParams cp = new LayoutParams(0, -2, 1f);
        cp.leftMargin = Ui.dp(c, 12);
        row.addView(col, cp);
        return row;
    }
}
