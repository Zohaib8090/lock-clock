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
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.view.View;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;

/** Draws the clock in one of several styles. Everything is white on transparent/black. */
public class ClockView extends View {
    static final String[] STYLES = {"Lock screen", "Glow", "Stacked", "Flip", "Analog", "Outline", "Pulse"};

    /** Fraction of the screen height below which widgets and the music card can start. */
    static float contentTop(int style) {
        switch (style) {
            case 0: return 0.27f;
            case 1: return 0.31f;
            case 2: return 0.40f;
            case 3: return 0.42f;
            case 4: return 0.46f;
            case 5: return 0.33f;
            default: return 0.50f;
        }
    }

    private static final long FLIP_MS = 520;

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final float dp;
    private final long t0 = SystemClock.uptimeMillis();
    private final SimpleDateFormat dateFmt = new SimpleDateFormat("EEE d MMMM", Locale.getDefault());

    private int style;
    private boolean h24 = true;
    private float shiftX, shiftY;
    private String lastH = "", lastM = "", oldH = "", oldM = "";
    private long flipStart = -1;

    public ClockView(Context c) {
        super(c);
        dp = c.getResources().getDisplayMetrics().density;
    }

    void setStyle(int s) { style = Math.max(0, Math.min(STYLES.length - 1, s)); invalidate(); }
    void setUse24h(boolean v) { h24 = v; invalidate(); }

    /** Slowly moves the whole clock a few dp so no pixel stays lit in the same place (burn-in). */
    void shiftTo(float x, float y) {
        final float sx = shiftX, sy = shiftY;
        ValueAnimator a = ValueAnimator.ofFloat(0f, 1f);
        a.setDuration(4000);
        a.addUpdateListener(v -> {
            float f = (float) v.getAnimatedValue();
            shiftX = sx + (x - sx) * f;
            shiftY = sy + (y - sy) * f;
            invalidate();
        });
        a.start();
    }

    private static String two(int v) { return v < 10 ? "0" + v : String.valueOf(v); }

    private void fit(Paint paint, String text, float width) {
        paint.setTextSize(100f);
        paint.setTextSize(100f * width / Math.max(1f, paint.measureText(text)));
    }

    private void drawCentered(Canvas c, String text, float cx, float baseline) {
        c.drawText(text, cx - p.measureText(text) / 2f, baseline, p);
    }

    private void drawDate(Canvas c, float cx, float y, float alpha) {
        p.reset();
        p.setAntiAlias(true);
        p.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        p.setTextSize(17 * dp);
        p.setLetterSpacing(0.12f);
        p.setColor(Color.argb((int) (alpha * 255), 255, 255, 255));
        drawCentered(c, dateFmt.format(Calendar.getInstance().getTime()).toUpperCase(Locale.getDefault()), cx, y);
    }

    @Override
    protected void onDraw(Canvas c) {
        final int w = getWidth(), fullH = getHeight();
        // The Lock screen style uses the whole height (it mirrors the real lock screen);
        // the others are drawn in the upper part so widgets and music fit underneath.
        final int h = style == 0 ? fullH : (int) (fullH * 0.56f);
        Calendar cal = Calendar.getInstance();
        int hr = cal.get(Calendar.HOUR_OF_DAY);
        if (!h24) { hr %= 12; if (hr == 0) hr = 12; }
        final String hs = h24 ? two(hr) : String.valueOf(hr);
        final String ms = two(cal.get(Calendar.MINUTE));

        if (!lastH.isEmpty() && (!hs.equals(lastH) || !ms.equals(lastM))) {
            oldH = lastH;
            oldM = lastM;
            flipStart = SystemClock.uptimeMillis();
        }
        lastH = hs;
        lastM = ms;

        final float t = (SystemClock.uptimeMillis() - t0) / 1000f;
        boolean animated = false;
        c.save();
        c.translate(shiftX, shiftY);
        switch (style) {
            case 0: drawLockScreen(c, w, h, hs + ":" + ms); break;
            case 1: drawGlow(c, w, h, hs + ":" + ms, t); animated = true; break;
            case 2: drawStacked(c, w, h, hs, ms); break;
            case 3: animated = drawFlip(c, w, h, hs, ms); break;
            case 4: drawAnalog(c, w, h, cal); break;
            case 5: drawOutline(c, w, h, hs + ":" + ms, t); break;
            default: drawPulse(c, w, h, hs + ":" + ms, t); animated = true; break;
        }
        c.restore();

        if (animated) postInvalidateDelayed(40);
        else postInvalidateDelayed(1000 - (System.currentTimeMillis() % 1000));
    }

