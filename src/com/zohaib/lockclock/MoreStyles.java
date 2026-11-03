/*
 * Lock Clock - an always-on-display style clock for Android.
 * Copyright (C) 2026 Zohaib Baig
 *
 * This program is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, either version 3 of the
 * License, or (at your option) any later version. See the LICENSE file.
 */

package com.zohaib.lockclock;

import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.DashPathEffect;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PathMeasure;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;

import java.util.Calendar;
import java.util.Locale;
import java.util.Random;
import java.util.TimeZone;

/**
 * More clock styles, drawn on a canvas. All are white or one accent colour on black.
 * The first 14 are still (they redraw once a second), the rest move.
 */
final class MoreStyles {
    static final String[] NAMES = {"Segment", "Dot matrix", "Roman", "Bento", "Blueprint", "Typewriter",
            "Subway", "Pill", "Slash", "Grid", "Arc", "Fade", "Knot", "Brutal",
            "Breath", "Scan", "Drift", "Morph", "Rain", "Pendulum", "Tide", "Constellation", "Fluid",
            "Eclipse", "Glitch", "Ripple", "Spin", "Neon sign", "Compass", "Binary", "Smoke", "Prism", "Heartbeat"};

    /** Index of the first of these in the full style list. */
    static final int BASE = 12;

    static boolean animated(int i) { return i >= 14 || i == 5; }

    /** What the styles need to know about now. Filled in by the clock view before each draw. */
    static final class T {
        int w, h;
        float dp, t;
        int hour, hour12, hour24, minute, second;
        float secF;
        boolean h24, showSec;
        String hh, mm, ss, ampm, date, day, month, dayNum, zone;
        int zoneHours;
        int battery = -1;       // percent, -1 when unknown
        boolean charging;
        float storage;          // fraction of the phone storage in use
    }

    static void fill(T s, Calendar cal, boolean h24, boolean showSec, int w, int h, float dp, float t) {
        s.w = w;
        s.h = h;
        s.dp = dp;
        s.t = t;
        s.h24 = h24;
        s.showSec = showSec;
        s.hour24 = cal.get(Calendar.HOUR_OF_DAY);
        s.hour12 = s.hour24 % 12 == 0 ? 12 : s.hour24 % 12;
        s.hour = h24 ? s.hour24 : s.hour12;
        s.minute = cal.get(Calendar.MINUTE);
        s.second = cal.get(Calendar.SECOND);
        s.secF = s.second + cal.get(Calendar.MILLISECOND) / 1000f;
        s.hh = two(s.hour);
        s.mm = two(s.minute);
        s.ss = two(s.second);
        s.ampm = s.hour24 >= 12 ? "PM" : "AM";
        Locale l = Locale.getDefault();
        s.date = new java.text.SimpleDateFormat("EEE d MMMM", l).format(cal.getTime()).toUpperCase(l);
        s.day = new java.text.SimpleDateFormat("EEE", l).format(cal.getTime()).toUpperCase(l);
        s.month = new java.text.SimpleDateFormat("MMM", l).format(cal.getTime()).toUpperCase(l);
        s.dayNum = String.valueOf(cal.get(Calendar.DAY_OF_MONTH));
        TimeZone tz = cal.getTimeZone();
        String id = tz.getID();
        s.zone = (id.contains("/") ? id.substring(id.lastIndexOf('/') + 1) : id).replace('_', ' ').toUpperCase(l);
        s.zoneHours = tz.getOffset(cal.getTimeInMillis()) / 3600000;
    }

    private static String two(int v) { return v < 10 ? "0" + v : String.valueOf(v); }

    static final Paint P = new Paint(Paint.ANTI_ALIAS_FLAG);
    static final RectF R = new RectF();
    static final Path PATH = new Path();

    // The palette. Settings can replace the clock colour, the accents and the date/label colour.
    static int WHITE = Color.WHITE, TEXTC = Color.WHITE, ACC = 0, HH = 0, HM = 0, HS = 0;

    /** Hand colours from settings, or the style's own when none is chosen. */
    static int hourCol(int def) { return HH != 0 ? HH : def; }
    static int minCol(int def) { return HM != 0 ? HM : def; }
    static int secCol(int def) { return HS != 0 ? HS : def; }
    static int TEAL = 0xFF5EEAD4, CYAN = 0xFF7DE2FF, AMBER = 0xFFFFC857, MINT = 0xFFA6FFCB;

    static String[] ZONES = {"UTC", "", ""};

    /** 0 keeps a colour as the style draws it. */
    static void colors(int main, int accent, int text, int hourHand, int minHand, int secHand) {
        HH = hourHand;
        HM = minHand;
        HS = secHand;
        ACC = accent;
        WHITE = main != 0 ? main : Color.WHITE;
        TEXTC = text != 0 ? text : WHITE;
        TEAL = accent != 0 ? accent : 0xFF5EEAD4;
        CYAN = accent != 0 ? accent : 0xFF7DE2FF;
        AMBER = accent != 0 ? accent : 0xFFFFC857;
        MINT = accent != 0 ? accent : 0xFFA6FFCB;
    }

    static int a(int color, float alpha) {
        return Color.argb(Math.max(0, Math.min(255, (int) (alpha * 255))), Color.red(color), Color.green(color), Color.blue(color));
    }

    static void reset() { P.reset(); P.setAntiAlias(true); }

    static void font(String name, int style, float size, int color) {
        reset();
        P.setTypeface(Typeface.create(name, style));
        P.setTextSize(size);
        P.setColor(color);
    }

    static float width(String s) { return P.measureText(s); }

    /** Text centred on cx with the given baseline. */
    static void text(Canvas c, String s, float cx, float base, String name, int style, float size, int color) {
        font(name, style, size, color);
        c.drawText(s, cx - width(s) / 2f, base, P);
    }

    static void textL(Canvas c, String s, float x, float base, String name, int style, float size, int color) {
        font(name, style, size, color);
        c.drawText(s, x, base, P);
    }

    /** The biggest size (up to max) at which s fits in the given width. */
    static float fit(String s, String name, int style, float width, float max) {
        font(name, style, 100f, WHITE);
        return Math.min(max, 100f * width / Math.max(1f, width(s)));
    }

    static void label(Canvas c, T s, String str, float cx, float y, float alpha) {
        font("sans-serif-light", Typeface.NORMAL, 10 * s.dp, a(TEXTC, alpha));
        P.setLetterSpacing(0.3f);
        c.drawText(str, cx - width(str) / 2f, y, P);
    }

    static void dateLine(Canvas c, T s, float cx, float y, float alpha) {
        font("sans-serif-light", Typeface.NORMAL, 15 * s.dp, a(TEXTC, alpha));
        P.setLetterSpacing(0.12f);
        c.drawText(s.date, cx - width(s.date) / 2f, y, P);
    }

    static String time(T s) { return s.hh + ":" + s.mm; }

    static void draw(Canvas c, int i, T s) {
        switch (i) {
            case 0: segment(c, s); break;
            case 1: dotMatrix(c, s); break;
            case 2: roman(c, s); break;
            case 3: bento(c, s); break;
            case 4: blueprint(c, s); break;
            case 5: typewriter(c, s); break;
            case 6: subway(c, s); break;
            case 7: pill(c, s); break;
            case 8: slash(c, s); break;
            case 9: grid(c, s); break;
            case 10: arc(c, s); break;
            case 11: fade(c, s); break;
            case 12: knot(c, s); break;
            case 13: brutal(c, s); break;
            case 14: breath(c, s); break;
            case 15: scan(c, s); break;
            case 16: drift(c, s); break;
            case 17: morph(c, s); break;
            case 18: rain(c, s); break;
            case 19: pendulum(c, s); break;
            case 20: tide(c, s); break;
            case 21: constellation(c, s); break;
            case 22: fluid(c, s); break;
            case 23: eclipse(c, s); break;
            case 24: glitch(c, s); break;
            case 25: ripple(c, s); break;
            case 26: spin(c, s); break;
            case 27: neon(c, s); break;
            case 28: compass(c, s); break;
            case 29: binary(c, s); break;
            case 30: smoke(c, s); break;
            case 31: prism(c, s); break;
            default: heartbeat(c, s); break;
        }
    }

    // ---- still styles -------------------------------------------------------------------

