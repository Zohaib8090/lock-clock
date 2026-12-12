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
import android.view.MotionEvent;
import android.widget.FrameLayout;

/**
 * A touch-safe margin around the bottom player area. While that area shows something, every touch
 * that lands on it or within a little way around it stays here: it never reaches the clock behind
 * (so a light accidental tap cannot close the clock or wake the screen), and a swipe that starts
 * just outside the card still works on the card.
 */
final class TouchZone extends FrameLayout {
    private final BottomPager pager;
    private boolean forwarding;

    TouchZone(Context c, BottomPager pager, int padPx) {
        super(c);
        this.pager = pager;
        setPadding(padPx, padPx, padPx, padPx);
        setClipChildren(false);
        setClipToPadding(false);
        addView(pager, new LayoutParams(-1, -2));
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        // Only reached by touches the pager's own views did not take: the margin, and gaps in the card.
        if (e.getActionMasked() == MotionEvent.ACTION_DOWN) forwarding = Prefs.touchLock(getContext()) && pager.zoneActive();
        if (!forwarding) return false;
        MotionEvent c = MotionEvent.obtain(e);
        c.offsetLocation(-pager.getLeft(), -pager.getTop());
        pager.onTouchEvent(c);
        c.recycle();
        return true;
    }
}