    // 0 - the clock exactly where One UI puts it on the lock screen: plain white digits, date under
    private void drawLockScreen(Canvas c, int w, int h, String time) {
        p.reset();
        p.setAntiAlias(true);
        p.setTypeface(Typeface.create("sans-serif-thin", Typeface.NORMAL));
        fit(p, time, w * 0.50f);
        p.setColor(Color.WHITE);
        float base = h * 0.205f;
        drawCentered(c, time, w / 2f, base);
        p.reset();
        p.setAntiAlias(true);
        p.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        p.setTextSize(15 * dp);
        p.setColor(Color.argb(210, 255, 255, 255));
        drawCentered(c, new SimpleDateFormat("EEE d MMMM", Locale.getDefault()).format(
                Calendar.getInstance().getTime()), w / 2f, base + 38 * dp);
    }

    // 1 - thin text with a breathing soft glow
    private void drawGlow(Canvas c, int w, int h, String time, float t) {
        float breath = 0.5f + 0.5f * (float) Math.sin(t * 1.4);
        p.reset();
        p.setAntiAlias(true);
        p.setTypeface(Typeface.create("sans-serif-thin", Typeface.NORMAL));
        fit(p, time, w * 0.82f);
        p.setColor(Color.WHITE);
        p.setShadowLayer(dp * (10 + 14 * breath), 0, 0, Color.argb(190, 150, 205, 255));
        float base = h * 0.42f;
        drawCentered(c, time, w / 2f, base);
        drawDate(c, w / 2f, base + 40 * dp, 0.7f);
    }

    // 1 - hours over minutes, bold condensed
    private void drawStacked(Canvas c, int w, int h, String hs, String ms) {
        p.reset();
        p.setAntiAlias(true);
        p.setTypeface(Typeface.create("sans-serif-condensed", Typeface.BOLD));
        fit(p, "00", w * 0.62f);
        float size = p.getTextSize();
        float top = h * 0.40f;
        p.setColor(Color.WHITE);
        drawCentered(c, hs, w / 2f, top);
        p.setColor(Color.rgb(165, 190, 215));
        drawCentered(c, ms, w / 2f, top + size * 0.95f);
        drawDate(c, w / 2f, top + size * 0.95f + 44 * dp, 0.65f);
    }

    // 2 - two flip cards; a card that changes folds over
    private boolean drawFlip(Canvas c, int w, int h, String hs, String ms) {
        long el = flipStart < 0 ? FLIP_MS : SystemClock.uptimeMillis() - flipStart;
        boolean flipping = el < FLIP_MS;
        float f = flipping ? el / (float) FLIP_MS : 1f;
        float cw = w * 0.36f, ch = cw * 1.25f, gap = w * 0.04f;
        float top = h * 0.40f - ch / 2f;
        float lx = w / 2f - gap / 2f - cw, rx = w / 2f + gap / 2f;
        drawCard(c, lx, top, cw, ch, hs, flipping && !oldH.equals(hs) ? oldH : null, f);
        drawCard(c, rx, top, cw, ch, ms, flipping && !oldM.equals(ms) ? oldM : null, f);
        drawDate(c, w / 2f, top + ch + 48 * dp, 0.65f);
        return flipping;
    }

    private void drawCard(Canvas c, float x, float y, float cw, float ch, String now, String old, float f) {
        float mid = y + ch / 2f;
        float r = 14 * dp;
        // static halves: upper shows the new value (or old until half-way), lower shows old until the fold ends
        String upper = old != null && f < 0.5f ? old : now;
        String lower = old != null ? old : now;
        drawHalf(c, x, y, cw, ch, upper, true, 1f, mid, r);
        drawHalf(c, x, y, cw, ch, lower, false, 1f, mid, r);
        if (old != null) {
            if (f < 0.5f) {
                // old upper half folds down toward the middle
                drawHalf(c, x, y, cw, ch, old, true, 1f - f * 2f, mid, r);
            } else {
                // new lower half unfolds
                drawHalf(c, x, y, cw, ch, now, false, (f - 0.5f) * 2f, mid, r);
            }
        }
        p.reset();
        p.setColor(Color.BLACK);
        c.drawRect(x, mid - dp, x + cw, mid + dp, p);
    }