    private static final String[] SEGS = {"1110111", "0010010", "1011101", "1011011", "0111010",
            "1101011", "1101111", "1010010", "1111111", "1111011"};

    /** Seven-segment LED digits: top, top-left, top-right, middle, bottom-left, bottom-right, bottom. */
    private static void segment(Canvas c, T s) {
        String digits = s.hh + s.mm + (s.showSec ? s.ss : "");
        int pairs = digits.length() / 2;
        float total = s.w * 0.88f;
        float dw = total / (2 * pairs + 0.22f * pairs + 0.74f * (pairs - 1));
        float dh = dw * 1.8f, th = dw * 0.15f, g = dw * 0.22f, colon = dw * 0.3f;
        float x = (s.w - total) / 2f, y = s.h * 0.40f - dh / 2f;
        for (int k = 0; k < digits.length(); k++) {
            if (k > 0 && k % 2 == 0) { // colon between pairs
                boolean on = s.second % 2 == 0 || !s.showSec;
                reset();
                P.setColor(on ? TEAL : a(TEAL, 0.15f));
                if (on) P.setShadowLayer(8 * s.dp, 0, 0, TEAL);
                float cx = x + g + colon / 2f;
                c.drawCircle(cx, y + dh * 0.34f, th * 0.75f, P);
                c.drawCircle(cx, y + dh * 0.66f, th * 0.75f, P);
                x += colon + 2 * g;
            }
            segDigit(c, s, digits.charAt(k) - '0', x, y, dw, dh, th);
            x += dw + (k % 2 == 0 ? g : 0);
        }
        dateLine(c, s, s.w / 2f, y + dh + 52 * s.dp, 0.6f);
    }

    private static void segDigit(Canvas c, T s, int d, float x, float y, float dw, float dh, float th) {
        String m = SEGS[Math.max(0, Math.min(9, d))];
        float mid = y + dh / 2f, r = th / 2f;
        float[][] box = {
                {x + th, y, x + dw - th, y + th},
                {x, y + th * 0.6f, x + th, mid - th * 0.6f},
                {x + dw - th, y + th * 0.6f, x + dw, mid - th * 0.6f},
                {x + th, mid - th / 2f, x + dw - th, mid + th / 2f},
                {x, mid + th * 0.6f, x + th, y + dh - th * 0.6f},
                {x + dw - th, mid + th * 0.6f, x + dw, y + dh - th * 0.6f},
                {x + th, y + dh - th, x + dw - th, y + dh}};
        for (int k = 0; k < 7; k++) {
            boolean on = m.charAt(k) == '1';
            reset();
            P.setColor(on ? TEAL : a(WHITE, 0.07f));
            if (on) P.setShadowLayer(8 * s.dp, 0, 0, TEAL);
            R.set(box[k][0], box[k][1], box[k][2], box[k][3]);
            c.drawRoundRect(R, r, r, P);
        }
    }

    static final int[][] GLYPH = {
            {14, 17, 19, 21, 25, 17, 14}, {4, 12, 4, 4, 4, 4, 14}, {14, 17, 1, 6, 8, 16, 31},
            {31, 2, 4, 2, 1, 17, 14}, {2, 6, 10, 18, 31, 2, 2}, {31, 16, 30, 1, 1, 17, 14},
            {6, 8, 16, 30, 17, 17, 14}, {31, 1, 2, 4, 8, 8, 8}, {14, 17, 17, 14, 17, 17, 14},
            {14, 17, 17, 15, 1, 2, 12}, {0, 4, 4, 0, 4, 4, 0}};

    /** 5x7 dot-matrix digits, and a row of 24 dots whose lit one walks with the seconds. */
    private static void dotMatrix(Canvas c, T s) {
        String str = time(s);
        float cell = s.w * 0.84f / 29f, r = cell * 0.36f;
        float x0 = (s.w - 29 * cell) / 2f + cell / 2f, y0 = s.h * 0.30f;
        reset();
        for (int k = 0; k < str.length(); k++) {
            int[] g = GLYPH[str.charAt(k) == ':' ? 10 : str.charAt(k) - '0'];
            for (int row = 0; row < 7; row++) {
                for (int col = 0; col < 5; col++) {
                    boolean on = (g[row] >> (4 - col) & 1) == 1;
                    P.setColor(on ? WHITE : a(WHITE, 0.07f));
                    if (on) P.setShadowLayer(4 * s.dp, 0, 0, a(WHITE, 0.6f));
                    else P.clearShadowLayer();
                    c.drawCircle(x0 + (k * 6 + col) * cell, y0 + row * cell, r, P);
                }
            }
        }
        P.clearShadowLayer();
        float by = y0 + 7 * cell + 34 * s.dp, step = s.w * 0.6f / 23f, bx = (s.w - s.w * 0.6f) / 2f;
        for (int k = 0; k < 24; k++) {
            P.setColor(k == s.second % 24 ? TEAL : a(WHITE, 0.18f));
            c.drawCircle(bx + k * step, by, k == s.second % 24 ? 3 * s.dp : 2 * s.dp, P);
        }
        dateLine(c, s, s.w / 2f, by + 52 * s.dp, 0.55f);
    }

