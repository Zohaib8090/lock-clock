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
import android.graphics.drawable.Drawable;
import android.os.SystemClock;
import android.text.TextPaint;
import android.view.View;

/**
 * The charging capsule, One UI style. Collapsed it is exactly the size of the mini music player:
 * a bolt circle where the artwork sits, the percentage, and the time to full. Expanded it grows
 * taller and adds the charger speed. Long text scrolls like the music titles do.
 */
public class ChargeCapsule extends View {
    private static final float MINI_H = 74f;   // same as the mini player card
    private static final float FULL_H = 112f;  // collapsed + one more line

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint tp = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private final float dp;
    private final Drawable bolt;
    private int percent;
    private String time = "", speed = "";
    /** 0 = same size as the mini player, 1 = taller with the speed line. */
    private float expand = 1f;
    private ValueAnimator anim;

    public ChargeCapsule(Context c) {
        super(c);
        dp = c.getResources().getDisplayMetrics().density;
        bolt = c.getDrawable(R.drawable.ic_bolt).mutate();
        bolt.setTint(0xFF0B3B36);
    }

    int heightPx() { return Math.round(FULL_H * dp); }

    float expand() { return expand; }

    void set(BatteryInfo b) {
        percent = b.percent;
        String t = b.timeLabel();
        time = t != null ? t : "";
        speed = b.speedLabel();
        invalidate();
    }

    void setExpand(float to, boolean animate) {
        if (anim != null) anim.cancel();
        if (!animate) { expand = to; invalidate(); return; }
        anim = ValueAnimator.ofFloat(expand, to);
        anim.setDuration(280);
        anim.addUpdateListener(a -> { expand = (float) a.getAnimatedValue(); invalidate(); });
        anim.start();
    }

    /** Draws text clipped to avail; when it is wider it scrolls left, then repeats. */
    private boolean scrollText(Canvas c, String s, float x, float y, float avail) {
        float tw = tp.measureText(s);
        if (tw <= avail) {
            c.drawText(s, x, y, tp);
            return false;
        }
        float gap = 48 * dp, cycle = tw + gap;
        float off = ((SystemClock.uptimeMillis() % 100000L) / 1000f * 36 * dp) % cycle;
        c.save();
        c.clipRect(x, y - 20 * dp, x + avail, y + 8 * dp);
        c.drawText(s, x - off, y, tp);
        c.drawText(s, x - off + cycle, y, tp);
        c.restore();
        return true;
    }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth(), vh = getHeight();
        float ph = (MINI_H + (FULL_H - MINI_H) * expand) * dp;
        float top = vh - ph; // grows upward from the bottom, like the player card
        boolean scrolling = false;

        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFFFFFFFF);
        r.set(0, top, w, vh);
        c.drawRoundRect(r, 28 * dp, 28 * dp, p);

        // bolt circle where the artwork sits in the player (52 dp, 14 dp in from the edge)
        float cr = 26 * dp, cx = 14 * dp + cr, cy = top + 12 * dp + cr;
        p.setColor(0xFF3DDBC8);
        c.drawCircle(cx, cy, cr, p);
        int bs = (int) (28 * dp);
        bolt.setBounds((int) (cx - bs / 2f), (int) (cy - bs / 2f), (int) (cx + bs / 2f), (int) (cy + bs / 2f));
        bolt.draw(c);

        float tx = 14 * dp + 52 * dp + 12 * dp, avail = w - tx - 18 * dp;
        tp.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        tp.setTextSize(22 * dp);
        tp.setColor(0xFF14171A);
        c.drawText(percent + "%", tx, top + 12 * dp + 24 * dp, tp);

        tp.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        tp.setTextSize(13 * dp);
        tp.setColor(0xFF4B5563);
        if (!time.isEmpty()) scrolling |= scrollText(c, time, tx, top + 12 * dp + 46 * dp, avail);
        if (expand > 0.05f) { // the speed line appears as the capsule grows
            tp.setAlpha((int) (255 * Math.min(1f, expand * 1.4f)));
            scrolling |= scrollText(c, speed, 14 * dp, top + 12 * dp + 52 * dp + 28 * dp, w - 28 * dp);
            tp.setAlpha(255);
        }
        if (scrolling) postInvalidateOnAnimation();
    }
}