    private void drawHalf(Canvas c, float x, float y, float cw, float ch, String text, boolean top,
                          float scale, float mid, float r) {
        c.save();
        if (top) c.clipRect(x, y, x + cw, mid); else c.clipRect(x, mid, x + cw, y + ch);
        c.scale(1f, Math.max(0.001f, scale), x + cw / 2f, mid);
        p.reset();
        p.setAntiAlias(true);
        p.setColor(Color.rgb(24, 24, 26));
        rect.set(x, y, x + cw, y + ch);
        c.drawRoundRect(rect, r, r, p);
        p.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        fit(p, "00", cw * 0.76f);
        p.setColor(Color.WHITE);
        drawCentered(c, text, x + cw / 2f, y + ch / 2f + p.getTextSize() * 0.36f);
        c.restore();
    }

    // 3 - minimal analog dial
    private void drawAnalog(Canvas c, int w, int h, Calendar cal) {
        float cx = w / 2f, cy = h * 0.40f, r = w * 0.36f;
        p.reset();
        p.setAntiAlias(true);
        p.setColor(Color.WHITE);
        for (int i = 0; i < 12; i++) {
            double a = Math.toRadians(i * 30);
            float big = i % 3 == 0 ? 5 * dp : 2.5f * dp;
            c.drawCircle(cx + (float) Math.sin(a) * r, cy - (float) Math.cos(a) * r, big, p);
        }
        float min = cal.get(Calendar.MINUTE) + cal.get(Calendar.SECOND) / 60f;
        float hour = (cal.get(Calendar.HOUR) % 12) + min / 60f;
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(6 * dp);
        hand(c, cx, cy, hour * 30f, r * 0.50f);
        p.setStrokeWidth(3.5f * dp);
        hand(c, cx, cy, min * 6f, r * 0.80f);
        p.setStyle(Paint.Style.FILL);
        c.drawCircle(cx, cy, 6 * dp, p);
        drawDate(c, cx, cy + r + 60 * dp, 0.65f);
    }

    private void hand(Canvas c, float cx, float cy, float deg, float len) {
        double a = Math.toRadians(deg);
        c.drawLine(cx, cy, cx + (float) Math.sin(a) * len, cy - (float) Math.cos(a) * len, p);
    }

    // 4 - hollow outlined digits
    private void drawOutline(Canvas c, int w, int h, String time, float t) {
        p.reset();
        p.setAntiAlias(true);
        p.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        fit(p, time, w * 0.84f);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2.2f * dp);
        p.setColor(Color.WHITE);
        float base = h * 0.42f;
        drawCentered(c, time, w / 2f, base);
        // thin line that slowly breathes under the digits
        float len = w * (0.22f + 0.04f * (float) Math.sin(t));
        p.setStyle(Paint.Style.FILL);
        p.setStrokeWidth(0);
        c.drawRect(w / 2f - len, base + 22 * dp, w / 2f + len, base + 23.5f * dp, p);
        drawDate(c, w / 2f, base + 64 * dp, 0.65f);
    }

    // 5 - digits that breathe, with rings spreading outward
    private void drawPulse(Canvas c, int w, int h, String time, float t) {
        float cx = w / 2f, cy = h * 0.40f;
        p.reset();
        p.setAntiAlias(true);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.5f * dp);
        for (int i = 0; i < 3; i++) {
            float ph = ((t + i * 1.7f) % 5f) / 5f;
            p.setColor(Color.argb((int) (120 * (1f - ph)), 255, 255, 255));
            c.drawCircle(cx, cy, w * (0.12f + 0.38f * ph), p);
        }
        p.reset();
        p.setAntiAlias(true);
        p.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        fit(p, time, w * 0.62f * (1f + 0.02f * (float) Math.sin(t * 1.6)));
        p.setColor(Color.argb((int) (255 * (0.86f + 0.14f * (float) Math.sin(t * 1.6))), 255, 255, 255));
        drawCentered(c, time, cx, cy + p.getTextSize() * 0.35f);
        drawDate(c, cx, cy + w * 0.5f + 20 * dp, 0.6f);
    }
}