    private static final String[] ROMAN = {"XII", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X", "XI"};

    /** A dial with Roman numerals and two slim hands. */
    private static void roman(Canvas c, T s) {
        float cx = s.w / 2f, cy = s.h * 0.40f, r = s.w * 0.36f;
        reset();
        P.setStyle(Paint.Style.STROKE);
        P.setStrokeWidth(1.2f * s.dp);
        P.setColor(a(WHITE, 0.12f));
        c.drawCircle(cx, cy, r * 1.14f, P);
        for (int k = 0; k < 12; k++) {
            double ang = Math.toRadians(k * 30);
            float px = cx + (float) Math.sin(ang) * r, py = cy - (float) Math.cos(ang) * r;
            font("serif", Typeface.NORMAL, 15 * s.dp, a(AMBER, 0.8f));
            c.drawText(ROMAN[k], px - width(ROMAN[k]) / 2f, py + 5 * s.dp, P);
        }
        float min = s.minute + s.second / 60f, hour = (s.hour24 % 12) + min / 60f;
        reset();
        P.setStrokeCap(Paint.Cap.ROUND);
        P.setStyle(Paint.Style.STROKE);
        P.setColor(hourCol(WHITE));
        P.setStrokeWidth(4.5f * s.dp);
        line(c, cx, cy, hour * 30f, r * 0.50f);
        P.setColor(minCol(AMBER));
        P.setStrokeWidth(2.5f * s.dp);
        line(c, cx, cy, min * 6f, r * 0.76f);
        P.setStyle(Paint.Style.FILL);
        P.setColor(WHITE);
        c.drawCircle(cx, cy, 5 * s.dp, P);
        dateLine(c, s, cx, cy + r * 1.14f + 48 * s.dp, 0.55f);
    }

    static void line(Canvas c, float cx, float cy, float deg, float len) {
        double a = Math.toRadians(deg);
        c.drawLine(cx, cy, cx + (float) Math.sin(a) * len, cy - (float) Math.cos(a) * len, P);
    }

    private static void box(Canvas c, T s, float x, float y, float w, float h, int fill, int stroke) {
        reset();
        R.set(x, y, x + w, y + h);
        float r = 14 * s.dp;
        P.setColor(fill);
        c.drawRoundRect(R, r, r, P);
        if (stroke != 0) {
            P.setStyle(Paint.Style.STROKE);
            P.setStrokeWidth(1.2f * s.dp);
            P.setColor(stroke);
            c.drawRoundRect(R, r, r, P);
        }
    }

    /** Rounded tiles: hour, colon, minute, and AM/PM or seconds, with the date in two tiles below. */
    private static void bento(Canvas c, T s) {
        float bw = s.w * 0.2f, bh = bw * 1.05f, gap = s.w * 0.025f, cw = bw * 0.5f, ew = bw * 0.78f;
        float total = bw + gap + cw + gap + bw + gap + ew;
        float x = (s.w - total) / 2f, y = s.h * 0.33f - bh / 2f;
        int line = a(WHITE, 0.1f), fill = 0xFF111111;
        box(c, s, x, y, bw, bh, fill, line);
        text(c, s.hh, x + bw / 2f, y + bh / 2f + 11 * s.dp, "sans-serif", Typeface.BOLD, 34 * s.dp, TEAL);
        x += bw + gap;
        box(c, s, x, y, cw, bh, fill, a(WHITE, 0.05f));
        text(c, ":", x + cw / 2f, y + bh / 2f + 9 * s.dp, "sans-serif-light", Typeface.NORMAL, 28 * s.dp, a(WHITE, 0.5f));
        x += cw + gap;
        box(c, s, x, y, bw, bh, fill, line);
        text(c, s.mm, x + bw / 2f, y + bh / 2f + 11 * s.dp, "sans-serif", Typeface.BOLD, 34 * s.dp, TEAL);
        x += bw + gap;
        box(c, s, x, y, ew, bh, WHITE, 0);
        text(c, s.showSec ? s.ss : s.ampm, x + ew / 2f, y + bh / 2f + 6 * s.dp, "sans-serif", Typeface.BOLD, 15 * s.dp, Color.BLACK);
        float sw = total / 2f - gap / 2f, sy = y + bh + gap, sh = 40 * s.dp, sx = (s.w - total) / 2f;
        box(c, s, sx, sy, sw, sh, fill, a(WHITE, 0.06f));
        text(c, s.month + " " + s.dayNum, sx + sw / 2f, sy + sh / 2f + 5 * s.dp, "sans-serif-light", Typeface.NORMAL, 14 * s.dp, a(WHITE, 0.7f));
        box(c, s, sx + sw + gap, sy, sw, sh, fill, a(WHITE, 0.06f));
        text(c, s.day, sx + sw + gap + sw / 2f, sy + sh / 2f + 5 * s.dp, "sans-serif-light", Typeface.NORMAL, 14 * s.dp, a(WHITE, 0.7f));
    }

    /** A drafting sheet: faint grid, crosshair, circle and a monospaced readout. */
    private static void blueprint(Canvas c, T s) {
        float cx = s.w / 2f, cy = s.h * 0.40f, step = 16 * s.dp;
        reset();
        P.setStrokeWidth(1f);
        P.setColor(a(WHITE, 0.05f));
        for (float x = cx % step; x < s.w; x += step) c.drawLine(x, cy - 190 * s.dp, x, cy + 190 * s.dp, P);
        for (float y = cy % step; y < cy + 190 * s.dp; y += step) if (y > cy - 190 * s.dp) c.drawLine(0, y, s.w, y, P);
        P.setColor(a(WHITE, 0.14f));
        c.drawLine(cx, cy - 190 * s.dp, cx, cy + 190 * s.dp, P);
        c.drawLine(0, cy, s.w, cy, P);
        P.setStyle(Paint.Style.STROKE);
        c.drawCircle(cx, cy, 82 * s.dp, P);
        P.setColor(a(CYAN, 0.7f));
        R.set(cx - 5 * s.dp, cy - 5 * s.dp, cx + 5 * s.dp, cy + 5 * s.dp);
        c.drawRect(R, P);
        String pos = "X: " + s.hh + "." + s.mm + "   Y: " + s.ss + ".00";
        text(c, pos, cx, cy - 46 * s.dp, "monospace", Typeface.NORMAL, 11 * s.dp, a(WHITE, 0.4f));
        String t = s.showSec ? time(s) + ":" + s.ss : time(s);
        text(c, t, cx, cy + 18 * s.dp, "monospace", Typeface.NORMAL, fit(t, "monospace", Typeface.NORMAL, s.w * 0.62f, 50 * s.dp), CYAN);
        String utc = "UTC" + (s.zoneHours >= 0 ? "+" : "") + s.zoneHours;
        text(c, utc + "   REF OLED-01", cx, cy + 56 * s.dp, "monospace", Typeface.NORMAL, 11 * s.dp, a(WHITE, 0.45f));
        text(c, "[" + (s.minute * 2 + s.second) + "," + s.hour24 * 10 + "]  SCALE 1:1", cx, cy + 160 * s.dp, "monospace", Typeface.NORMAL, 10 * s.dp, a(WHITE, 0.25f));
    }

    /** A terminal prompt with a blinking cursor. */
    private static void typewriter(Canvas c, T s) {
        float x = s.w * 0.12f, y = s.h * 0.30f;
        reset();
        P.setColor(0xFF22C55E);
        c.drawCircle(x + 4 * s.dp, y - 4 * s.dp, 4 * s.dp, P);
        textL(c, "user@aod:~$ date", x + 18 * s.dp, y, "monospace", Typeface.NORMAL, 12 * s.dp, a(WHITE, 0.45f));
        String t = s.showSec ? time(s) + ":" + s.ss : time(s);
        float size = fit(t, "monospace", Typeface.NORMAL, s.w * 0.7f, 46 * s.dp);
        textL(c, t, x, y + size * 1.25f, "monospace", Typeface.NORMAL, size, TEAL);
        float tw = width(t);
        if ((int) (s.t * 2) % 2 == 0) {
            reset();
            P.setColor(TEAL);
            c.drawRect(x + tw + 6 * s.dp, y + size * 1.25f - size * 0.8f, x + tw + 6 * s.dp + size * 0.5f, y + size * 1.25f + 4 * s.dp, P);
        }
        textL(c, "tty1  " + s.day + " " + s.month + " " + s.dayNum + "  " + s.ampm.toLowerCase(), x, y + size * 1.25f + 34 * s.dp,
                "monospace", Typeface.NORMAL, 11 * s.dp, a(WHITE, 0.3f));
        reset();
        P.setColor(a(WHITE, 0.08f));
        c.drawRect(x, y + size * 1.25f + 52 * s.dp, s.w - x, y + size * 1.25f + 53 * s.dp, P);
    }

    /** A transit sign: line badge, "next stop" minutes and a segment bar. */
    private static void subway(Canvas c, T s) {
        float bw = s.w * 0.6f, x = (s.w - bw) / 2f, y = s.h * 0.24f, r = 25 * s.dp;
        reset();
        P.setColor(AMBER);
        c.drawCircle(x + r, y + r, r, P);
        text(c, String.valueOf(s.hour), x + r, y + r + 8 * s.dp, "sans-serif", Typeface.BOLD, 22 * s.dp, Color.BLACK);
        textL(c, "LINE", x + 2 * r + 14 * s.dp, y + 14 * s.dp, "monospace", Typeface.NORMAL, 10 * s.dp, a(WHITE, 0.4f));
        textL(c, "EXPRESS  " + s.ampm, x + 2 * r + 14 * s.dp, y + 36 * s.dp, "sans-serif", Typeface.BOLD, 14 * s.dp, WHITE);
        reset();
        P.setColor(AMBER);
        R.set(x + 2 * r + 14 * s.dp, y + 46 * s.dp, x + 2 * r + 14 * s.dp + 96 * s.dp, y + 49 * s.dp);
        c.drawRoundRect(R, 2 * s.dp, 2 * s.dp, P);
        float y2 = y + 2 * r + 36 * s.dp;
        reset();
        P.setColor(a(WHITE, 0.6f));
        c.drawCircle(x + 4 * s.dp, y2 - 4 * s.dp, 4 * s.dp, P);
        textL(c, "NEXT STOP", x + 16 * s.dp, y2, "monospace", Typeface.NORMAL, 10 * s.dp, a(WHITE, 0.4f));
        textL(c, s.mm, x, y2 + 62 * s.dp, "sans-serif-black", Typeface.NORMAL, 64 * s.dp, WHITE);
        font("sans-serif-black", Typeface.NORMAL, 64 * s.dp, WHITE);
        textL(c, "MIN  " + s.day, x + width(s.mm) + 12 * s.dp, y2 + 62 * s.dp, "sans-serif", Typeface.NORMAL, 12 * s.dp, a(WHITE, 0.45f));
        float segW = (bw - 7 * 4 * s.dp) / 8f;
        for (int k = 0; k < 8; k++) {
            reset();
            P.setColor(k < s.second % 8 + 1 ? AMBER : a(WHITE, 0.12f));
            R.set(x + k * (segW + 4 * s.dp), y2 + 86 * s.dp, x + k * (segW + 4 * s.dp) + segW, y2 + 90 * s.dp);
            c.drawRoundRect(R, 2 * s.dp, 2 * s.dp, P);
        }
    }

    /** Hour and minute in two pills, with small tags under them. */
    private static void pill(Canvas c, T s) {
        float ph = 64 * s.dp, pw = s.w * 0.3f, gap = 14 * s.dp, y = s.h * 0.32f - ph / 2f;
        float x = (s.w - 2 * pw - gap) / 2f;
        reset();
        R.set(x, y, x + pw, y + ph);
        P.setColor(TEAL);
        c.drawRoundRect(R, ph / 2f, ph / 2f, P);
        text(c, s.hh, x + pw / 2f, y + ph / 2f + 12 * s.dp, "sans-serif-black", Typeface.NORMAL, 36 * s.dp, Color.BLACK);
        reset();
        R.set(x + pw + gap, y, x + 2 * pw + gap, y + ph);
        P.setColor(0xFF111111);
        c.drawRoundRect(R, ph / 2f, ph / 2f, P);
        P.setStyle(Paint.Style.STROKE);
        P.setStrokeWidth(1.4f * s.dp);
        P.setColor(a(WHITE, 0.18f));
        c.drawRoundRect(R, ph / 2f, ph / 2f, P);
        text(c, s.mm, x + pw + gap + pw / 2f, y + ph / 2f + 12 * s.dp, "sans-serif-light", Typeface.NORMAL, 36 * s.dp, WHITE);
        float ty = y + ph + 20 * s.dp, th = 30 * s.dp;
        reset();
        R.set(x, ty, x + pw * 0.5f, ty + th);
        P.setColor(WHITE);
        c.drawRoundRect(R, th / 2f, th / 2f, P);
        text(c, s.ampm, x + pw * 0.25f, ty + th / 2f + 5 * s.dp, "sans-serif", Typeface.BOLD, 12 * s.dp, Color.BLACK);
        String tag = s.day + "  " + s.ss;
        float tw = Math.max(pw * 0.9f, 80 * s.dp);
        reset();
        R.set(x + pw * 0.5f + gap, ty, x + pw * 0.5f + gap + tw, ty + th);
        P.setColor(0xFF111111);
        c.drawRoundRect(R, th / 2f, th / 2f, P);
        text(c, tag, x + pw * 0.5f + gap + tw / 2f, ty + th / 2f + 5 * s.dp, "sans-serif", Typeface.NORMAL, 12 * s.dp, a(WHITE, 0.6f));
    }

    /** "10 / 42": a heavy hour, a faint slash and a light minute. */
    private static void slash(Canvas c, T s) {
        float size = fit("00", "sans-serif-black", Typeface.NORMAL, s.w * 0.34f, 150 * s.dp);
        float cx = s.w / 2f, base = s.h * 0.40f + size * 0.35f;
        text(c, s.hh, cx - s.w * 0.25f, base, "sans-serif-black", Typeface.NORMAL, size, TEAL);
        text(c, s.mm, cx + s.w * 0.25f, base, "sans-serif-light", Typeface.NORMAL, size, a(WHITE, 0.85f));
        c.save();
        c.rotate(-18f, cx, base - size * 0.3f);
        text(c, "/", cx, base, "sans-serif-thin", Typeface.NORMAL, size * 1.15f, a(WHITE, 0.25f));
        c.restore();
        label(c, s, "SLASH  " + s.month + "  " + (s.showSec ? s.ss : s.ampm), cx, base + 52 * s.dp, 0.4f);
    }

    /** Swiss hairlines, corner marks and a thin seconds line under the time. */
    private static void grid(Canvas c, T s) {
        float cx = s.w / 2f, cy = s.h * 0.40f, hw = s.w * 0.4f, hh = 120 * s.dp;
        reset();
        P.setColor(a(WHITE, 0.07f));
        for (int k = -2; k <= 2; k++) {
            c.drawRect(cx + k * 40 * s.dp, cy - hh, cx + k * 40 * s.dp + 1, cy + hh, P);
            c.drawRect(cx - hw, cy + k * 24 * s.dp, cx + hw, cy + k * 24 * s.dp + 1, P);
        }
        P.setStyle(Paint.Style.STROKE);
        P.setStrokeWidth(1.2f * s.dp);
        P.setColor(a(WHITE, 0.2f));
        float m = 14 * s.dp, ex = hw, ey = hh;
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sy = -1; sy <= 1; sy += 2) {
                float px = cx + sx * ex, py = cy + sy * ey;
                c.drawLine(px, py, px - sx * m, py, P);
                c.drawLine(px, py, px, py - sy * m, P);
            }
        }
        text(c, "GRID  " + s.day, cx, cy - 56 * s.dp, "monospace", Typeface.NORMAL, 10 * s.dp, a(WHITE, 0.3f));
        String hs = s.hh, ms = s.mm;
        float size = fit("00:00", "sans-serif-light", Typeface.NORMAL, s.w * 0.62f, 80 * s.dp);
        font("sans-serif-light", Typeface.NORMAL, size, WHITE);
        float tw = width("00:00");
        float x = cx - tw / 2f, base = cy + size * 0.32f;
        textL(c, hs, x, base, "sans-serif-light", Typeface.NORMAL, size, TEAL);
        font("sans-serif-light", Typeface.NORMAL, size, WHITE);
        float hw2 = width("00");
        textL(c, ":", x + hw2, base, "sans-serif-light", Typeface.NORMAL, size, a(WHITE, 0.25f));
        font("sans-serif-light", Typeface.NORMAL, size, WHITE);
        textL(c, ms, x + width("00:"), base, "sans-serif-light", Typeface.NORMAL, size, WHITE);
        reset();
        float bw = 96 * s.dp, by = base + 24 * s.dp;
        P.setColor(a(WHITE, 0.12f));
        c.drawRect(cx - bw / 2f, by, cx + bw / 2f, by + 1.5f * s.dp, P);
        P.setColor(TEAL);
        c.drawRect(cx - bw / 2f, by, cx - bw / 2f + bw * (s.secF / 60f), by + 1.5f * s.dp, P);
    }

    /** The time bent over a half circle. */
    private static void arc(Canvas c, T s) {
        float cx = s.w / 2f, cy = s.h * 0.42f, r = s.w * 0.31f;
        reset();
        P.setStyle(Paint.Style.STROKE);
        P.setStrokeWidth(1.2f * s.dp);
        P.setColor(a(WHITE, 0.12f));
        P.setPathEffect(new DashPathEffect(new float[]{2 * s.dp, 7 * s.dp}, 0));
        c.drawCircle(cx, cy, r, P);
        String t = s.hh + " : " + s.mm;
        bent(c, s, t, cx, cy, r, 34 * s.dp, "monospace", Typeface.BOLD, TEAL, 0.14f);
        bent(c, s, s.ampm + "  " + s.day + (s.showSec ? "  " + s.ss : ""), cx, cy, r * 0.74f, 13 * s.dp, "monospace", Typeface.NORMAL, a(WHITE, 0.4f), 0.3f);
        reset();
        P.setColor(TEAL);
        c.drawCircle(cx, cy, 3 * s.dp, P);
        dateLine(c, s, cx, cy + r + 60 * s.dp, 0.5f);
    }

    private static void bent(Canvas c, T s, String str, float cx, float cy, float r, float size, String name, int style, int color, float spacing) {
        PATH.reset();
        R.set(cx - r, cy - r, cx + r, cy + r);
        PATH.addArc(R, 180, 180);
        font(name, style, size, color);
        P.setLetterSpacing(spacing);
        float len = new PathMeasure(PATH, false).getLength();
        c.drawTextOnPath(str, PATH, (len - width(str)) / 2f, -4 * s.dp, P);
    }

    /** Ghost copies trailing behind the time. */
    private static void fade(Canvas c, T s) {
        String t = time(s);
        float size = fit(t, "sans-serif-black", Typeface.NORMAL, s.w * 0.78f, 120 * s.dp);
        float cx = s.w / 2f, base = s.h * 0.40f + size * 0.35f;
        float[] al = {0.07f, 0.13f, 0.24f, 0.42f};
        for (int k = 0; k < 4; k++) {
            text(c, t, cx + (3 - k) * -3.5f * s.dp, base + (3 - k) * -2.5f * s.dp, "sans-serif", Typeface.BOLD, size, a(TEAL, al[k]));
        }
        font("sans-serif-black", Typeface.NORMAL, size, WHITE);
        P.setShadowLayer(14 * s.dp, 0, 0, a(TEAL, 0.4f));
        c.drawText(t, cx - width(t) / 2f, base, P);
        label(c, s, "DEPTH  " + (s.showSec ? s.ss + "s" : s.day), cx, base + 54 * s.dp, 0.3f);
    }

    /** A bold hour and an outlined minute overlapping around a ring. */
    private static void knot(Canvas c, T s) {
        float size = fit("00", "sans-serif-black", Typeface.NORMAL, s.w * 0.44f, 160 * s.dp);
        float cx = s.w / 2f, base = s.h * 0.40f + size * 0.35f, off = s.w * 0.18f;
        text(c, s.hh, cx - off, base, "sans-serif-black", Typeface.NORMAL, size, a(WHITE, 0.85f));
        font("sans-serif-light", Typeface.NORMAL, size, TEAL);
        P.setStyle(Paint.Style.STROKE);
        P.setStrokeWidth(1.6f * s.dp);
        c.drawText(s.mm, cx + off - width(s.mm) / 2f, base, P);
        reset();
        P.setStyle(Paint.Style.STROKE);
        P.setStrokeWidth(1.4f * s.dp);
        P.setColor(a(TEAL, 0.5f));
        c.drawCircle(cx, base - size * 0.3f, 34 * s.dp, P);
        label(c, s, "KNOT  " + (s.showSec ? s.ss + "s" : s.ampm), cx, base + 56 * s.dp, 0.3f);
    }

    /** Heavy type, left aligned: a tag, the hour solid and the minute in outline. */
    private static void brutal(Canvas c, T s) {
        float x = s.w * 0.12f, y = s.h * 0.18f;
        font("sans-serif", Typeface.BOLD, 11 * s.dp, Color.BLACK);
        P.setLetterSpacing(0.15f);
        float tw = width(s.zone);
        reset();
        P.setColor(WHITE);
        R.set(x, y, x + tw + 16 * s.dp, y + 22 * s.dp);
        c.drawRect(R, P);
        font("sans-serif", Typeface.BOLD, 11 * s.dp, Color.BLACK);
        P.setLetterSpacing(0.15f);
        c.drawText(s.zone, x + 8 * s.dp, y + 15 * s.dp, P);
        textL(c, "BRUTAL / " + s.day, x + tw + 28 * s.dp, y + 15 * s.dp, "monospace", Typeface.NORMAL, 11 * s.dp, a(WHITE, 0.3f));
        float size = 118 * s.dp, base = y + 40 * s.dp + size * 0.78f;
        font("sans-serif-black", Typeface.NORMAL, size, TEAL);
        P.setLetterSpacing(-0.06f);
        c.drawText(s.hh, x, base, P);
        font("sans-serif-black", Typeface.NORMAL, size, WHITE);
        P.setLetterSpacing(-0.06f);
        P.setStyle(Paint.Style.STROKE);
        P.setStrokeWidth(1.6f * s.dp);
        c.drawText(s.mm, x, base + size * 0.82f, P);
        reset();
        P.setColor(WHITE);
        c.drawRect(x, base + size * 0.82f + 30 * s.dp, x + 34 * s.dp, base + size * 0.82f + 32 * s.dp, P);
        textL(c, s.ampm + "  " + s.ss + " SEC", x + 46 * s.dp, base + size * 0.82f + 36 * s.dp, "monospace", Typeface.NORMAL, 12 * s.dp, a(WHITE, 0.6f));
    }

    // ---- moving styles ------------------------------------------------------------------

    private static final float TAU = (float) (Math.PI * 2);

    private static void centred(Canvas c, T s, float cy, float size, String name, int style, int color) {
        text(c, time(s), s.w / 2f, cy + size * 0.35f, name, style, size, color);
    }

    /** Two rings that swell and settle around the time. */
    private static void breath(Canvas c, T s) {
        float cx = s.w / 2f, cy = s.h * 0.40f, ph = (float) Math.sin(s.t * TAU / 2.2f) * 0.5f + 0.5f;
        reset();
        P.setStyle(Paint.Style.STROKE);
        P.setStrokeWidth(1.5f * s.dp);
        P.setColor(a(TEAL, 0.18f + 0.18f * ph));
        c.drawCircle(cx, cy, (88 + 8 * ph) * s.dp, P);
        P.setColor(a(WHITE, 0.12f * (1f - ph) + 0.05f));
        c.drawCircle(cx, cy, (66 + 6 * (1f - ph)) * s.dp, P);
        centred(c, s, cy, fit("00:00", "sans-serif-light", Typeface.NORMAL, 120 * s.dp, 60 * s.dp), "sans-serif-light", Typeface.NORMAL, TEAL);
        label(c, s, "BREATH", cx, cy + 128 * s.dp, 0.3f);
    }

    /** A dim time with a bright band sweeping down through it. */
    private static void scan(Canvas c, T s) {
        float cx = s.w / 2f, cy = s.h * 0.40f, size = fit("00:00", "sans-serif-light", Typeface.NORMAL, s.w * 0.7f, 76 * s.dp);
        String t = time(s);
        centred(c, s, cy, size, "sans-serif-light", Typeface.NORMAL, a(TEAL, 0.35f));
        float top = cy - size * 0.55f, span = size * 1.2f + 48 * s.dp;
        float band = top - 24 * s.dp + span * ((s.t / 2.8f) % 1f);
        c.save();
        c.clipRect(0, band, s.w, band + 28 * s.dp);
        centred(c, s, cy, size, "sans-serif-light", Typeface.NORMAL, WHITE);
        c.restore();
        reset();
        P.setColor(a(WHITE, 0.1f));
        c.drawRect(cx - 48 * s.dp, cy + size * 0.9f, cx + 48 * s.dp, cy + size * 0.9f + 1.5f * s.dp, P);
        P.setColor(TEAL);
        c.drawRect(cx - 48 * s.dp, cy + size * 0.9f, cx - 48 * s.dp + 96 * s.dp * s.secF / 60f, cy + size * 0.9f + 1.5f * s.dp, P);
    }

    private static final Random RND = new Random(7);
    private static final float[][] DUST = new float[24][5];

    static {
        for (float[] d : DUST) {
            d[0] = RND.nextFloat();
            d[1] = 0.25f + RND.nextFloat() * 0.5f;
            d[2] = RND.nextFloat() * 4f;
            d[3] = 1f + RND.nextFloat() * 2f;
            d[4] = 6f + RND.nextFloat() * 6f;
        }
    }

    /** Specks of dust rising past the time. */
    private static void drift(Canvas c, T s) {
        reset();
        for (float[] d : DUST) {
            float p = ((s.t + d[2]) / d[4]) % 1f;
            P.setColor(a(CYAN, 0.6f * (1f - p)));
            c.drawCircle(d[0] * s.w + 12 * s.dp * p, d[1] * s.h * 0.85f - 90 * s.dp * p, d[3] * s.dp, P);
        }
        centred(c, s, s.h * 0.40f, fit("00:00", "sans-serif-light", Typeface.NORMAL, s.w * 0.7f, 74 * s.dp), "sans-serif-light", Typeface.NORMAL, WHITE);
    }

    /** A soft glowing ribbon that wanders behind the time. */
    private static void morph(Canvas c, T s) {
        float cx = s.w / 2f, cy = s.h * 0.40f;
        reset();
        P.setStyle(Paint.Style.STROKE);
        P.setStrokeCap(Paint.Cap.ROUND);
        P.setStrokeWidth(46 * s.dp);
        P.setColor(a(CYAN, 0.28f));
        P.setMaskFilter(new BlurMaskFilter(20 * s.dp, BlurMaskFilter.Blur.NORMAL));
        PATH.reset();
        for (float y = cy - 190 * s.dp; y <= cy + 190 * s.dp; y += 12 * s.dp) {
            float u = y / s.dp;
            float x = cx + ((float) Math.sin(u * 0.03f + s.t * 0.9f) * 60 + (float) Math.cos(u * 0.017f + s.t * 0.5f) * 30) * s.dp;
            if (y == cy - 190 * s.dp) PATH.moveTo(x, y); else PATH.lineTo(x, y);
        }
        c.drawPath(PATH, P);
        centred(c, s, cy, fit("00:00", "sans-serif-light", Typeface.NORMAL, s.w * 0.62f, 66 * s.dp), "sans-serif-light", Typeface.NORMAL, WHITE);
    }

    private static final String[] BITS = new String[40];

    static {
        Random r = new Random(3);
        for (int k = 0; k < BITS.length; k++) {
            StringBuilder b = new StringBuilder();
            for (int j = 0; j < 22; j++) b.append(r.nextBoolean() ? "1 " : "0 ");
            BITS[k] = b.toString();
        }
    }

    /** Columns of digits falling behind a dark capsule with the time. */
    private static void rain(Canvas c, T s) {
        font("monospace", Typeface.NORMAL, 11 * s.dp, MINT);
        for (int col = 0; col < 12; col++) {
            float x = s.w * (0.05f + col * 0.082f);
            float dur = 2.6f + (col * 7 % 5) * 0.5f, delay = (col * 13 % 7) * 0.4f;
            float p = ((s.t + delay) / dur) % 1f;
            float y0 = -s.h * 0.2f + p * s.h * 1.1f;
            for (int k = 0; k < 9; k++) {
                P.setColor(a(MINT, 0.05f + k * 0.035f));
                c.drawText(String.valueOf((col * 3 + k * 5 + (int) (s.t * 2)) % 10), x, y0 + k * 15 * s.dp, P);
            }
        }
        float cy = s.h * 0.40f, size = 40 * s.dp;
        String t = time(s);
        font("monospace", Typeface.BOLD, size, MINT);
        float tw = width(t);
        reset();
        R.set(s.w / 2f - tw / 2f - 26 * s.dp, cy - size, s.w / 2f + tw / 2f + 26 * s.dp, cy + size * 0.6f);
        P.setColor(a(Color.BLACK, 0.75f));
        c.drawRoundRect(R, 30 * s.dp, 30 * s.dp, P);
        P.setStyle(Paint.Style.STROKE);
        P.setStrokeWidth(1.2f * s.dp);
        P.setColor(a(WHITE, 0.12f));
        c.drawRoundRect(R, 30 * s.dp, 30 * s.dp, P);
        text(c, t, s.w / 2f, cy + size * 0.2f, "monospace", Typeface.BOLD, size, MINT);
    }

    /** A weight swinging once a minute. */
    private static void pendulum(Canvas c, T s) {
        float cx = s.w / 2f, top = s.h * 0.40f;
        text(c, time(s), cx, top - 20 * s.dp, "sans-serif-light", Typeface.NORMAL, fit("00:00", "sans-serif-light", Typeface.NORMAL, s.w * 0.55f, 64 * s.dp), TEAL);
        float len = 120 * s.dp;
        double ang = Math.toRadians(Math.sin(s.secF / 60f * TAU) * 20.0);
        float bx = cx + (float) Math.sin(ang) * len, by = top + 18 * s.dp + (float) Math.cos(ang) * len;
        reset();
        P.setStrokeWidth(1.2f * s.dp);
        P.setColor(a(WHITE, 0.4f));
        c.drawLine(cx, top + 18 * s.dp, bx, by, P);
        P.setColor(TEAL);
        P.setShadowLayer(12 * s.dp, 0, 0, TEAL);
        c.drawCircle(bx, by, 11 * s.dp, P);
        P.clearShadowLayer();
        P.setColor(WHITE);
        c.drawCircle(cx, top + 18 * s.dp, 3 * s.dp, P);
        label(c, s, "PENDULUM  " + s.ss + "s", cx, by + 56 * s.dp, 0.3f);
    }

    /** A wave that rolls under the time. */
    private static void tide(Canvas c, T s) {
        float cx = s.w / 2f, cy = s.h * 0.34f, ww = s.w * 0.7f, x0 = cx - ww / 2f, wy = cy + 60 * s.dp, wh = 60 * s.dp;
        centred(c, s, cy, fit("00:00", "sans-serif-light", Typeface.NORMAL, s.w * 0.62f, 70 * s.dp), "sans-serif-light", Typeface.NORMAL, WHITE);
        PATH.reset();
        for (float x = 0; x <= ww; x += 6 * s.dp) {
            float u = x / s.dp;
            float y = wy + wh / 2f + ((float) Math.sin(u * 0.03f + s.t) * 10 + (float) Math.cos(u * 0.015f + s.t * 0.6f) * 5) * s.dp;
            if (x == 0) PATH.moveTo(x0 + x, y); else PATH.lineTo(x0 + x, y);
        }
        reset();
        P.setStyle(Paint.Style.STROKE);
        P.setStrokeWidth(1.4f * s.dp);
        P.setColor(CYAN);
        c.drawPath(PATH, P);
        PATH.lineTo(x0 + ww, wy + wh);
        PATH.lineTo(x0, wy + wh);
        PATH.close();
        P.setStyle(Paint.Style.FILL);
        P.setColor(a(CYAN, 0.2f));
        c.drawPath(PATH, P);
        label(c, s, "TIDE  " + s.ss, cx, wy + wh + 34 * s.dp, 0.3f);
    }

    private static final float[][] STARS = new float[14][4];

    static {
        Random r = new Random(11);
        for (int k = 0; k < STARS.length; k++) {
            double ang = k / 14.0 * Math.PI * 2 + r.nextDouble() * 0.4;
            double rad = 70 + r.nextDouble() * 70;
            STARS[k][0] = (float) (Math.cos(ang) * rad);
            STARS[k][1] = (float) (Math.sin(ang) * rad);
            STARS[k][2] = r.nextFloat() * TAU;
            STARS[k][3] = 0.8f + r.nextFloat();
        }
    }

    /** Twinkling points joined by hairlines around the time. */
    private static void constellation(Canvas c, T s) {
        float cx = s.w / 2f, cy = s.h * 0.40f;
        reset();
        P.setStrokeWidth(1f);
        P.setColor(a(WHITE, 0.1f));
        for (int k = 0; k < STARS.length; k++) {
            float[] p = STARS[k], q = STARS[(k + 1) % STARS.length];
            c.drawLine(cx + p[0] * s.dp, cy + p[1] * s.dp, cx + q[0] * s.dp, cy + q[1] * s.dp, P);
        }
        for (float[] p : STARS) {
            P.setColor(a(CYAN, 0.25f + 0.75f * (0.5f + 0.5f * (float) Math.sin(s.t * p[3] * 2 + p[2]))));
            c.drawCircle(cx + p[0] * s.dp, cy + p[1] * s.dp, 2.4f * s.dp, P);
        }
        float size = fit("00:00", "sans-serif-light", Typeface.NORMAL, 150 * s.dp, 54 * s.dp);
        font("sans-serif-light", Typeface.NORMAL, size, WHITE);
        float tw = width("00:00");
        P.setColor(Color.BLACK);
        R.set(cx - tw / 2f - 14 * s.dp, cy - size * 0.7f, cx + tw / 2f + 14 * s.dp, cy + size * 0.55f);
        c.drawRect(R, P);
        centred(c, s, cy, size, "sans-serif-light", Typeface.NORMAL, WHITE);
    }

    /** Two drifting glows behind a frosted card. */
    private static void fluid(Canvas c, T s) {
        float cx = s.w / 2f, cy = s.h * 0.40f, p = s.t * TAU / 6f;
        reset();
        P.setMaskFilter(new BlurMaskFilter(34 * s.dp, BlurMaskFilter.Blur.NORMAL));
        P.setColor(a(TEAL, 0.32f));
        c.drawCircle(cx + (float) Math.sin(p) * 36 * s.dp, cy + (float) Math.cos(p) * 24 * s.dp, 82 * s.dp, P);
        P.setColor(a(CYAN, 0.24f));
        c.drawCircle(cx - (float) Math.sin(p * 1.2f) * 44 * s.dp, cy - (float) Math.cos(p) * 30 * s.dp, 62 * s.dp, P);
        float size = fit("00:00", "sans-serif-light", Typeface.NORMAL, 150 * s.dp, 46 * s.dp);
        font("sans-serif-light", Typeface.NORMAL, size, WHITE);
        float tw = width("00:00");
        reset();
        R.set(cx - tw / 2f - 30 * s.dp, cy - size * 0.95f, cx + tw / 2f + 30 * s.dp, cy + size * 0.65f);
        P.setColor(a(Color.BLACK, 0.3f));
        c.drawRoundRect(R, 26 * s.dp, 26 * s.dp, P);
        P.setStyle(Paint.Style.STROKE);
        P.setStrokeWidth(1.2f * s.dp);
        P.setColor(a(WHITE, 0.14f));
        c.drawRoundRect(R, 26 * s.dp, 26 * s.dp, P);
        font("sans-serif-light", Typeface.NORMAL, size, WHITE);
        P.setShadowLayer(14 * s.dp, 0, 0, a(TEAL, 0.55f));
        c.drawText(time(s), cx - tw / 2f, cy + size * 0.3f, P);
    }

    /** A dark disc with a glowing rim sliding over the time. */
    private static void eclipse(Canvas c, T s) {
        float cx = s.w / 2f, cy = s.h * 0.40f, size = fit("00:00", "sans-serif-light", Typeface.NORMAL, s.w * 0.62f, 66 * s.dp);
        centred(c, s, cy, size, "sans-serif-light", Typeface.NORMAL, TEAL);
        float dx = (float) Math.sin(s.t * TAU / 6f) * 60 * s.dp, dy = (float) Math.sin(s.t * TAU / 3f) * 6 * s.dp;
        reset();
        P.setColor(Color.BLACK);
        c.drawCircle(cx + dx, cy + dy, 46 * s.dp, P);
        P.setStyle(Paint.Style.STROKE);
        P.setStrokeWidth(1.8f * s.dp);
        P.setColor(a(TEAL, 0.9f));
        P.setShadowLayer(26 * s.dp, 0, 0, a(TEAL, 0.9f));
        c.drawCircle(cx + dx, cy + dy, 46 * s.dp, P);
        label(c, s, "ECLIPSE  " + s.ss, cx, cy + 140 * s.dp, 0.3f);
    }

    /** Every three seconds the time tears sideways for a moment. */
    private static void glitch(Canvas c, T s) {
        float cx = s.w / 2f, cy = s.h * 0.40f, size = fit("00:00", "sans-serif-light", Typeface.NORMAL, s.w * 0.7f, 74 * s.dp);
        float base = cy + size * 0.35f, hgt = size * 0.75f, top = base - hgt;
        centred(c, s, cy, size, "sans-serif-light", Typeface.NORMAL, TEAL);
        float ph = s.t % 3f;
        if (ph < 0.3f) {
            float jitter = (float) Math.sin(s.t * 90f);
            float[][] bands = {{0.12f, 7, -5, 0}, {0.5f, 9, 7, 0}, {0.74f, 12, -3, 1}};
            for (float[] b : bands) {
                float by = top + hgt * b[0], bh = b[1] * s.dp, shift = b[2] * s.dp * (1f + 0.4f * jitter);
                c.save();
                c.clipRect(0, by, s.w, by + bh);
                reset();
                P.setColor(Color.BLACK);
                c.drawRect(0, by, s.w, by + bh, P);
                c.translate(shift, 0);
                centred(c, s, cy, size, "sans-serif-light", Typeface.NORMAL, b[3] == 1 ? 0xFFFF4D4D : WHITE);
                c.restore();
            }
        }
        reset();
        P.setColor(a(WHITE, 0.1f));
        c.drawRect(cx - 48 * s.dp, base + 50 * s.dp, cx + 48 * s.dp, base + 51.5f * s.dp, P);
        P.setColor(a(TEAL, 0.7f));
        c.drawRect(cx - 48 * s.dp, base + 50 * s.dp, cx - 48 * s.dp + 96 * s.dp * (ph / 3f), base + 51.5f * s.dp, P);
    }

    /** Rings spread out from the time every few seconds. */
    private static void ripple(Canvas c, T s) {
        float cx = s.w / 2f, cy = s.h * 0.40f;
        reset();
        P.setStyle(Paint.Style.STROKE);
        P.setStrokeWidth(1.6f * s.dp);
        for (int k = 0; k < 3; k++) {
            float age = ((s.t - k * 0.5f) % 6f + 6f) % 6f;
            if (age > 2.4f) continue;
            float p = age / 2.4f;
            P.setColor(a(TEAL, 0.7f * (1f - p)));
            c.drawCircle(cx, cy, (6 + 150 * p) * s.dp, P);
        }
        float size = fit("00:00", "sans-serif-light", Typeface.NORMAL, 150 * s.dp, 52 * s.dp);
        font("sans-serif-light", Typeface.NORMAL, size, WHITE);
        float tw = width("00:00");
        reset();
        R.set(cx - tw / 2f - 24 * s.dp, cy - size * 0.8f, cx + tw / 2f + 24 * s.dp, cy + size * 0.6f);
        P.setColor(Color.BLACK);
        c.drawRoundRect(R, 40 * s.dp, 40 * s.dp, P);
        centred(c, s, cy, size, "sans-serif-light", Typeface.NORMAL, TEAL);
        label(c, s, "RIPPLE  " + s.mm + "M", cx, cy + 130 * s.dp, 0.3f);
    }

    /** A tick circling a ring once a minute. */
    private static void spin(Canvas c, T s) {
        float cx = s.w / 2f, cy = s.h * 0.40f, r = 92 * s.dp;
        reset();
        P.setStyle(Paint.Style.STROKE);
        P.setStrokeWidth(1.2f * s.dp);
        P.setColor(a(WHITE, 0.12f));
        c.drawCircle(cx, cy, r, P);
        P.setPathEffect(new DashPathEffect(new float[]{3 * s.dp, 5 * s.dp}, 0));
        P.setColor(a(WHITE, 0.07f));
        c.drawCircle(cx, cy, r - 12 * s.dp, P);
        reset();
        P.setStyle(Paint.Style.STROKE);
        P.setStrokeCap(Paint.Cap.ROUND);
        P.setStrokeWidth(3 * s.dp);
        P.setColor(TEAL);
        P.setShadowLayer(9 * s.dp, 0, 0, TEAL);
        double a = Math.toRadians(s.secF * 6f);
        c.drawLine(cx + (float) Math.sin(a) * (r - 14 * s.dp), cy - (float) Math.cos(a) * (r - 14 * s.dp),
                cx + (float) Math.sin(a) * (r + 6 * s.dp), cy - (float) Math.cos(a) * (r + 6 * s.dp), P);
        centred(c, s, cy, fit("00:00", "sans-serif-light", Typeface.NORMAL, r * 1.35f, 52 * s.dp), "sans-serif-light", Typeface.NORMAL, TEAL);
        label(c, s, s.ss + "S  SPIN", cx, cy + r + 44 * s.dp, 0.3f);
    }

    /** A neon tube that now and then stutters. */
    private static void neon(Canvas c, T s) {
        float cx = s.w / 2f, cy = s.h * 0.40f, size = fit("00:00", "sans-serif-black", Typeface.NORMAL, s.w * 0.72f, 84 * s.dp);
        int key = (int) (s.t * 10);
        boolean off = ((key * 2654435761L) >>> 7) % 41 == 0;
        String t = time(s);
        float base = cy + size * 0.35f;
        if (off) {
            text(c, t, cx, base, "sans-serif-black", Typeface.NORMAL, size, a(WHITE, 0.1f));
        } else {
            font("sans-serif-black", Typeface.NORMAL, size, a(0xFFFF5CAA, 0.9f));
            P.setShadowLayer(34 * s.dp, 0, 0, a(0xFFFF5CAA, 0.8f));
            c.drawText(t, cx - width(t) / 2f, base, P);
            font("sans-serif-black", Typeface.NORMAL, size, 0xFFFFD6EA);
            P.setShadowLayer(10 * s.dp, 0, 0, 0xFFFF5CAA);
            c.drawText(t, cx - width(t) / 2f, base, P);
        }
        reset();
        P.setColor(off ? a(0xFFFF5CAA, 0.2f) : 0xFFFF5CAA);
        if (!off) P.setShadowLayer(8 * s.dp, 0, 0, 0xFFFF5CAA);
        c.drawCircle(cx - 70 * s.dp, base + 50 * s.dp, 3 * s.dp, P);
        label(c, s, (off ? "FLICKER" : "NEON SIGN") + "  " + s.ss + "s", cx + 10 * s.dp, base + 54 * s.dp, 0.35f);
    }

    /** A compass rose whose needle points at the second. */
    private static void compass(Canvas c, T s) {
        float cx = s.w / 2f, cy = s.h * 0.40f, r = 98 * s.dp;
        reset();
        P.setStyle(Paint.Style.STROKE);
        P.setStrokeWidth(1.2f * s.dp);
        P.setColor(a(WHITE, 0.1f));
        c.drawCircle(cx, cy, r, P);
        for (int k = 0; k < 16; k++) {
            boolean major = k % 4 == 0;
            P.setColor(major ? a(TEAL, 0.9f) : a(WHITE, 0.25f));
            P.setStrokeWidth((major ? 2f : 1f) * s.dp);
            double a = Math.toRadians(k * 22.5);
            float r1 = r - (major ? 14 : 9) * s.dp;
            c.drawLine(cx + (float) Math.sin(a) * r1, cy - (float) Math.cos(a) * r1, cx + (float) Math.sin(a) * r, cy - (float) Math.cos(a) * r, P);
        }
        text(c, "N", cx, cy - r - 12 * s.dp, "sans-serif", Typeface.BOLD, 12 * s.dp, TEAL);
        reset();
        P.setStyle(Paint.Style.STROKE);
        P.setStrokeCap(Paint.Cap.ROUND);
        P.setStrokeWidth(1.8f * s.dp);
        P.setColor(secCol(TEAL));
        line(c, cx, cy, s.secF * 6f, r * 0.82f);
        double a = Math.toRadians(s.secF * 6f);
        P.setStyle(Paint.Style.FILL);
        c.drawCircle(cx + (float) Math.sin(a) * r * 0.82f, cy - (float) Math.cos(a) * r * 0.82f, 4 * s.dp, P);
        centred(c, s, cy + 4 * s.dp, fit("00:00", "sans-serif-light", Typeface.NORMAL, r * 1.15f, 46 * s.dp), "sans-serif-light", Typeface.NORMAL, WHITE);
        label(c, s, s.ss + "  COMPASS", cx, cy + r + 40 * s.dp, 0.3f);
    }

    /** Scrolling zeros and ones behind a capsule that also spells the time in binary. */
    private static void binary(Canvas c, T s) {
        float cy = s.h * 0.40f, rowH = 15 * s.dp;
        font("monospace", Typeface.NORMAL, 10 * s.dp, TEAL);
        P.setAlpha(34);
        float off = (s.t * 14 * s.dp) % rowH;
        int rows = (int) (260 * s.dp / rowH);
        for (int k = 0; k < rows; k++) {
            String row = BITS[k % BITS.length];
            c.drawText(row, (s.w - width(row)) / 2f, cy - 130 * s.dp + k * rowH + off, P);
        }
        float size = 42 * s.dp;
        font("monospace", Typeface.BOLD, size, TEAL);
        float tw = width("00:00");
        reset();
        R.set(s.w / 2f - tw / 2f - 28 * s.dp, cy - size * 0.95f, s.w / 2f + tw / 2f + 28 * s.dp, cy + size * 0.85f);
        P.setColor(a(Color.BLACK, 0.82f));
        c.drawRoundRect(R, 24 * s.dp, 24 * s.dp, P);
        P.setStyle(Paint.Style.STROKE);
        P.setStrokeWidth(1.2f * s.dp);
        P.setColor(a(WHITE, 0.14f));
        c.drawRoundRect(R, 24 * s.dp, 24 * s.dp, P);
        centred(c, s, cy - 6 * s.dp, size, "monospace", Typeface.BOLD, TEAL);
        String bin = pad(Integer.toBinaryString(s.hour24), 5) + " : " + pad(Integer.toBinaryString(s.minute), 6);
        text(c, bin, s.w / 2f, cy + size * 0.65f, "monospace", Typeface.NORMAL, 11 * s.dp, a(WHITE, 0.4f));
    }

    private static String pad(String b, int n) {
        StringBuilder r = new StringBuilder();
        for (int k = b.length(); k < n; k++) r.append('0');
        return r.append(b).toString();
    }

    /** Wisps rising behind the time. */
    private static void smoke(Canvas c, T s) {
        float cy = s.h * 0.40f;
        for (int k = 0; k < 5; k++) {
            float dur = 6f + k * 1.4f, p = ((s.t + k * 1.2f) / dur) % 1f;
            float w = (50 + k * 14) * s.dp, h = (110 + k * 20) * s.dp;
            float x = s.w * (0.2f + k * 0.15f) + 14 * s.dp * p, y = cy + 120 * s.dp - 230 * s.dp * p;
            reset();
            P.setMaskFilter(new BlurMaskFilter(20 * s.dp, BlurMaskFilter.Blur.NORMAL));
            P.setColor(a(CYAN, 0.28f * (float) Math.sin(Math.PI * p)));
            R.set(x - w / 2f, y - h / 2f, x + w / 2f, y + h / 2f);
            c.drawOval(R, P);
        }
        float size = fit("00:00", "sans-serif-light", Typeface.NORMAL, s.w * 0.7f, 70 * s.dp);
        font("sans-serif-light", Typeface.NORMAL, size, WHITE);
        P.setShadowLayer(20 * s.dp, 0, 4 * s.dp, a(CYAN, 0.45f));
        String t = time(s);
        c.drawText(t, s.w / 2f - width(t) / 2f, cy + size * 0.35f, P);
    }

    /** A glint of colour sweeping across the time every four seconds. */
    private static void prism(Canvas c, T s) {
        float cx = s.w / 2f, cy = s.h * 0.40f, size = fit("00:00", "sans-serif-light", Typeface.NORMAL, s.w * 0.7f, 78 * s.dp);
        String t = time(s);
        font("sans-serif-light", Typeface.NORMAL, size, WHITE);
        float tw = width(t), x = cx - tw / 2f, base = cy + size * 0.35f;
        c.drawText(t, x, base, P);
        float p = (s.t % 4f) / 4f, left = x - tw * 0.6f + tw * 2.2f * p;
        P.setShader(new LinearGradient(left, 0, left + tw * 0.6f, 0,
                new int[]{0, CYAN, WHITE, 0xFFFF9EDB, 0},
                new float[]{0f, 0.3f, 0.5f, 0.7f, 1f}, Shader.TileMode.CLAMP));
        c.drawText(t, x, base, P);
        reset();
        P.setColor(a(WHITE, 0.08f));
        c.drawRect(cx - 60 * s.dp, base + 40 * s.dp, cx + 60 * s.dp, base + 41.5f * s.dp, P);
        P.setShader(new LinearGradient(cx - 60 * s.dp + 120 * s.dp * 2 * p - 120 * s.dp, 0, cx - 60 * s.dp + 120 * s.dp * 2 * p, 0,
                new int[]{0, CYAN, 0}, null, Shader.TileMode.CLAMP));
        c.drawRect(cx - 60 * s.dp, base + 40 * s.dp, cx + 60 * s.dp, base + 41.5f * s.dp, P);
    }

    /** A heartbeat trace under the time. */
    private static void heartbeat(Canvas c, T s) {
        float cx = s.w / 2f, cy = s.h * 0.34f;
        centred(c, s, cy, fit("00:00", "sans-serif-light", Typeface.NORMAL, s.w * 0.62f, 66 * s.dp), "sans-serif-light", Typeface.NORMAL, TEAL);
        float k = 1.5f * s.dp, x0 = cx - 100 * k, y0 = cy + 70 * s.dp;
        float[][] pts = {{0, 0}, {60, 0}, {68, 0}, {72, -16}, {78, 14}, {84, -10}, {90, 0}, {200, 0}};
        PATH.reset();
        for (int i = 0; i < pts.length; i++) {
            float px = x0 + pts[i][0] * k, py = y0 + pts[i][1] * k;
            if (i == 0) PATH.moveTo(px, py); else PATH.lineTo(px, py);
        }
        reset();
        P.setStyle(Paint.Style.STROKE);
        P.setStrokeWidth(1.6f * s.dp);
        P.setStrokeJoin(Paint.Join.ROUND);
        P.setStrokeCap(Paint.Cap.ROUND);
        P.setColor(a(TEAL, 0.9f));
        c.drawPath(PATH, P);
        float pulse = 0.5f + 0.5f * (float) Math.sin(s.t * TAU);
        P.setStyle(Paint.Style.FILL);
        P.setShadowLayer(10 * s.dp, 0, 0, TEAL);
        c.drawCircle(x0 + 76 * k, y0 - 22 * k * 0.5f, (3f + 2f * pulse) * s.dp, P);
        label(c, s, "HEARTBEAT", cx, y0 + 64 * s.dp, 0.3f);
    }
}
