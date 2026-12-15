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
    static final String[] STYLES = concat(new String[]{"Lock screen", "Glow", "Stacked", "Flip", "Analog", "Outline", "Pulse",
            "Words", "Ring", "Dots", "Big hour", "Orbit"}, concat(MoreStyles.NAMES, Looks.NAMES));

    private static String[] concat(String[] a, String[] b) {
        String[] r = java.util.Arrays.copyOf(a, a.length + b.length);
        System.arraycopy(b, 0, r, a.length, b.length);
        return r;
    }

    /** Fraction of the screen height below which widgets and the music card can start. */
    static float contentTop(int style) {
        switch (style) {
            case 0: return 0.27f;
            case 1: return 0.31f;
            case 2: return 0.40f;
            case 3: return 0.42f;
            case 4: return 0.46f;
            case 5: return 0.33f;
            case 7: return 0.40f;
            case 8: return 0.56f;
            case 9: return 0.50f;
            case 10: return 0.50f;
            case 11: return 0.56f;
            default: return 0.50f;
        }
    }

    /** Styles that draw hour, minute and seconds hands, so the hand colours apply. */
    static boolean hasHands(int st) {
        int n = MoreStyles.BASE + MoreStyles.NAMES.length; // first of the third set
        return st == 4 || st == MoreStyles.BASE + 2 || st == MoreStyles.BASE + 28
                || st == n + 7 || st == n + 8 || st == n + 13 || st == n + 17 || st == n + 26
                || st == n + 29 || st == n + 31 || st == n + 35;
    }

    /** Styles that show other cities' times. */
    static boolean hasCities(int st) {
        int n = MoreStyles.BASE + MoreStyles.NAMES.length;
        return st == n + 13 || st == n + 41 || st == n + 42;
    }

    private long deviceAt;

    /** Battery level, charging state and storage use for the styles that show them; read at most every 5 s. */
    private void refreshDevice() {
        long now = SystemClock.uptimeMillis();
        if (now - deviceAt < 5000 && deviceAt != 0) return;
        deviceAt = now;
        try {
            android.content.Intent i = getContext().registerReceiver(null, new android.content.IntentFilter(android.content.Intent.ACTION_BATTERY_CHANGED));
            if (i != null) {
                int level = i.getIntExtra(android.os.BatteryManager.EXTRA_LEVEL, -1), scale = i.getIntExtra(android.os.BatteryManager.EXTRA_SCALE, 100);
                more.battery = level < 0 ? -1 : Math.round(level * 100f / Math.max(1, scale));
                more.charging = i.getIntExtra(android.os.BatteryManager.EXTRA_PLUGGED, 0) != 0;
            }
            android.os.StatFs fs = new android.os.StatFs(android.os.Environment.getDataDirectory().getPath());
            more.storage = 1f - (float) fs.getAvailableBytes() / Math.max(1L, fs.getTotalBytes());
        } catch (Exception ignored) {
        }
    }

    private static final long FLIP_MS = 520;

    private int main = Color.WHITE, accent, text, handH, handM, handS;
    private int sizePct = 100, posX, posY;
    private float virtW, virtH;

    private int mainA(int a) { return Color.argb(a, Color.red(main), Color.green(main), Color.blue(main)); }
    private int textA(int a) { int t = text != 0 ? text : main; return Color.argb(a, Color.red(t), Color.green(t), Color.blue(t)); }
    private int acc(int def) { return accent != 0 ? accent : def; }

    /**
     * Draws the clock as if on a screen of this size, then scales it to fit the view. Used by the
     * previews, which are smaller than the screen the styles are laid out for.
     */
    void setDesignSize(float w, float h) { virtW = w; virtH = h; invalidate(); }

    /** Takes the colours and size from settings (0 = the style's own colour). */
    void applyPrefs(Context c) {
        main = Prefs.colorMain(c) != 0 ? Prefs.colorMain(c) : Color.WHITE;
        accent = Prefs.colorAccent(c);
        text = Prefs.colorText(c);
        sizePct = Prefs.size(c);
        posX = Prefs.posX(c);
        posY = Prefs.posY(c);
        MoreStyles.ZONES = Prefs.zones(c);
        handH = Prefs.handH(c);
        handM = Prefs.handM(c);
        handS = Prefs.handS(c);
        MoreStyles.colors(Prefs.colorMain(c), accent, text, handH, handM, handS);
        invalidate();
    }

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final float dp;
    private final long t0 = SystemClock.uptimeMillis();
    private final SimpleDateFormat dateFmt = new SimpleDateFormat("EEE d MMMM", Locale.getDefault());

    private final MoreStyles.T more = new MoreStyles.T();
    private int style;
    private boolean h24 = true, showSeconds;
    private String dateSuffix = "";
    private float shiftX, shiftY;
    private String lastH = "", lastM = "", oldH = "", oldM = "";
    private long flipStart = -1;

    public ClockView(Context c) {
        super(c);
        dp = c.getResources().getDisplayMetrics().density;
    }

    void setStyle(int s) { style = Math.max(0, Math.min(STYLES.length - 1, s)); invalidate(); }
    void setUse24h(boolean v) { h24 = v; invalidate(); }
    void setShowSeconds(boolean v) { showSeconds = v; invalidate(); }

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
        p.setColor(textA((int) (alpha * 255)));
        drawCentered(c, dateFmt.format(Calendar.getInstance().getTime()).toUpperCase(Locale.getDefault()) + dateSuffix, cx, y);
    }

    @Override
    protected void onDraw(Canvas c) {
        float fit = 1f, offX = 0f;
        if (virtW > 0) {
            fit = Math.min(getWidth() / virtW, getHeight() / virtH);
            offX = (getWidth() - virtW * fit) / 2f;
        }
        final int w = virtW > 0 ? (int) virtW : getWidth(), fullH = virtW > 0 ? (int) virtH : getHeight();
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

        // Seconds: styles drawn from one time string get ":ss" on it; analog, orbit and ring show
        // them on their own hands/dots; the rest add them to the date line.
        final String sec = showSeconds ? ":" + two(cal.get(Calendar.SECOND)) : "";
        final String ts = hs + ":" + ms;
        dateSuffix = showSeconds && (style == 2 || style == 3 || style == 7 || style == 10)
                ? "  \u00b7  " + two(cal.get(Calendar.SECOND)) + "s" : "";
        final float t = (SystemClock.uptimeMillis() - t0) / 1000f;
        boolean animated = false;
        c.save();
        c.translate(offX, 0);
        c.scale(fit, fit);
        c.clipRect(0, 0, w, fullH);
        c.translate(shiftX, shiftY);
        c.translate(posX / 100f * w, posY / 100f * fullH); // the position setting
        c.scale(sizePct / 100f, sizePct / 100f, w / 2f, 0); // the size setting, from the top centre
        switch (style) {
            case 0: drawLockScreen(c, w, h, ts + sec); break;
            case 1: drawGlow(c, w, h, ts + sec, t); animated = true; break;
            case 2: drawStacked(c, w, h, hs, ms); break;
            case 3: animated = drawFlip(c, w, h, hs, ms); break;
            case 4: drawAnalog(c, w, h, cal); break;
            case 5: drawOutline(c, w, h, ts + sec, t); break;
            case 6: drawPulse(c, w, h, ts + sec, t); animated = true; break;
            case 7: drawWords(c, w, h, cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE)); break;
            case 8: drawRing(c, w, h, ts, cal); break;
            case 9: drawDots(c, w, h, cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE), ts + sec); break;
            case 10: drawBigHour(c, w, h, hs, ms); break;
            case 11: drawOrbit(c, w, h, ts, cal); break;
            default:
                refreshDevice();
                MoreStyles.fill(more, cal, h24, showSeconds, w, h, dp, t);
                int k = style - MoreStyles.BASE;
                if (k < MoreStyles.NAMES.length) {
                    MoreStyles.draw(c, k, more);
                    animated = MoreStyles.animated(k);
                } else {
                    Looks.draw(c, k - MoreStyles.NAMES.length, more);
                    animated = Looks.animated(k - MoreStyles.NAMES.length);
                }
                break;
        }
        c.restore();

        // One pending tick at a time: any other redraw would otherwise start a second chain of ticks.
        removeCallbacks(tick);
        postDelayed(tick, animated ? 40 : 1000 - (System.currentTimeMillis() % 1000));
    }

    private final Runnable tick = this::invalidate;

    // 0 - the clock exactly where One UI puts it on the lock screen: plain white digits, date under
    private void drawLockScreen(Canvas c, int w, int h, String time) {
        p.reset();
        p.setAntiAlias(true);
        p.setTypeface(Typeface.create("sans-serif-thin", Typeface.NORMAL));
        fit(p, time, w * 0.50f);
        p.setColor(main);
        float base = h * 0.205f;
        drawCentered(c, time, w / 2f, base);
        p.reset();
        p.setAntiAlias(true);
        p.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        p.setTextSize(15 * dp);
        p.setColor(textA(210));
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
        p.setColor(main);
        p.setShadowLayer(dp * (10 + 14 * breath), 0, 0, acc(Color.argb(190, 150, 205, 255)));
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
        p.setColor(main);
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
        p.setColor(main);
        drawCentered(c, text, x + cw / 2f, y + ch / 2f + p.getTextSize() * 0.36f);
        c.restore();
    }

    // 3 - minimal analog dial
    private void drawAnalog(Canvas c, int w, int h, Calendar cal) {
        float cx = w / 2f, cy = h * 0.40f, r = w * 0.36f;
        p.reset();
        p.setAntiAlias(true);
        p.setColor(main);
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
        p.setColor(handH != 0 ? handH : main);
        hand(c, cx, cy, hour * 30f, r * 0.50f);
        p.setStrokeWidth(3.5f * dp);
        p.setColor(handM != 0 ? handM : main);
        hand(c, cx, cy, min * 6f, r * 0.80f);
        if (showSeconds) {
            p.setStrokeWidth(1.6f * dp);
            p.setColor(handS != 0 ? handS : acc(Color.rgb(120, 220, 205)));
            hand(c, cx, cy, (cal.get(Calendar.SECOND) + cal.get(Calendar.MILLISECOND) / 1000f) * 6f, r * 0.92f);
            p.setColor(main);
        }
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
        p.setColor(main);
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
            p.setColor(mainA((int) (120 * (1f - ph))));
            c.drawCircle(cx, cy, w * (0.12f + 0.38f * ph), p);
        }
        p.reset();
        p.setAntiAlias(true);
        p.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        fit(p, time, w * 0.62f * (1f + 0.02f * (float) Math.sin(t * 1.6)));
        p.setColor(mainA((int) (255 * (0.86f + 0.14f * (float) Math.sin(t * 1.6)))));
        drawCentered(c, time, cx, cy + p.getTextSize() * 0.35f);
        drawDate(c, cx, cy + w * 0.5f + 20 * dp, 0.6f);
    }

    // 7 - the time spelled out: the hour big, the minutes under it in a softer colour
    private static final String[] ONES = {"", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine",
            "ten", "eleven", "twelve", "thirteen", "fourteen", "fifteen", "sixteen", "seventeen", "eighteen", "nineteen"};
    private static final String[] TENS = {"", "", "twenty", "thirty", "forty", "fifty"};

    private static String number(int n) {
        if (n < 20) return ONES[n];
        return TENS[n / 10] + (n % 10 == 0 ? "" : " " + ONES[n % 10]);
    }

    private void drawWords(Canvas c, int w, int h, int hour24, int min) {
        int hr = h24 ? hour24 : (hour24 % 12 == 0 ? 12 : hour24 % 12);
        String hourWord = hr == 0 ? "midnight" : number(hr);
        String minWord = min == 0 ? (hr == 0 ? "" : "o'clock") : (min < 10 ? "oh " : "") + number(min);
        float x = w * 0.12f, y = h * 0.34f;
        p.reset();
        p.setAntiAlias(true);
        p.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        p.setTextSize(100f);
        p.setTextSize(Math.min(64 * dp, 100f * w * 0.76f / Math.max(1f, p.measureText(hourWord))));
        p.setColor(main);
        c.drawText(hourWord, x, y, p);
        float s1 = p.getTextSize();
        p.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        p.setTextSize(100f);
        p.setTextSize(Math.min(s1 * 0.8f, 100f * w * 0.76f / Math.max(1f, p.measureText(minWord))));
        p.setColor(acc(Color.rgb(150, 200, 255)));
        c.drawText(minWord, x, y + p.getTextSize() * 1.15f, p);
        float dy = y + s1 * 0.8f * 1.15f + 52 * dp;
        p.reset();
        p.setAntiAlias(true);
        p.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        p.setTextSize(15 * dp);
        p.setLetterSpacing(0.12f);
        p.setColor(mainA(165));
        c.drawText(dateFmt.format(Calendar.getInstance().getTime()).toUpperCase(Locale.getDefault()) + dateSuffix, x, dy, p);
    }

    // 8 - a ring that fills as the minute passes, time inside
    private void drawRing(Canvas c, int w, int h, String time, Calendar cal) {
        float cx = w / 2f, cy = h * 0.42f, r = w * 0.34f;
        p.reset();
        p.setAntiAlias(true);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(9 * dp);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setColor(mainA(38));
        c.drawCircle(cx, cy, r, p);
        float frac = (cal.get(Calendar.SECOND) + cal.get(Calendar.MILLISECOND) / 1000f) / 60f;
        p.setColor(acc(Color.rgb(120, 220, 205)));
        rect.set(cx - r, cy - r, cx + r, cy + r);
        c.drawArc(rect, -90f, Math.max(1f, frac * 360f), false, p);
        p.reset();
        p.setAntiAlias(true);
        p.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        fit(p, time, r * 1.45f);
        p.setColor(main);
        drawCentered(c, time, cx, cy + p.getTextSize() * 0.35f);
        drawDate(c, cx, cy + r + 56 * dp, 0.65f);
    }

    // 9 - binary-coded dots: hour tens/units, minute tens/units, with the time written under them
    private void drawDots(Canvas c, int w, int h, int hour24, int min, String time) {
        int hr = h24 ? hour24 : (hour24 % 12 == 0 ? 12 : hour24 % 12);
        int[] digits = {hr / 10, hr % 10, min / 10, min % 10};
        int[] rows = {2, 4, 3, 4};
        float step = Math.min(w * 0.17f, 46 * dp), rad = step * 0.28f;
        float groupGap = step * 0.6f;
        float total = 4 * step + groupGap;
        float x0 = (w - total) / 2f + step / 2f, top = h * 0.16f;
        p.reset();
        p.setAntiAlias(true);
        for (int col = 0; col < 4; col++) {
            float x = x0 + col * step + (col >= 2 ? groupGap : 0);
            for (int bit = 0; bit < rows[col]; bit++) {
                boolean on = (digits[col] >> bit & 1) == 1;
                float y = top + (3 - bit) * step;
                p.setColor(on ? main : mainA(45));
                c.drawCircle(x, y, rad, p);
            }
        }
        p.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        p.setTextSize(30 * dp);
        p.setColor(textA(210));
        drawCentered(c, time, w / 2f, top + 3 * step + 66 * dp);
        drawDate(c, w / 2f, top + 3 * step + 100 * dp, 0.6f);
    }

    // 10 - a huge thin hour, the minutes in a pill under it
    private void drawBigHour(Canvas c, int w, int h, String hs, String ms) {
        // the hour huge, the minutes underneath at a size you can read as part of the time, and a small
        // pill with the seconds (or AM/PM); every size is measured from the real glyph height
        android.graphics.Rect r = new android.graphics.Rect();
        p.reset();
        p.setAntiAlias(true);
        p.setTypeface(Typeface.create("sans-serif-thin", Typeface.NORMAL));
        fit(p, "00", w * 0.62f);
        p.setColor(main);
        p.getTextBounds("00", 0, 2, r);
        float hCap = r.height(), top = h * 0.06f;
        drawCentered(c, hs, w / 2f, top + hCap);
        float mSize;
        p.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        fit(p, "00", w * 0.34f);
        mSize = p.getTextSize();
        p.getTextBounds("00", 0, 2, r);
        float mBase = top + hCap + 24 * dp + r.height();
        p.setColor(mainA(235));
        drawCentered(c, ms, w / 2f, mBase);
        float pw = 120 * dp, ph = 40 * dp, py = mBase + 26 * dp;
        p.reset();
        p.setAntiAlias(true);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2 * dp);
        p.setColor(acc(Color.rgb(255, 190, 120)));
        rect.set(w / 2f - pw / 2f, py, w / 2f + pw / 2f, py + ph);
        c.drawRoundRect(rect, ph / 2f, ph / 2f, p);
        p.setStyle(Paint.Style.FILL);
        p.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        p.setTextSize(22 * dp);
        String tag = showSeconds ? two(Calendar.getInstance().get(Calendar.SECOND)) : (h24 ? "24H" : (Calendar.getInstance().get(Calendar.HOUR_OF_DAY) >= 12 ? "PM" : "AM"));
        drawCentered(c, tag, w / 2f, py + ph / 2f + 8 * dp);
        drawDate(c, w / 2f, py + ph + 40 * dp, 0.6f);
    }

    // 11 - two rings with a dot each: the outer one is the minute, the inner one the hour
    private void drawOrbit(Canvas c, int w, int h, String time, Calendar cal) {
        float cx = w / 2f, cy = h * 0.42f, r = w * 0.36f, r2 = r * 0.64f;
        float min = cal.get(Calendar.MINUTE) + cal.get(Calendar.SECOND) / 60f;
        float hour = (cal.get(Calendar.HOUR) % 12) + min / 60f;
        p.reset();
        p.setAntiAlias(true);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.5f * dp);
        p.setColor(mainA(60));
        c.drawCircle(cx, cy, r, p);
        c.drawCircle(cx, cy, r2, p);
        p.setStyle(Paint.Style.FILL);
        orbitDot(c, cx, cy, r, min * 6f, 9 * dp, acc(Color.rgb(120, 220, 205)));
        orbitDot(c, cx, cy, r2, hour * 30f, 7 * dp, acc(Color.rgb(255, 190, 120)));
        if (showSeconds) orbitDot(c, cx, cy, r * 1.12f, cal.get(Calendar.SECOND) * 6f, 4 * dp, acc(Color.WHITE));
        p.reset();
        p.setAntiAlias(true);
        p.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        fit(p, time, r2 * 1.25f);
        p.setColor(main);
        drawCentered(c, time, cx, cy + p.getTextSize() * 0.35f);
        drawDate(c, cx, cy + r + 56 * dp, 0.65f);
    }

    private void orbitDot(Canvas c, float cx, float cy, float r, float deg, float rad, int color) {
        double a = Math.toRadians(deg);
        float x = cx + (float) Math.sin(a) * r, y = cy - (float) Math.cos(a) * r;
        p.setColor(color);
        p.setShadowLayer(8 * dp, 0, 0, color);
        c.drawCircle(x, y, rad, p);
        p.clearShadowLayer();
    }
}
