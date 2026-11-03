/*
 * Lock Clock - an always-on-display style clock for Android.
 * Copyright (C) 2026 Zohaib Baig
 *
 * This program is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, either version 3 of the
 * License, or (at your option) any later version. See the LICENSE file.
 */

package com.zohaib.lockclock;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.animation.DecelerateInterpolator;

/**
 * A horizontal wheel of names that loops: scroll or fling past the last and it comes round to the
 * first. The name in the middle is the selected one, and the listener is called as soon as the
 * selection changes, even mid-drag, so a preview can follow your finger.
 */
public class StyleWheel extends View {
    interface Listener { void onSelect(int index); }

    private final String[] names;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private final float dp, spacing;
    private final int slop;
    private float pos;       // position in items; the item at pos is centred
    private int selected = -1;
    private float downX, lastX;
    private boolean dragging;
    private VelocityTracker vt;
    private ValueAnimator anim;
    private Listener listener;

    StyleWheel(Context c, String[] names, int start) {
        super(c);
        this.names = names;
        dp = c.getResources().getDisplayMetrics().density;
        spacing = 112 * dp;
        slop = ViewConfiguration.get(c).getScaledTouchSlop();
        pos = start;
        selected = start;
    }

    void setListener(Listener l) { listener = l; }
    int selected() { return selected; }

    private int mod(int k) { int n = names.length; return ((k % n) + n) % n; }

    private void setPos(float v) {
        pos = v;
        int s = mod(Math.round(v));
        if (s != selected) {
            selected = s;
            performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK);
            if (listener != null) listener.onSelect(s);
        }
        invalidate();
    }

    private void snapTo(float target, long ms) {
        if (anim != null) anim.cancel();
        anim = ValueAnimator.ofFloat(pos, target);
        anim.setDuration(ms);
        anim.setInterpolator(new DecelerateInterpolator(1.6f));
        anim.addUpdateListener(a -> setPos((float) a.getAnimatedValue()));
        anim.start();
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                if (anim != null) anim.cancel();
                downX = lastX = e.getX();
                dragging = false;
                vt = VelocityTracker.obtain();
                vt.addMovement(e);
                getParent().requestDisallowInterceptTouchEvent(true);
                return true;
            case MotionEvent.ACTION_MOVE:
                vt.addMovement(e);
                if (!dragging && Math.abs(e.getX() - downX) > slop) dragging = true;
                if (dragging) {
                    setPos(pos - (e.getX() - lastX) / spacing);
                    lastX = e.getX();
                }
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (dragging) {
                    vt.computeCurrentVelocity(1000);
                    float v = vt.getXVelocity();
                    float target = Math.round(pos - v / spacing * 0.35f);
                    snapTo(target, 450);
                } else if (e.getActionMasked() == MotionEvent.ACTION_UP) { // a tap: bring that name to the middle
                    snapTo(Math.round(pos + (e.getX() - getWidth() / 2f) / spacing), 280);
                }
                vt.recycle();
                vt = null;
                return true;
            default:
                return true;
        }
    }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight(), cx = w / 2f, cy = h / 2f;
        // the selection pill, fixed in the middle
        p.setStyle(Paint.Style.FILL);
        p.setColor(Ui.ACCENT);
        float pw = spacing - 10 * dp, ph = 42 * dp;
        r.set(cx - pw / 2, cy - ph / 2, cx + pw / 2, cy + ph / 2);
        c.drawRoundRect(r, ph / 2, ph / 2, p);

        p.setTextAlign(Paint.Align.CENTER);
        p.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        int span = (int) Math.ceil(w / 2f / spacing) + 1;
        int base = Math.round(pos);
        for (int k = base - span; k <= base + span; k++) {
            float d = k - pos;
            float x = cx + d * spacing;
            float near = Math.max(0f, 1f - Math.abs(d) / 3.2f);
            String s = names[mod(k)];
            float size = (13 + 3 * Math.max(0f, 1f - Math.abs(d))) * dp;
            p.setTextSize(size);
            while (p.measureText(s) > pw - 12 * dp && size > 9 * dp) { size -= dp; p.setTextSize(size); }
            float t = Math.max(0f, 1f - Math.abs(d) / 0.6f); // 1 when centred: dark text on the pill
            p.setColor(blend(Ui.TEXT, Ui.INK, t));
            p.setAlpha((int) (255 * (0.28f + 0.72f * near)));
            c.drawText(s, x, cy + size * 0.35f, p);
        }
    }

    private static int blend(int a, int b, float t) {
        int ra = (a >> 16) & 255, ga = (a >> 8) & 255, ba = a & 255;
        int rb = (b >> 16) & 255, gb = (b >> 8) & 255, bb = b & 255;
        return 0xFF000000 | ((int) (ra + (rb - ra) * t) << 16) | ((int) (ga + (gb - ga) * t) << 8) | (int) (ba + (bb - ba) * t);
    }
}
