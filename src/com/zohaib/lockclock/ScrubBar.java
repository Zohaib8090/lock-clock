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
import android.graphics.Path;
import android.graphics.RectF;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;

/**
 * A thin progress bar you can scrub. Touch anywhere on the player and a dot grows on the bar so it
 * is easy to grab; drag it to pick a position and let go to seek there. Optionally the played part
 * is drawn as a gentle wave that travels while music plays (a decorative effect, not the audio).
 */
public class ScrubBar extends View {
    interface OnScrub { void onScrub(float fraction, boolean commit); }

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF rect = new RectF();
    private final float dp;
    private float progress, dragFraction, dot, amp;
    private boolean dragging, seekable = true, wavy, playing;
    private int accent = Ui.ACCENT;
    private ValueAnimator dotAnim;
    private OnScrub listener;
    private final Runnable hideDot = () -> animateDot(0f);

    public ScrubBar(Context c) {
        super(c);
        dp = c.getResources().getDisplayMetrics().density;
    }

    void setOnScrub(OnScrub l) { listener = l; }
    void setAccent(int c) { accent = c; invalidate(); }
    void setWavy(boolean w) { wavy = w; invalidate(); }
    void setPlaying(boolean p) { playing = p; invalidate(); }

    void setSeekable(boolean s) {
        seekable = s;
        if (!s) animateDot(0f);
    }

    void setProgress(float f) {
        if (dragging) return;
        progress = Math.max(0f, Math.min(1f, f));
        invalidate();
    }

    /** Shows the dot for a few seconds; called when anything on the player is touched. */
    void showDot() {
        if (!seekable) return;
        animateDot(1f);
        removeCallbacks(hideDot);
        postDelayed(hideDot, 3500);
    }

    private void animateDot(float to) {
        if (dotAnim != null) dotAnim.cancel();
        dotAnim = ValueAnimator.ofFloat(dot, to);
        dotAnim.setDuration(160);
        dotAnim.addUpdateListener(a -> { dot = (float) a.getAnimatedValue(); invalidate(); });
        dotAnim.start();
    }

    private float fractionAt(float x) {
        float left = 10 * dp, right = getWidth() - 10 * dp;
        return Math.max(0f, Math.min(1f, (x - left) / Math.max(1f, right - left)));
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        int action = e.getActionMasked();
        if (action != MotionEvent.ACTION_MOVE) PlayerButtons.log("bar touch " + action + ", movable " + seekable);
        if (!seekable) return true;
        switch (action) {
            case MotionEvent.ACTION_DOWN:
                dragging = true;
                getParent().requestDisallowInterceptTouchEvent(true);
                dragFraction = fractionAt(e.getX());
                showDot();
                if (listener != null) listener.onScrub(dragFraction, false);
                break;
            case MotionEvent.ACTION_MOVE:
                dragFraction = fractionAt(e.getX());
                removeCallbacks(hideDot);
                if (listener != null) listener.onScrub(dragFraction, false);
                break;
            case MotionEvent.ACTION_UP:
                dragFraction = fractionAt(e.getX());
                dragging = false;
                progress = dragFraction;
                postDelayed(hideDot, 1500);
                if (listener != null) listener.onScrub(dragFraction, true);
                break;
            case MotionEvent.ACTION_CANCEL:
                dragging = false;
                postDelayed(hideDot, 1500);
                break;
            default:
                break;
        }
        invalidate();
        return true;
    }

    @Override
    protected void onDraw(Canvas c) {
        float left = 10 * dp, right = getWidth() - 10 * dp, cy = getHeight() / 2f, th = 4 * dp;
        float f = dragging ? dragFraction : progress;
        float x = left + (right - left) * f;

        // unplayed part: always a straight line
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Ui.LINE);
        rect.set(wavy ? x : left, cy - th / 2, right, cy + th / 2);
        c.drawRoundRect(rect, th / 2, th / 2, paint);

        paint.setColor(accent);
        if (wavy) {
            // played part: a travelling sine wave that eases flat when paused or while dragging
            float target = playing && !dragging ? 3.2f * dp : 0f;
            amp += (target - amp) * 0.16f;
            float wl = 26 * dp;
            float phase = (SystemClock.uptimeMillis() % 1600) / 1600f * (float) (2 * Math.PI);
            path.reset();
            path.moveTo(left, cy);
            for (float px = left; px <= x; px += 2 * dp) {
                float ease = Math.min(1f, (px - left) / (24 * dp)); // starts flat so the left end is tidy
                path.lineTo(px, cy + amp * ease * (float) Math.sin((px - left) / wl * 2 * Math.PI - phase));
            }
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(th * 0.85f);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);
            c.drawPath(path, paint);
            paint.setStyle(Paint.Style.FILL);
            // keep animating while the wave moves or is still settling; ~30 fps is plenty
            if ((playing && !dragging) || amp > 0.05f) postInvalidateDelayed(33);
        } else {
            rect.set(left, cy - th / 2, x, cy + th / 2);
            c.drawRoundRect(rect, th / 2, th / 2, paint);
        }
        if (dot > 0f) {
            float r = (2f + 7f * dot + (dragging ? 2f : 0f)) * dp;
            c.drawCircle(x, cy, r, paint);
        }
    }
}
