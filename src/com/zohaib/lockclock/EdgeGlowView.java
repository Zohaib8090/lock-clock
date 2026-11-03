/*
 * Lock Clock - an always-on-display style clock for Android.
 * Copyright (C) 2026 Zohaib Baig
 *
 * This program is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, either version 3 of the
 * License, or (at your option) any later version. See the LICENSE file.
 */

package com.zohaib.lockclock;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.SweepGradient;
import android.view.View;
import android.view.animation.LinearInterpolator;

/** A glowing light that runs around the screen edge, like Samsung's Edge lighting. */
public class EdgeGlowView extends View {
    private final Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final Matrix rotate = new Matrix();
    private final float dp;
    private final int color;
    private ValueAnimator anim;
    private float phase;      // 0..1 position of the light around the edge, repeats
    private float intensity;  // 0..1 fade in / out

    public EdgeGlowView(Context c, int color) {
        super(c);
        this.color = color;
        dp = c.getResources().getDisplayMetrics().density;
        setLayerType(LAYER_TYPE_SOFTWARE, null); // BlurMaskFilter needs software rendering
        glow.setStyle(Paint.Style.STROKE);
        glow.setStrokeWidth(7 * dp);
        glow.setMaskFilter(new BlurMaskFilter(14 * dp, BlurMaskFilter.Blur.NORMAL));
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(2.5f * dp);
    }

    /** Plays for durationMs (0 = until stop()), fading in and out. */
    public void play(final long durationMs, final Runnable onEnd) {
        stop();
        final long loopMs = 1800;
        final long total = durationMs > 0 ? durationMs : Long.MAX_VALUE / 4;
        anim = ValueAnimator.ofFloat(0f, 1f);
        anim.setDuration(total);
        anim.setInterpolator(new LinearInterpolator());
        anim.addUpdateListener(a -> {
            long t = (long) (a.getAnimatedFraction() * (double) total);
            phase = (t % loopMs) / (float) loopMs;
            float in = Math.min(1f, t / 400f);
            float out = durationMs > 0 ? Math.min(1f, (total - t) / 600f) : 1f;
            intensity = Math.max(0f, Math.min(in, out));
            invalidate();
        });
        anim.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator a) { if (onEnd != null) onEnd.run(); }
        });
        anim.start();
    }

    public void stop() {
        if (anim != null) {
            anim.removeAllListeners();
            anim.cancel();
            anim = null;
        }
        intensity = 0f;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas c) {
        if (intensity <= 0f) return;
        float inset = 4 * dp;
        rect.set(inset, inset, getWidth() - inset, getHeight() - inset);
        float r = 44 * dp; // roughly the corner radius of the display
        float cx = getWidth() / 2f, cy = getHeight() / 2f;
        int bright = Color.argb(255, Math.min(255, Color.red(color) + 90),
                Math.min(255, Color.green(color) + 90), Math.min(255, Color.blue(color) + 90));
        int dim = Color.argb(40, Color.red(color), Color.green(color), Color.blue(color));
        SweepGradient g = new SweepGradient(cx, cy, new int[]{dim, color, bright, color, dim},
                new float[]{0f, 0.35f, 0.5f, 0.65f, 1f});
        rotate.setRotate(phase * 360f, cx, cy);
        g.setLocalMatrix(rotate);
        float pulse = 0.75f + 0.25f * (float) Math.sin(phase * 2 * Math.PI * 2);
        glow.setShader(g);
        glow.setAlpha((int) (255 * intensity * pulse));
        line.setShader(g);
        line.setAlpha((int) (255 * intensity));
        c.drawRoundRect(rect, r, r, glow);
        c.drawRoundRect(rect, r, r, line);
    }
}
