/*
 * Lock Clock - an always-on-display style clock for Android.
 * Copyright (C) 2026 Zohaib Baig
 *
 * This program is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, either version 3 of the
 * License, or (at your option) any later version. See the LICENSE file.
 */

package com.zohaib.lockclock;

import static com.zohaib.lockclock.MoreStyles.*;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.graphics.SweepGradient;
import android.graphics.Typeface;

import java.util.Locale;

/** A third set of clock styles, drawn from the always-on-display designs the app is modelled on. */
final class Looks {
    private Looks() {}

    static final String[] NAMES = {
        "Tiles", "Tall outline", "Sticker", "Ransom", "Bubble", "Condensed", "Card", "Stadium", "Lens",
        "Wide thin", "Mono stack", "Tall fade", "Pixel", "Twin clocks", "Serif", "Sun dot", "Info list",
        "Bold numerals", "Dial ring", "Thin stack", "Spiral", "Techno", "Vertical line", "Quote",
        "Arc date", "Letters", "Watch", "Two tone", "Eyes", "Cut analog", "Heart", "Scallop", "Sideways",
        "Bold stack", "Boxed", "Check hands", "Panel", "Bracket", "Chalk", "Didone", "Stencil", "World clock", "City tiles"};

    static boolean animated(int i) {
        return i == 15 || i == 18 || i == 20 || i == 28 || i == 30;
    }

    static void draw(Canvas c, int i, T s) {
        switch (i) {
            case 0: tiles(c, s); break;
            case 1: tallOutline(c, s); break;
            case 2: sticker(c, s); break;
            case 3: ransom(c, s); break;
            case 4: bubble(c, s); break;
            case 5: condensed(c, s); break;
            case 6: card(c, s); break;
            case 7: stadium(c, s); break;
            case 8: lens(c, s); break;
            case 9: wideThin(c, s); break;
            case 10: monoStack(c, s); break;
            case 11: tallFade(c, s); break;
            case 12: pixel(c, s); break;
            case 13: twin(c, s); break;
            case 14: serif(c, s); break;
            case 15: sunDot(c, s); break;
            case 16: infoList(c, s); break;
            case 17: boldNumerals(c, s); break;
            case 18: dialRing(c, s); break;
            case 19: thinStack(c, s); break;
            case 20: spiral(c, s); break;
            case 21: techno(c, s); break;
            case 22: vertLine(c, s); break;
            case 23: quote(c, s); break;
            case 24: arcDate(c, s); break;
            case 25: letters(c, s); break;
            case 26: watch(c, s); break;
            case 27: twoTone(c, s); break;
            case 28: eyes(c, s); break;
            case 29: cutAnalog(c, s); break;
            case 30: heart(c, s); break;
            case 31: scallop(c, s); break;
            case 32: sideways(c, s); break;
            case 33: boldStack(c, s); break;
            case 34: boxed(c, s); break;
            case 35: checkHands(c, s); break;
            case 36: panel(c, s); break;
            case 37: bracket(c, s, "sans-serif-black", Typeface.NORMAL, true); break;
            case 38: chalk(c, s); break;
            case 39: bracket(c, s, "serif", Typeface.BOLD, false); break;
            case 40: stencil(c, s); break;
            case 41: world(c, s); break;
            default: cityTiles(c, s); break;
        }
    }

    // ---- helpers ------------------------------------------------------------------------

    private static int acc(int def) { return ACC != 0 ? ACC : def; }

    private static String fmt(String pattern) {
        return new java.text.SimpleDateFormat(pattern, Locale.getDefault()).format(new java.util.Date());
    }

    /** The date line, with the seconds on the end when they are switched on. */
    private static String sub(T s, String base) { return base + (s.showSec ? "  ·  " + s.ss + "s" : ""); }

    /** {label, time, offset from local} for a time zone id, or null when the slot is off. */
    private static String[] zoneInfo(T s, String id) {
        if (id == null || id.isEmpty()) return null;
        java.util.TimeZone tz = java.util.TimeZone.getTimeZone(id);
        long now = System.currentTimeMillis();
        java.text.SimpleDateFormat f = new java.text.SimpleDateFormat(s.h24 ? "HH:mm" : "h:mm", Locale.getDefault());
        f.setTimeZone(tz);
        float diff = (tz.getOffset(now) - java.util.TimeZone.getDefault().getOffset(now)) / 3600000f;
        String off = diff == 0 ? "0" : (diff > 0 ? "+" : "") + (diff % 1 == 0 ? String.valueOf((int) diff) : String.valueOf(diff));
        String city = id.contains("/") ? id.substring(id.lastIndexOf('/') + 1).replace('_', ' ') : id;
        String label = id.equals("UTC") ? "UTC" : city.substring(0, Math.min(3, city.length())).toUpperCase(Locale.getDefault());
        return new String[]{label, f.format(new java.util.Date(now)), off};
    }

    private static void small(Canvas c, T s, String str, float cx, float y, float alpha) {
        font("sans-serif-light", Typeface.NORMAL, 14 * s.dp, a(TEXTC, alpha));
        P.setLetterSpacing(0.12f);
        c.drawText(str, cx - width(str) / 2f, y, P);
    }

    private static void smallL(Canvas c, T s, String str, float x, float y, float alpha) {
        font("sans-serif-light", Typeface.NORMAL, 14 * s.dp, a(TEXTC, alpha));
        P.setLetterSpacing(0.1f);
        c.drawText(str, x, y, P);
    }

    private static void hands(Canvas c, T s, float cx, float cy, float r, int hc, int mc, float hw, float mw, boolean sec, int sc) {
        float min = s.minute + s.second / 60f, hour = (s.hour24 % 12) + min / 60f;
        reset();
        P.setStyle(Paint.Style.STROKE);
        P.setStrokeCap(Paint.Cap.ROUND);
        P.setColor(hourCol(hc));
        P.setStrokeWidth(hw);
        line(c, cx, cy, hour * 30f, r * 0.5f);
        P.setColor(minCol(mc));
        P.setStrokeWidth(mw);
        line(c, cx, cy, min * 6f, r * 0.8f);
        if (sec) {
            P.setColor(secCol(sc));
            P.setStrokeWidth(Math.max(1.5f * s.dp, mw * 0.3f));
            line(c, cx, cy, s.secF * 6f, r * 0.9f);
        }
    }

    /**
     * Two stacked lines of digits starting at topY, as big as the width and blockFrac of the height
     * allow. Measures the real glyph height (device fonts differ). Returns the bottom baseline.
     */
    private static float stack(Canvas c, T s, String top, String bottom, String face, int style, float widthFrac,
                               float blockFrac, float topY, int c1, int c2, float gap) {
        float size = fit("00", face, style, s.w * widthFrac, 400 * s.dp);
        android.graphics.Rect r = new android.graphics.Rect();
        P.getTextBounds("00", 0, 2, r);
        float cap = r.height();
        float maxCap = (s.h * blockFrac - gap) / 2f;
        if (cap > maxCap) { size *= maxCap / cap; cap = maxCap; }
        text(c, top, s.w / 2f, topY + cap, face, style, size, c1);
        text(c, bottom, s.w / 2f, topY + 2 * cap + gap, face, style, size, c2);
        return topY + 2 * cap + gap;
    }

    private static void wrapText(Canvas c, String str, float x, float y, float maxW, float lh) {
        String[] words = str.split(" ");
        StringBuilder line = new StringBuilder();
        for (String w : words) {
            String t = line.length() == 0 ? w : line + " " + w;
            if (width(t) > maxW && line.length() > 0) {
                c.drawText(line.toString(), x, y, P);
                y += lh;
                line = new StringBuilder(w);
            } else {
                line = new StringBuilder(t);
            }
        }
        c.drawText(line.toString(), x, y, P);
    }

    private static void ringText(Canvas c, T s, float cx, float cy, float r, String[] labels, float rot, float size, int hi, int col) {
        font("sans-serif-medium", Typeface.NORMAL, size, col);
        int n = labels.length;
        for (int k = 0; k < n; k++) {
            float ang = k * 360f / n + rot;
            float d = Math.abs(((ang + 540f) % 360f) - 180f); // 0 when at the top
            P.setColor(a(k == hi ? WHITE : col, k == hi ? 1f : Math.max(0.18f, 0.7f - d / 260f)));
            c.save();
            c.translate(cx, cy);
            c.rotate(ang);
            c.drawText(labels[k], -width(labels[k]) / 2f, -r, P);
            c.restore();
        }
    }

    // ---- designs ------------------------------------------------------------------------

    /** Two squircle tiles: the hour filled, the minute outlined. */
    private static void tiles(Canvas c, T s) {
        float cx = s.w / 2f, cy = s.h * 0.34f, sz = s.w * 0.30f, gap = 16 * s.dp, rad = sz * 0.34f;
        reset();
        P.setColor(acc(0xFFB9A3E8));
        R.set(cx - gap / 2 - sz, cy - sz / 2, cx - gap / 2, cy + sz / 2);
        c.drawRoundRect(R, rad, rad, P);
        text(c, s.hh, R.centerX(), cy + sz * 0.17f, "sans-serif-medium", Typeface.NORMAL, sz * 0.5f, 0xFF1B1530);
        reset();
        P.setStyle(Paint.Style.STROKE);
        P.setStrokeWidth(2.5f * s.dp);
        P.setColor(acc(0xFFB9A3E8));
        R.set(cx + gap / 2, cy - sz / 2, cx + gap / 2 + sz, cy + sz / 2);
        c.drawRoundRect(R, rad, rad, P);
        text(c, s.mm, R.centerX(), cy + sz * 0.17f, "sans-serif-medium", Typeface.NORMAL, sz * 0.5f, WHITE);
        small(c, s, sub(s, fmt("EEEE • d MMM").toUpperCase(Locale.getDefault())), cx, cy + sz / 2 + 44 * s.dp, 0.8f);
    }

    /** Huge condensed outline digits with a gradient stroke, and a vertical date tag. */
    private static void tallOutline(Canvas c, T s) {
        float cy = s.h * 0.38f, size = fit("00", "sans-serif-condensed", Typeface.BOLD, s.w * 0.5f, s.h * 0.31f / 0.72f);
        float cap = size * 0.72f, top = cy - cap - 6 * s.dp, cx = s.w / 2f - 14 * s.dp;
        for (int k = 0; k < 2; k++) {
            font("sans-serif-condensed", Typeface.BOLD, size, WHITE);
            P.setStyle(Paint.Style.STROKE);
            P.setStrokeWidth(2.2f * s.dp);
            float base = top + cap + k * (cap + 12 * s.dp);
            P.setShader(new LinearGradient(0, base - cap, 0, base, a(acc(0xFFC9B3FF), 1f), a(WHITE, 0.95f), Shader.TileMode.CLAMP));
            String t = k == 0 ? s.hh : s.mm;
            c.drawText(t, cx - width(t) / 2f, base, P);
        }
        c.save();
        c.rotate(90, cx + s.w * 0.36f, top + 20 * s.dp);
        small(c, s, sub(s, fmt("EEEE").toUpperCase(Locale.getDefault())), cx + s.w * 0.36f + 40 * s.dp, top + 20 * s.dp, 0.8f);
        c.restore();
    }

    /** A tilted bold lime time with sticker-style tags for the weekday and the day. */
    private static void sticker(Canvas c, T s) {
        float cx = s.w / 2f, cy = s.h * 0.34f;
        c.save();
        c.rotate(-7, cx, cy);
        String t = s.hh + ":" + s.mm;
        float size = fit(t, "sans-serif-black", Typeface.NORMAL, s.w * 0.80f, 400 * s.dp);
        font("sans-serif-black", Typeface.NORMAL, size, acc(0xFFD7F36B));
        P.setShadowLayer(6 * s.dp, 0, 4 * s.dp, 0x99000000);
        c.drawText(t, cx - width(t) / 2f, cy + size * 0.30f, P);
        text(c, fmt("MMMM").toUpperCase(Locale.getDefault()), cx + s.w * 0.22f, cy - size * 0.50f, "sans-serif-black", Typeface.NORMAL, 26 * s.dp, WHITE);
        reset();
        P.setColor(WHITE);
        String wd = fmt("EEEE").toUpperCase(Locale.getDefault());
        float tw = width(wd) + 0;
        font("sans-serif-black", Typeface.ITALIC, 20 * s.dp, 0xFF111111);
        tw = width(wd) + 24 * s.dp;
        R.set(cx - s.w * 0.40f, cy + size * 0.28f, cx - s.w * 0.40f + tw, cy + size * 0.28f + 34 * s.dp);
        reset();
        P.setColor(WHITE);
        c.drawRoundRect(R, 6 * s.dp, 6 * s.dp, P);
        text(c, wd, R.centerX(), R.centerY() + 7 * s.dp, "sans-serif-black", Typeface.ITALIC, 20 * s.dp, 0xFF111111);
        reset();
        P.setStyle(Paint.Style.STROKE);
        P.setStrokeWidth(2 * s.dp);
        P.setColor(WHITE);
        c.drawCircle(cx + s.w * 0.36f, cy + size * 0.05f, 22 * s.dp, P);
        text(c, s.dayNum, cx + s.w * 0.36f, cy + size * 0.05f + 8 * s.dp, "sans-serif-black", Typeface.NORMAL, 22 * s.dp, WHITE);
        c.restore();
        if (s.showSec) small(c, s, s.ss + "s", cx, cy + s.w * 0.32f, 0.6f);
    }

    /** Each digit in a different face and slightly off the line, like a ransom note. */
    private static void ransom(Canvas c, T s) {
        String[] faces = {"serif", "sans-serif-condensed", "serif", "casual"};
        int[] styles = {Typeface.BOLD, Typeface.BOLD, Typeface.NORMAL, Typeface.BOLD};
        int[] cols = {acc(0xFFBCD0DD), acc(0xFFD8CBBE)};
        float size = s.w * 0.27f, cy = s.h * 0.30f;
        String all = s.hh + s.mm;
        for (int row = 0; row < 2; row++) {
            float x = s.w / 2f - size * 0.62f;
            for (int k = 0; k < 2; k++) {
                int idx = row * 2 + k;
                float rot = (idx % 2 == 0 ? -1 : 1) * 3f;
                font(faces[idx % 4], styles[idx % 4], size * (1 + 0.08f * (idx % 3)), cols[(idx + row) % 2]);
                String ch = String.valueOf(all.charAt(idx));
                float cxk = x + k * size * 0.62f + size * 0.31f, by = cy + row * size * 0.9f + (k == 0 ? 0 : 8 * s.dp);
                c.save();
                c.rotate(rot, cxk, by);
                c.drawText(ch, cxk - width(ch) / 2f, by, P);
                c.restore();
            }
        }
        small(c, s, sub(s, fmt("EEE, d MMM")), s.w / 2f, cy + size * 2.05f, 0.7f);
    }

    /** Fat rounded digits that overlap, two rows, in two soft colours. */
    private static void bubble(Canvas c, T s) {
        float size = s.w * 0.36f, cy = s.h * 0.30f, adv = size * 0.50f;
        int[] cols = {acc(0xFFD8CBBE), acc(0xFFC8D4DC)};
        for (int row = 0; row < 2; row++) {
            String t = row == 0 ? s.hh : s.mm;
            float x = s.w / 2f - adv * 0.5f;
            for (int k = 0; k < 2; k++) {
                String ch = String.valueOf(t.charAt(k));
                font("sans-serif-black", Typeface.NORMAL, size, cols[(k + row) % 2]);
                c.drawText(ch, x + k * adv - width(ch) / 2f, cy + row * size * 0.62f, P);
            }
        }
        small(c, s, sub(s, fmt("EEE, d MMM")), s.w * 0.30f, s.h * 0.08f, 0.6f);
    }

    /** Left-aligned bold condensed lines, all the same width. */
    private static void condensed(Canvas c, T s) {
        float x = s.w * 0.14f, w = s.w * 0.46f, y = s.h * 0.26f;
        String[] lines = {s.hh + s.mm, fmt("EEEE").toUpperCase(Locale.getDefault()), s.dayNum + "/" + fmt("M")};
        for (int k = 0; k < 3; k++) {
            float size = fit(lines[k], "sans-serif-condensed", Typeface.BOLD, w, 120 * s.dp);
            float cap = size * 0.72f;
            y += cap;
            if (k == 0) {
                font("sans-serif-condensed", Typeface.BOLD, size, WHITE);
                float hw = width(s.hh);
                c.drawText(s.hh, x, y, P);
                P.setColor(acc(0xFF8FB4DE));
                c.drawText(s.mm, x + hw, y, P);
            } else {
                textL(c, lines[k], x, y, "sans-serif-condensed", Typeface.BOLD, size, a(WHITE, 0.92f));
            }
            y += 14 * s.dp;
        }
        if (s.showSec) smallL(c, s, s.ss + " s", x, y + 20 * s.dp, 0.6f);
    }

    /** A dark rounded card with a tall thin hour, a smaller minute and an AM/PM tile. */
    private static void card(Canvas c, T s) {
        float cx = s.w / 2f, cw = s.w * 0.66f, ch = s.h * 0.32f, top = s.h * 0.14f;
        reset();
        P.setColor(0xFF17191C);
        R.set(cx - cw / 2, top, cx + cw / 2, top + ch);
        c.drawRoundRect(R, 28 * s.dp, 28 * s.dp, P);
        float size = fit("00", "sans-serif-condensed", Typeface.NORMAL, cw * 0.50f, ch / 0.72f * 0.8f);
        text(c, s.hh, cx - cw * 0.20f, top + ch * 0.5f + size * 0.36f, "sans-serif-condensed", Typeface.NORMAL, size, acc(0xFFC6D3DB));
        float ms = size * 0.52f;
        text(c, s.mm, cx + cw * 0.22f, top + ch * 0.44f, "sans-serif-condensed", Typeface.NORMAL, ms, WHITE);
        reset();
        P.setColor(0xFF2A2D31);
        R.set(cx + cw * 0.22f - 26 * s.dp, top + ch * 0.58f, cx + cw * 0.22f + 26 * s.dp, top + ch * 0.58f + 34 * s.dp);
        c.drawRoundRect(R, 9 * s.dp, 9 * s.dp, P);
        text(c, s.h24 ? s.ss : s.ampm, R.centerX(), R.centerY() + 6 * s.dp, "sans-serif-medium", Typeface.BOLD, 14 * s.dp, WHITE);
        small(c, s, sub(s, fmt("EEEE • d MMM").toUpperCase(Locale.getDefault())), cx, top + ch + 40 * s.dp, 0.8f);
    }

    /** An analog face on a rounded rectangle with radial ticks and lime numbers. */
    private static void stadium(Canvas c, T s) {
        float cx = s.w / 2f, cy = s.h * 0.40f, a = s.w * 0.40f, b = s.h * 0.34f;
        reset();
        P.setStrokeCap(Paint.Cap.ROUND);
        P.setStyle(Paint.Style.STROKE);
        for (int k = 0; k < 60; k++) {
            double ang = Math.toRadians(k * 6);
            float dx = (float) Math.sin(ang), dy = (float) -Math.cos(ang);
            float t = (float) (1.0 / Math.pow(Math.pow(Math.abs(dx) / a, 4) + Math.pow(Math.abs(dy) / b, 4), 0.25));
            float in = k % 5 == 0 ? 0.80f : 0.90f;
            P.setStrokeWidth((k % 5 == 0 ? 3.5f : 1.6f) * s.dp);
            P.setColor(a(WHITE, k % 5 == 0 ? 0.9f : 0.5f));
            c.drawLine(cx + dx * t * in, cy + dy * t * in, cx + dx * t, cy + dy * t, P);
        }
        String[] n = {"12", "3", "6", "9"};
        float[][] pos = {{0, -0.62f}, {0.66f, 0}, {0, 0.62f}, {-0.66f, 0}};
        for (int k = 0; k < 4; k++) text(c, n[k], cx + pos[k][0] * a, cy + pos[k][1] * b + 14 * s.dp, "sans-serif-black", Typeface.NORMAL, 42 * s.dp, acc(0xFFD7F36B));
        small(c, s, fmt("EEE dd").toUpperCase(Locale.getDefault()), cx, cy - b * 0.3f, 0.9f);
        hands(c, s, cx, cy, Math.min(a, b) * 1.1f, WHITE, WHITE, 7 * s.dp, 5 * s.dp, s.showSec, acc(0xFFD7F36B));
        reset();
        P.setColor(acc(0xFFD7F36B));
        c.drawCircle(cx, cy, 6 * s.dp, P);
    }

    /** A flat elliptical dial with ticks fanning in from the edge. */
    private static void lens(Canvas c, T s) {
        float cx = s.w / 2f, cy = s.h * 0.24f, a = s.w * 0.40f, b = a * 0.34f;
        reset();
        P.setStyle(Paint.Style.STROKE);
        P.setStrokeWidth(1.5f * s.dp);
        P.setColor(a(WHITE, 0.55f));
        R.set(cx - a * 1.08f, cy - b * 1.25f, cx + a * 1.08f, cy + b * 1.25f);
        c.drawRoundRect(R, b * 1.25f, b * 1.25f, P);
        for (int k = 0; k < 60; k++) {
            double ang = Math.toRadians(k * 6);
            float dx = (float) Math.sin(ang), dy = (float) -Math.cos(ang);
            P.setColor(a(WHITE, k % 5 == 0 ? 0.95f : 0.5f));
            P.setStrokeWidth((k % 5 == 0 ? 2.5f : 1.3f) * s.dp);
            c.drawLine(cx + dx * a * 0.98f, cy + dy * b * 0.98f, cx + dx * a * (k % 5 == 0 ? 0.74f : 0.88f), cy + dy * b * (k % 5 == 0 ? 0.74f : 0.88f), P);
        }
        float min = s.minute + s.second / 60f, hour = (s.hour24 % 12) + min / 60f;
        P.setStrokeCap(Paint.Cap.ROUND);
        P.setStrokeWidth(3.5f * s.dp);
        P.setColor(hourCol(WHITE));
        c.drawLine(cx, cy, cx + (float) Math.sin(Math.toRadians(hour * 30)) * a * 0.45f, cy - (float) Math.cos(Math.toRadians(hour * 30)) * b * 0.8f, P);
        P.setColor(minCol(WHITE));
        c.drawLine(cx, cy, cx + (float) Math.sin(Math.toRadians(min * 6)) * a * 0.72f, cy - (float) Math.cos(Math.toRadians(min * 6)) * b * 0.9f, P);
        if (s.showSec) {
            P.setStrokeWidth(1.5f * s.dp);
            P.setColor(secCol(acc(0xFFFF5A5A)));
            c.drawLine(cx, cy, cx + (float) Math.sin(Math.toRadians(s.secF * 6)) * a * 0.9f, cy - (float) Math.cos(Math.toRadians(s.secF * 6)) * b * 0.95f, P);
        }
        small(c, s, fmt("EEEE / MMM dd").toUpperCase(Locale.getDefault()), cx, cy - b * 1.25f - 18 * s.dp, 0.7f);
    }

    /** Wide, hairline digits in two rows; the minute takes the accent colour. */
    private static void wideThin(Canvas c, T s) {
        stack(c, s, s.hh, s.mm, "sans-serif-thin", Typeface.NORMAL, 0.60f, 0.50f, s.h * 0.14f, WHITE, acc(0xFFD2E39A), 26 * s.dp);
        smallL(c, s, sub(s, fmt("EEE, d MMM")), s.w * 0.10f, s.h * 0.07f, 0.7f);
    }

    /** Heavy monospace digits stacked, date under. */
    private static void monoStack(Canvas c, T s) {
        float bottom = stack(c, s, s.hh, s.mm, "monospace", Typeface.BOLD, 0.52f, 0.46f, s.h * 0.12f, WHITE, WHITE, 18 * s.dp);
        text(c, sub(s, fmt("EEEE, dd MMM").toUpperCase(Locale.getDefault())), s.w / 2f, bottom + 44 * s.dp, "monospace", Typeface.NORMAL, 12 * s.dp, a(TEXTC, 0.7f));
    }

    /** A row of outline digits whose stroke fades out towards the bottom. */
    private static void tallFade(Canvas c, T s) {
        String t = s.hh + s.mm;
        float size = fit(t, "sans-serif-condensed", Typeface.BOLD, s.w * 0.88f, s.h * 0.62f / 0.72f), cap = size * 0.72f, base = s.h * 0.10f + cap;
        font("sans-serif-condensed", Typeface.BOLD, size, WHITE);
        P.setStyle(Paint.Style.STROKE);
        P.setStrokeWidth(2.2f * s.dp);
        P.setShader(new LinearGradient(0, base - cap, 0, base, a(WHITE, 0.95f), a(acc(0xFFC9B3FF), 0.08f), Shader.TileMode.CLAMP));
        c.drawText(t, s.w / 2f - width(t) / 2f, base, P);
        small(c, s, sub(s, fmt("EEEE / MMM dd").toUpperCase(Locale.getDefault())), s.w / 2f, base + 40 * s.dp, 0.7f);
    }

    /** Blocky bitmap digits in the top corner. */
    private static void pixel(Canvas c, T s) {
        String str = s.hh + ":" + s.mm + (s.showSec ? ":" + s.ss : "");
        float cell = s.w * 0.84f / (str.length() * 6f), x0 = s.w * 0.08f, y0 = s.h * 0.10f;
        reset();
        P.setColor(WHITE);
        for (int k = 0; k < str.length(); k++) {
            char ch = str.charAt(k);
            int[] g = GLYPH[ch == ':' ? 10 : ch - '0'];
            for (int row = 0; row < 7; row++)
                for (int col = 0; col < 5; col++)
                    if ((g[row] >> (4 - col) & 1) == 1)
                        c.drawRect(x0 + (k * 6 + col) * cell, y0 + row * cell, x0 + (k * 6 + col) * cell + cell * 0.9f, y0 + row * cell + cell * 0.9f, P);
        }
        smallL(c, s, fmt("EEE, dd MMM").toUpperCase(Locale.getDefault()), x0, y0 + 7 * cell + 34 * s.dp, 0.6f);
    }

    private static void miniFace(Canvas c, T s, float cx, float cy, float r, int hour24, int minute) {
        reset();
        P.setColor(0xFF1C1E22);
        R.set(cx - r, cy - r, cx + r, cy + r);
        c.drawRoundRect(R, r * 0.34f, r * 0.34f, P);
        reset();
        P.setStyle(Paint.Style.STROKE);
        P.setStrokeWidth(2 * s.dp);
        P.setColor(a(WHITE, 0.7f));
        c.drawCircle(cx, cy, r * 0.74f, P);
        float min = minute, hour = (hour24 % 12) + min / 60f;
        P.setStrokeCap(Paint.Cap.ROUND);
        P.setStrokeWidth(3.5f * s.dp);
        P.setColor(hourCol(WHITE));
        line(c, cx, cy, hour * 30f, r * 0.38f);
        P.setStrokeWidth(2.5f * s.dp);
        P.setColor(minCol(WHITE));
        line(c, cx, cy, min * 6f, r * 0.58f);
    }

    /** Two small analog tiles: local time and UTC. */
    private static void twin(Canvas c, T s) {
        float r = s.w * 0.17f, cy = s.h * 0.26f, gap = 18 * s.dp;
        float l = s.w / 2f - gap / 2 - r, rr = s.w / 2f + gap / 2 + r;
        miniFace(c, s, l, cy, r, s.hour24, s.minute);
        String zid = ZONES[0].isEmpty() ? "UTC" : ZONES[0];
        java.util.Calendar zc = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone(zid));
        miniFace(c, s, rr, cy, r, zc.get(java.util.Calendar.HOUR_OF_DAY), zc.get(java.util.Calendar.MINUTE));
        small(c, s, "LOCAL", l, cy + r + 28 * s.dp, 0.6f);
        small(c, s, zoneInfo(s, zid)[0], rr, cy + r + 28 * s.dp, 0.6f);
        text(c, s.hh + ":" + s.mm + (s.showSec ? ":" + s.ss : ""), s.w / 2f, cy + r + 86 * s.dp, "sans-serif-medium", Typeface.NORMAL, 28 * s.dp, WHITE);
        small(c, s, fmt("EEEE • d MMM").toUpperCase(Locale.getDefault()), s.w / 2f, cy + r + 126 * s.dp, acc(0) != 0 ? 0.8f : 0.7f);
    }

    /** A big bold serif time under a full written date. */
    private static void serif(Canvas c, T s) {
        String t = s.hour + ":" + s.mm + (s.showSec ? ":" + s.ss : "");
        float size = fit(t, "serif", Typeface.BOLD, s.w * 0.62f, 200 * s.dp);
        font("serif", Typeface.NORMAL, 20 * s.dp, a(TEXTC, 0.95f));
        String d = fmt("EEEE, d MMMM");
        c.drawText(d, s.w / 2f - width(d) / 2f, s.h * 0.16f, P);
        text(c, t, s.w / 2f, s.h * 0.16f + size * 0.95f, "serif", Typeface.BOLD, size, WHITE);
    }

    /** The time in spaced amber capitals over a white sun with slow rays; the seconds circle it. */
    private static void sunDot(Canvas c, T s) {
        float cx = s.w / 2f, cy = s.h * 0.40f;
        String t = s.hh + "." + s.mm + (s.h24 ? "" : s.ampm);
        font("sans-serif-medium", Typeface.NORMAL, 20 * s.dp, acc(0xFFFFC857));
        P.setLetterSpacing(0.3f);
        c.drawText(t, cx - width(t) / 2f, s.h * 0.16f, P);
        small(c, s, fmt("EEE, dd MMM").toUpperCase(Locale.getDefault()), cx, s.h * 0.16f + 30 * s.dp, 0.6f);
        reset();
        P.setStrokeWidth(1.2f * s.dp);
        for (int k = 0; k < 36; k++) {
            float ang = (float) Math.toRadians(k * 10 + s.t * 4f), len = (k % 3 == 0 ? 90 : 55) * s.dp;
            P.setColor(a(WHITE, k % 3 == 0 ? 0.16f : 0.08f));
            c.drawLine(cx + (float) Math.sin(ang) * 40 * s.dp, cy - (float) Math.cos(ang) * 40 * s.dp,
                    cx + (float) Math.sin(ang) * (40 * s.dp + len), cy - (float) Math.cos(ang) * (40 * s.dp + len), P);
        }
        P.setColor(WHITE);
        P.setShadowLayer(22 * s.dp, 0, 0, a(WHITE, 0.7f));
        c.drawCircle(cx, cy, 26 * s.dp, P);
        P.clearShadowLayer();
        if (s.showSec) {
            float ang = (float) Math.toRadians(s.secF * 6);
            P.setColor(acc(0xFFFFC857));
            c.drawCircle(cx + (float) Math.sin(ang) * 120 * s.dp, cy - (float) Math.cos(ang) * 120 * s.dp, 5 * s.dp, P);
        }
    }

    /** A white time pill and a few labelled lines with a rule down the left. */
    private static void infoList(Canvas c, T s) {
        float x = s.w * 0.12f, y = s.h * 0.14f;
        reset();
        P.setColor(WHITE);
        R.set(x, y, x + 92 * s.dp, y + 38 * s.dp);
        c.drawRoundRect(R, 19 * s.dp, 19 * s.dp, P);
        text(c, s.hh + ":" + s.mm, R.centerX(), R.centerY() + 8 * s.dp, "sans-serif-black", Typeface.NORMAL, 22 * s.dp, 0xFF111111);
        String[] k = {"TODAY", "DATE", s.showSec ? "SECONDS" : "WEEK"};
        String[] v = {fmt("EEEE").toUpperCase(Locale.getDefault()), fmt("MMMM dd, yyyy").toUpperCase(Locale.getDefault()),
                s.showSec ? s.ss : fmt("w")};
        float yy = y + 84 * s.dp;
        for (int i = 0; i < 3; i++) {
            reset();
            P.setColor(a(acc(0xFFFFC857), 0.8f));
            c.drawRect(x, yy - 14 * s.dp, x + 2 * s.dp, yy + 32 * s.dp, P);
            textL(c, k[i], x + 14 * s.dp, yy, "sans-serif-light", Typeface.NORMAL, 11 * s.dp, a(TEXTC, 0.5f));
            textL(c, v[i], x + 14 * s.dp, yy + 24 * s.dp, "sans-serif-medium", Typeface.NORMAL, 17 * s.dp, WHITE);
            yy += 70 * s.dp;
        }
    }

    /** An analog clock whose 12, 3, 6 and 9 are huge soft bubble numerals. */
    private static void boldNumerals(Canvas c, T s) {
        float cx = s.w / 2f, cy = s.h * 0.38f, r = s.w * 0.34f;
        String[] n = {"12", "3", "6", "9"};
        float[][] p = {{0, -0.62f}, {0.74f, 0}, {0, 0.66f}, {-0.74f, 0}};
        for (int k = 0; k < 4; k++)
            text(c, n[k], cx + p[k][0] * r, cy + p[k][1] * r + 0.26f * r, "sans-serif-black", Typeface.NORMAL, r * 0.78f, a(acc(0xFFD3DCE4), 0.95f));
        hands(c, s, cx, cy, r * 1.1f, WHITE, WHITE, 8 * s.dp, 5 * s.dp, s.showSec, acc(0xFFFF6B6B));
        reset();
        P.setColor(0xFF000000);
        c.drawCircle(cx, cy, 6 * s.dp, P);
        small(c, s, fmt("EEE, d MMM"), cx, s.h * 0.08f, 0.7f);
    }

    /** Hour in the middle of a ring of minute numbers that turns as the minutes pass, with a pill on the right. */
    private static void dialRing(Canvas c, T s) {
        float cx = s.w / 2f, cy = s.h * 0.34f, r = s.w * 0.30f;
        float min = s.minute + s.second / 60f;
        reset();
        P.setStyle(Paint.Style.STROKE);
        P.setStrokeWidth(1.5f * s.dp);
        P.setColor(a(WHITE, 0.25f));
        for (int k = 0; k < 72; k++) {
            double rad = Math.toRadians(k * 5f - min * 6f + 90f);
            c.drawLine(cx + (float) Math.sin(rad) * r * 1.18f, cy - (float) Math.cos(rad) * r * 1.18f,
                    cx + (float) Math.sin(rad) * r * 1.25f, cy - (float) Math.cos(rad) * r * 1.25f, P);
        }
        for (int k = 0; k < 12; k++) { // the minute numbers stay upright; the ring turns so the current minute is at the pill
            double rad = Math.toRadians(k * 30f - min * 6f + 90f);
            float nx = cx + (float) Math.sin(rad) * r, ny = cy - (float) Math.cos(rad) * r;
            float near = (float) Math.abs(Math.sin((k * 30f - min * 6f) * Math.PI / 360.0)); // 0 at the pill
            if (Math.abs(nx - (cx + r)) < 40 * s.dp && Math.abs(ny - cy) < 40 * s.dp) continue; // the pill covers it
            text(c, String.format(Locale.US, "%02d", k * 5), nx, ny + 6 * s.dp, "sans-serif-medium", Typeface.NORMAL, 17 * s.dp, a(WHITE, 0.3f + 0.5f * Math.min(1f, near * 1.6f)));
        }
        text(c, s.hh, cx - r * 0.12f, cy + 22 * s.dp, "sans-serif-medium", Typeface.NORMAL, 60 * s.dp, WHITE);
        reset();
        P.setColor(0xFF000000);
        R.set(cx + r - 46 * s.dp, cy - 25 * s.dp, cx + r + 46 * s.dp, cy + 25 * s.dp);
        c.drawRoundRect(R, 25 * s.dp, 25 * s.dp, P);
        P.setStyle(Paint.Style.STROKE);
        P.setStrokeWidth(2 * s.dp);
        P.setColor(WHITE);
        c.drawRoundRect(R, 25 * s.dp, 25 * s.dp, P);
        text(c, s.mm, R.centerX(), R.centerY() + 9 * s.dp, "sans-serif-medium", Typeface.NORMAL, 28 * s.dp, WHITE);
        small(c, s, sub(s, fmt("dd MMMM yyyy").toUpperCase(Locale.getDefault())), cx, cy + r * 1.55f, 0.6f);
    }

    /** Light, tall stacked digits. */
    private static void thinStack(Canvas c, T s) {
        stack(c, s, s.hh, s.mm, "sans-serif-thin", Typeface.NORMAL, 0.50f, 0.54f, s.h * 0.14f, WHITE, WHITE, 20 * s.dp);
        smallL(c, s, sub(s, fmt("EEE, d MMM")), s.w * 0.10f, s.h * 0.07f, 0.7f);
    }

    /** Rings of numbers turning at the pace of the hours, minutes and seconds. */
    private static void spiral(Canvas c, T s) {
        float cx = s.w / 2f, cy = s.h * 0.36f;
        String[] hrs = new String[12], five = new String[12];
        for (int k = 0; k < 12; k++) {
            hrs[k] = String.valueOf(k == 0 ? 12 : k);
            five[k] = String.format(Locale.US, "%02d", k * 5);
        }
        float min = s.minute + s.secF / 60f, hour = (s.hour24 % 12) + min / 60f;
        float r1 = s.w * 0.12f, r2 = s.w * 0.22f, r3 = s.w * 0.32f;
        ringText(c, s, cx, cy, r1, hrs, -hour * 30f, 16 * s.dp, ((int) Math.round(hour)) % 12, WHITE);
        ringText(c, s, cx, cy, r2, five, -min * 6f, 14 * s.dp, ((int) Math.round(min / 5f)) % 12, a(WHITE, 0.8f));
        if (s.showSec) ringText(c, s, cx, cy, r3, five, -s.secF * 6f, 12 * s.dp, ((int) Math.round(s.secF / 5f)) % 12, a(acc(0xFFB0C4DE), 0.9f));
        reset();
        P.setColor(WHITE);
        c.drawCircle(cx, cy, 4 * s.dp, P);
        small(c, s, fmt("dd MMMM yyyy").toUpperCase(Locale.getDefault()), cx, cy + r3 + 70 * s.dp, 0.6f);
    }

    /** Wide techno digits at the top left, small date under. */
    private static void techno(Canvas c, T s) {
        String t = s.hh + ":" + s.mm + (s.showSec ? ":" + s.ss : "");
        float size = fit(t, "sans-serif-black", Typeface.NORMAL, s.w * 0.64f, 120 * s.dp);
        font("sans-serif-black", Typeface.NORMAL, size, WHITE);
        P.setLetterSpacing(0.04f);
        c.drawText(t, s.w * 0.10f, s.h * 0.17f, P);
        textL(c, fmt("EEEE, dd MMMM").toUpperCase(Locale.getDefault()), s.w * 0.10f, s.h * 0.17f + 34 * s.dp, "sans-serif-medium", Typeface.NORMAL, 14 * s.dp, a(TEXTC, 0.9f));
    }

    /** A long vertical line, warm above and cool below, split by the time. */
    private static void vertLine(Canvas c, T s) {
        float cx = s.w / 2f, cy = s.h * 0.34f;
        reset();
        P.setStyle(Paint.Style.STROKE);
        P.setStrokeCap(Paint.Cap.ROUND);
        P.setStrokeWidth(4 * s.dp);
        P.setShader(new LinearGradient(0, 0, 0, cy - 44 * s.dp, a(acc(0xFFE0A070), 0.1f), acc(0xFFE0A070), Shader.TileMode.CLAMP));
        c.drawLine(cx, 0, cx, cy - 44 * s.dp, P);
        reset();
        P.setStyle(Paint.Style.STROKE);
        P.setStrokeCap(Paint.Cap.ROUND);
        P.setStrokeWidth(4 * s.dp);
        P.setShader(new LinearGradient(0, cy + 86 * s.dp, 0, s.h * 0.66f, 0xFF6E7CE8, a(0xFF6E7CE8, 0.1f), Shader.TileMode.CLAMP));
        c.drawLine(cx, cy + 86 * s.dp, cx, s.h * 0.66f, P);
        text(c, s.hh + ":" + s.mm, cx, cy + 12 * s.dp, "sans-serif-medium", Typeface.NORMAL, 44 * s.dp, WHITE);
        small(c, s, sub(s, fmt("EEEE, d MMM")), cx, cy + 52 * s.dp, 0.75f);
    }

    private static final String[] QUOTES = {
        "We must dare to think unthinkable thoughts.", "Stay hungry, stay foolish.",
        "Make it simple, but significant.", "Well done is better than well said.",
        "Quiet the mind and the soul will speak.", "Less, but better.", "The best way out is always through."};

    /** A quote of the day set in bold serif, with the time at the bottom. */
    private static void quote(Canvas c, T s) {
        String q = QUOTES[Integer.parseInt(fmt("D")) % QUOTES.length];
        font("serif", Typeface.BOLD, 30 * s.dp, WHITE);
        P.setShader(new LinearGradient(0, 0, s.w, 0, WHITE, a(acc(0xFFF2B5A7), 1f), Shader.TileMode.CLAMP));
        wrapText(c, q, s.w * 0.10f, s.h * 0.14f, s.w * 0.78f, 40 * s.dp);
        small(c, s, sub(s, s.hh + ":" + s.mm + (s.h24 ? "" : " " + s.ampm)), s.w / 2f, s.h * 0.62f, 0.8f);
    }

    /** The time with a curved ruler on each side and a ringed day number. */
    private static void arcDate(Canvas c, T s) {
        float cx = s.w / 2f, cy = s.h * 0.34f, r = s.w * 0.40f;
        reset();
        P.setStyle(Paint.Style.STROKE);
        P.setStrokeCap(Paint.Cap.ROUND);
        for (int side = -1; side <= 1; side += 2) {
            for (int k = -10; k <= 10; k++) {
                double ang = Math.toRadians(k * 4.2);
                float x1 = cx + side * (float) Math.cos(ang) * r, y1 = cy + (float) Math.sin(ang) * r;
                float x2 = cx + side * (float) Math.cos(ang) * (r - (k % 5 == 0 ? 20 : 12) * s.dp), y2 = cy + (float) Math.sin(ang) * (r - (k % 5 == 0 ? 20 : 12) * s.dp);
                P.setStrokeWidth(2 * s.dp);
                P.setColor(a(acc(0xFFB9A8F0), 1f - Math.abs(k) / 12f));
                c.drawLine(x1, y1, x2, y2, P);
            }
        }
        String t = s.hh + ":" + s.mm;
        text(c, t, cx - 10 * s.dp, cy + 20 * s.dp, "sans-serif-light", Typeface.NORMAL, 62 * s.dp, acc(0xFFB9A8F0));
        reset();
        P.setStyle(Paint.Style.STROKE);
        P.setStrokeWidth(1.5f * s.dp);
        P.setColor(a(acc(0xFFB9A8F0), 0.9f));
        c.drawCircle(cx + s.w * 0.30f, cy - 8 * s.dp, 20 * s.dp, P);
        text(c, s.dayNum, cx + s.w * 0.30f, cy - 8 * s.dp + 6 * s.dp, "sans-serif", Typeface.NORMAL, 17 * s.dp, WHITE);
        small(c, s, sub(s, fmt("EEE, dd MMM").toUpperCase(Locale.getDefault())), cx, cy + 74 * s.dp, 0.6f);
    }

    /** The month spelled down the screen, one letter per line, fading into colour. */
    private static void letters(Canvas c, T s) {
        String m = fmt("MMMM").toUpperCase(Locale.getDefault());
        float step = Math.min(44 * s.dp, s.h * 0.46f / m.length());
        for (int k = 0; k < m.length(); k++) {
            float f = k / (float) Math.max(1, m.length() - 1);
            int col = Color.rgb((int) (255 + (Color.red(acc(0xFFE06060)) - 255) * f),
                    (int) (255 + (Color.green(acc(0xFFE06060)) - 255) * f), (int) (255 + (Color.blue(acc(0xFFE06060)) - 255) * f));
            text(c, m.substring(k, k + 1), s.w / 2f, s.h * 0.10f + k * step + step * 0.7f, "sans-serif-black", Typeface.NORMAL, step * 0.7f, col);
        }
        text(c, s.hh + ":" + s.mm + (s.h24 ? "" : " " + s.ampm), s.w / 2f, s.h * 0.64f, "sans-serif-medium", Typeface.NORMAL, 17 * s.dp, WHITE);
        if (s.showSec) small(c, s, s.ss + "s", s.w / 2f, s.h * 0.64f + 26 * s.dp, 0.6f);
    }

    /** A round watch with a glowing gradient rim and fine hands. */
    private static void watch(Canvas c, T s) {
        float cx = s.w / 2f, cy = s.h * 0.38f, r = s.w * 0.30f;
        reset();
        P.setStyle(Paint.Style.STROKE);
        P.setStrokeWidth(4 * s.dp);
        P.setShader(new SweepGradient(cx, cy, new int[]{a(WHITE, 0.15f), acc(0xFF7DE2FF), acc(0xFFFFC857), a(WHITE, 0.15f)}, null));
        c.drawCircle(cx, cy, r, P);
        reset();
        P.setStyle(Paint.Style.STROKE);
        P.setStrokeWidth(1.2f * s.dp);
        P.setColor(a(WHITE, 0.3f));
        for (int k = 0; k < 12; k++) {
            double ang = Math.toRadians(k * 30);
            c.drawLine(cx + (float) Math.sin(ang) * r * 0.88f, cy - (float) Math.cos(ang) * r * 0.88f,
                    cx + (float) Math.sin(ang) * r * 0.94f, cy - (float) Math.cos(ang) * r * 0.94f, P);
        }
        hands(c, s, cx, cy, r, a(WHITE, 0.9f), a(WHITE, 0.9f), 3 * s.dp, 2 * s.dp, s.showSec, acc(0xFFFFC857));
        reset();
        P.setColor(acc(0xFFFFC857));
        c.drawCircle(cx, cy, 4 * s.dp, P);
        small(c, s, fmt("EEE d MMM").toUpperCase(Locale.getDefault()), cx, cy + r + 44 * s.dp, 0.6f);
    }

    /** Hour in the accent colour over the minute in white. */
    private static void twoTone(Canvas c, T s) {
        float cy = s.h * 0.30f;
        stack(c, s, s.hh, s.mm, "sans-serif-medium", Typeface.NORMAL, 0.36f, 0.20f, cy, acc(0xFFF0A080), WHITE, 22 * s.dp);
        small(c, s, sub(s, fmt("EEE • d MMM").toUpperCase(Locale.getDefault())), s.w / 2f, cy + s.h * 0.22f, 0.6f);
    }

    /** Two blocks that blink and glance about; the time sits small below. */
    private static void eyes(Canvas c, T s) {
        float cx = s.w / 2f, cy = s.h * 0.28f, gap = 22 * s.dp, bw = 34 * s.dp, bh = 56 * s.dp;
        float ph = s.t % 4.5f, blink = ph < 0.18f ? 1f - (float) Math.sin(ph / 0.18f * Math.PI) * 0.9f : 1f;
        float look = (float) Math.sin(s.t * 0.6f) * 10 * s.dp;
        reset();
        P.setColor(WHITE);
        for (int k = -1; k <= 1; k += 2) {
            float x = cx + k * (gap / 2 + bw / 2) + look, h = bh * blink;
            R.set(x - bw / 2, cy - h / 2, x + bw / 2, cy + h / 2);
            c.drawRoundRect(R, 8 * s.dp, 8 * s.dp, P);
        }
        text(c, s.hh + ":" + s.mm + (s.showSec ? ":" + s.ss : ""), cx, cy + 110 * s.dp, "sans-serif-medium", Typeface.NORMAL, 22 * s.dp, WHITE);
    }

    /** An analog clock under a slanted cut, with a thin red second hand. */
    private static void cutAnalog(Canvas c, T s) {
        float cx = s.w / 2f, cy = s.h * 0.44f;
        PATH.reset();
        PATH.moveTo(0, s.h * 0.12f);
        PATH.lineTo(cx, s.h * 0.20f);
        PATH.lineTo(s.w, s.h * 0.12f);
        PATH.lineTo(s.w, s.h * 0.66f);
        PATH.lineTo(0, s.h * 0.66f);
        PATH.close();
        reset();
        P.setColor(0xFF17181B);
        c.drawPath(PATH, P);
        small(c, s, fmt("EEEE dd").toUpperCase(Locale.getDefault()), cx, s.h * 0.07f, 0.85f);
        float min = s.minute + s.second / 60f, hour = (s.hour24 % 12) + min / 60f;
        reset();
        P.setStyle(Paint.Style.STROKE);
        P.setStrokeCap(Paint.Cap.ROUND);
        P.setColor(hourCol(WHITE));
        P.setStrokeWidth(9 * s.dp);
        line(c, cx, cy, hour * 30f, s.w * 0.22f);
        P.setStrokeWidth(8 * s.dp);
        P.setColor(minCol(WHITE));
        line(c, cx, cy, min * 6f, s.w * 0.34f);
        P.setColor(secCol(acc(0xFFB2284A)));
        P.setStrokeWidth(2.5f * s.dp);
        if (s.showSec) line(c, cx, cy, s.secF * 6f, s.w * 0.38f);
        reset();
        P.setColor(WHITE);
        c.drawCircle(cx, cy, 6 * s.dp, P);
    }

    private static void heartPath(Path p, float cx, float cy, float k) {
        p.reset();
        p.moveTo(cx, cy + 0.9f * k);
        p.cubicTo(cx - 1.5f * k, cy - 0.1f * k, cx - 0.8f * k, cy - 1.1f * k, cx, cy - 0.4f * k);
        p.cubicTo(cx + 0.8f * k, cy - 1.1f * k, cx + 1.5f * k, cy - 0.1f * k, cx, cy + 0.9f * k);
        p.close();
    }

    /** Hour and minute with a small beating heart between them. */
    private static void heart(Canvas c, T s) {
        float cx = s.w / 2f, cy = s.h * 0.30f, size = s.w * 0.17f;
        float beat = 1f + 0.14f * (float) Math.max(0, Math.sin(s.t * 6.5f)) * (float) Math.max(0, Math.sin(s.t * 1.2f + 1.5f) + 0.5f);
        text(c, s.hh, cx - size * 1.45f, cy + size * 0.3f, "sans-serif-medium", Typeface.NORMAL, size, WHITE);
        text(c, s.mm, cx + size * 1.45f, cy + size * 0.3f, "sans-serif-medium", Typeface.NORMAL, size, WHITE);
        heartPath(PATH, cx, cy - size * 0.1f, size * 0.30f * beat);
        reset();
        P.setColor(acc(0xFFE8B84A));
        c.drawPath(PATH, P);
        small(c, s, sub(s, fmt("EEEE, dd MMMM")), cx, cy + size * 1.0f, 0.65f);
    }

    /** A scalloped dial with two thick hands that fold into a tick. */
    private static void scallop(Canvas c, T s) {
        float cx = s.w / 2f, cy = s.h * 0.38f, r = s.w * 0.30f;
        PATH.reset();
        for (int k = 0; k <= 360; k++) {
            double ang = Math.toRadians(k);
            float rr = r * (1f + 0.05f * (float) Math.cos(ang * 12));
            float x = cx + (float) Math.sin(ang) * rr, y = cy - (float) Math.cos(ang) * rr;
            if (k == 0) PATH.moveTo(x, y); else PATH.lineTo(x, y);
        }
        PATH.close();
        reset();
        P.setStyle(Paint.Style.STROKE);
        P.setStrokeWidth(2 * s.dp);
        P.setColor(a(WHITE, 0.8f));
        c.drawPath(PATH, P);
        hands(c, s, cx, cy, r * 1.15f, a(acc(0xFFD3DCE4), 1f), a(acc(0xFFD3DCE4), 1f), 14 * s.dp, 12 * s.dp, s.showSec, acc(0xFFFFC857));
        small(c, s, fmt("EEE, dd MMM").toUpperCase(Locale.getDefault()), cx, cy + r + 50 * s.dp, 0.6f);
    }

    /** The time on its side, with the date running along it. */
    private static void sideways(Canvas c, T s) {
        String t = s.hh + ":" + s.mm + (s.showSec ? ":" + s.ss : "");
        float size = fit(t, "sans-serif-medium", Typeface.NORMAL, s.h * 0.62f, 56 * s.dp);
        float px = s.w * 0.36f, py = s.h * 0.84f;
        c.save();
        c.rotate(-90, px, py); // text now runs upward from the bottom
        font("sans-serif-medium", Typeface.NORMAL, size, WHITE);
        c.drawText(t, px, py, P);
        font("sans-serif-light", Typeface.NORMAL, 15 * s.dp, a(TEXTC, 0.8f));
        P.setLetterSpacing(0.1f);
        c.drawText(fmt("EEE, d MMMM").toUpperCase(Locale.getDefault()), px, py - size - 10 * s.dp, P); // on the line to its left
        c.restore();
    }

    /** Big near-white bold digits stacked, day at the top. */
    private static void boldStack(Canvas c, T s) {
        small(c, s, sub(s, fmt("EEEE dd")), s.w / 2f, s.h * 0.07f, 0.75f);
        stack(c, s, s.hh, s.mm, "sans-serif-medium", Typeface.BOLD, 0.52f, 0.52f, s.h * 0.12f, WHITE, WHITE, 16 * s.dp);
    }

    /** A framed pair of digits split by a hairline, with the day above. */
    private static void boxed(Canvas c, T s) {
        float cx = s.w / 2f, cy = s.h * 0.34f, bw = 116 * s.dp, bh = 160 * s.dp;
        text(c, sub(s, fmt("EEEE d")), cx, s.h * 0.10f, "sans-serif-medium", Typeface.NORMAL, 20 * s.dp, WHITE);
        reset();
        P.setStyle(Paint.Style.STROKE);
        P.setStrokeWidth(1.5f * s.dp);
        P.setColor(a(WHITE, 0.85f));
        c.drawRect(cx - bw / 2, cy - bh / 2, cx + bw / 2, cy + bh / 2, P);
        P.setStrokeWidth(1 * s.dp);
        P.setColor(a(WHITE, 0.4f));
        c.drawLine(cx - bw * 0.3f, cy, cx + bw * 0.3f, cy, P);
        text(c, s.hh, cx, cy - 22 * s.dp, "sans-serif-light", Typeface.NORMAL, 56 * s.dp, WHITE);
        text(c, s.mm, cx, cy + 58 * s.dp, "sans-serif-light", Typeface.NORMAL, 56 * s.dp, WHITE);
    }

    /** A dark rounded panel with the date on top and a huge bold time filling it. */
    private static void panel(Canvas c, T s) {
        float pw = s.w * 0.90f, ph = pw * 0.52f, x = (s.w - pw) / 2f, y = s.h * 0.08f;
        reset();
        P.setShader(new LinearGradient(0, y, 0, y + ph, 0xFF26282C, 0xFF141518, Shader.TileMode.CLAMP));
        R.set(x, y, x + pw, y + ph);
        c.drawRoundRect(R, 30 * s.dp, 30 * s.dp, P);
        reset();
        P.setStyle(Paint.Style.STROKE);
        P.setStrokeWidth(1.2f * s.dp);
        P.setColor(a(WHITE, 0.12f));
        c.drawRoundRect(R, 30 * s.dp, 30 * s.dp, P);
        small(c, s, sub(s, fmt("EEE d MMM")), s.w / 2f, y + 44 * s.dp, 0.9f);
        String t = s.hh + ":" + s.mm;
        float size = fit(t, "sans-serif-medium", Typeface.BOLD, pw * 0.90f, 400 * s.dp);
        font("sans-serif-medium", Typeface.BOLD, size, WHITE);
        android.graphics.Rect r = new android.graphics.Rect();
        P.getTextBounds(t, 0, t.length(), r);
        c.drawText(t, s.w / 2f - width(t) / 2f, y + ph - (ph - 52 * s.dp - r.height()) / 2f - 4 * s.dp, P);
    }

    /** Fat silver stacked digits inside four corner brackets, the date underneath. */
    private static void bracket(Canvas c, T s, String face, int style, boolean silver) {
        float cx = s.w / 2f, bw = s.w * 0.62f, top = s.h * 0.08f;
        float size = fit("00", face, style, bw * 0.78f, 400 * s.dp);
        android.graphics.Rect r = new android.graphics.Rect();
        font(face, style, size, WHITE);
        P.getTextBounds("00", 0, 2, r);
        float cap = r.height(), gap = 26 * s.dp, pad = 26 * s.dp;
        float y1 = top + pad + cap, y2 = y1 + gap + cap;
        int[] cols = {a(WHITE, 1f), a(WHITE, 0.55f)};
        for (int k = 0; k < 2; k++) {
            float base = k == 0 ? y1 : y2;
            font(face, style, size, WHITE);
            if (silver) P.setShader(new LinearGradient(0, base - cap, 0, base, cols[0], cols[1], Shader.TileMode.CLAMP));
            String t = k == 0 ? s.hh : s.mm;
            c.drawText(t, cx - width(t) / 2f, base, P);
        }
        float bottom = y2 + 46 * s.dp;
        reset();
        P.setStyle(Paint.Style.STROKE);
        P.setStrokeWidth(2.5f * s.dp);
        P.setStrokeCap(Paint.Cap.SQUARE);
        P.setColor(a(WHITE, 0.9f));
        float l = cx - bw / 2f, rgt = cx + bw / 2f, arm = 22 * s.dp;
        float[][] corners = {{l, top, 1, 1}, {rgt, top, -1, 1}, {l, bottom, 1, -1}, {rgt, bottom, -1, -1}};
        for (float[] q : corners) {
            c.drawLine(q[0], q[1], q[0] + q[2] * arm, q[1], P);
            c.drawLine(q[0], q[1], q[0], q[1] + q[3] * arm, P);
        }
        small(c, s, sub(s, fmt("EEE d MMMM")), cx, bottom - 12 * s.dp, 1f);
    }

    /** Chalk-sketch digits: outlined and filled with diagonal hatching, the date written below. */
    private static void chalk(Canvas c, T s) {
        String t = s.hh + ":" + s.mm;
        float size = fit(t, "serif", Typeface.NORMAL, s.w * 0.90f, 400 * s.dp);
        font("serif", Typeface.NORMAL, size, WHITE);
        android.graphics.Rect r = new android.graphics.Rect();
        P.getTextBounds(t, 0, t.length(), r);
        float x = s.w / 2f - width(t) / 2f, base = s.h * 0.10f + r.height();
        PATH.reset();
        P.getTextPath(t, 0, t.length(), x, base, PATH);
        c.save();
        c.clipPath(PATH);
        reset();
        P.setStyle(Paint.Style.STROKE);
        P.setStrokeWidth(1.6f * s.dp);
        P.setColor(a(WHITE, 0.75f));
        float step = 6 * s.dp, top = base - r.height(), h = r.height();
        for (float d = -h; d < s.w; d += step) c.drawLine(x + d, base, x + d + h, top, P);
        P.setColor(a(WHITE, 0.35f));
        for (float d = -h + step / 2; d < s.w; d += step * 2) c.drawLine(x + d + h, base, x + d, top, P);
        c.restore();
        reset();
        P.setStyle(Paint.Style.STROKE);
        P.setStrokeWidth(2.4f * s.dp);
        P.setStrokeJoin(Paint.Join.ROUND);
        P.setColor(WHITE);
        c.drawPath(PATH, P);
        text(c, sub(s, fmt("EEE d MMMM")), s.w / 2f, base + 52 * s.dp, "casual", Typeface.NORMAL, 24 * s.dp, a(TEXTC, 0.95f));
    }

    /** A stencil-cut time with the written date above. */
    private static void stencil(Canvas c, T s) {
        String t = s.hh + ":" + s.mm;
        float size = fit(t, "sans-serif-medium", Typeface.BOLD, s.w * 0.84f, 400 * s.dp);
        font("sans-serif-medium", Typeface.BOLD, size, WHITE);
        android.graphics.Rect r = new android.graphics.Rect();
        P.getTextBounds("0", 0, 1, r);
        float cap = r.height(), x0 = s.w / 2f - width(t) / 2f, base = s.h * 0.17f + cap;
        text(c, sub(s, fmt("EEEE, MMMM d")), s.w / 2f, s.h * 0.09f, "sans-serif-medium", Typeface.NORMAL, 24 * s.dp, a(TEXTC, 0.95f));
        font("sans-serif-medium", Typeface.BOLD, size, WHITE);
        c.drawText(t, x0, base, P);
        reset();
        P.setColor(Color.BLACK);
        for (int i = 0; i < t.length(); i++) {
            if (t.charAt(i) == ':') continue;
            font("sans-serif-medium", Typeface.BOLD, size, WHITE);
            float x = x0 + width(t.substring(0, i)), dw = width(t.substring(i, i + 1));
            reset();
            P.setColor(Color.BLACK);
            c.drawRect(x, base - cap * 0.58f, x + dw * 0.30f, base - cap * 0.52f, P);
            c.drawRect(x + dw * 0.70f, base - cap * 0.34f, x + dw, base - cap * 0.28f, P);
        }
    }

    private static void ring(Canvas c, T s, float cx, float cy, float r, float frac, int color) {
        reset();
        P.setStyle(Paint.Style.STROKE);
        P.setStrokeWidth(7 * s.dp);
        P.setStrokeCap(Paint.Cap.ROUND);
        P.setColor(a(WHITE, 0.25f));
        R.set(cx - r, cy - r, cx + r, cy + r);
        c.drawArc(R, 0, 360, false, P);
        P.setColor(color);
        c.drawArc(R, -90, 360 * Math.max(0.02f, Math.min(1f, frac)), false, P);
    }

    /** A small phone outline, drawn inside the right-hand ring. */
    private static void phoneIcon(Canvas c, T s, float cx, float cy) {
        reset();
        P.setStyle(Paint.Style.STROKE);
        P.setStrokeWidth(2.4f * s.dp);
        P.setColor(WHITE);
        R.set(cx - 9 * s.dp, cy - 16 * s.dp, cx + 9 * s.dp, cy + 16 * s.dp);
        c.drawRoundRect(R, 5 * s.dp, 5 * s.dp, P);
        P.setStrokeCap(Paint.Cap.ROUND);
        c.drawLine(cx - 3 * s.dp, cy + 11 * s.dp, cx + 3 * s.dp, cy + 11 * s.dp, P);
    }

    /** The big time with the date over it, up to three other cities under it, the battery and the storage. */
    private static void world(Canvas c, T s) {
        float cx = s.w / 2f;
        text(c, sub(s, fmt("EEEE, MMMM d")), cx, s.h * 0.09f, "sans-serif-medium", Typeface.BOLD, 24 * s.dp, WHITE);
        String t = s.hh + ":" + s.mm;
        float size = fit(t, "sans-serif-medium", Typeface.BOLD, s.w * 0.84f, 400 * s.dp);
        font("sans-serif-medium", Typeface.BOLD, size, WHITE);
        android.graphics.Rect r = new android.graphics.Rect();
        P.getTextBounds("0", 0, 1, r);
        float base = s.h * 0.09f + 36 * s.dp + r.height();
        c.drawText(t, cx - width(t) / 2f, base, P);
        float y = base + 60 * s.dp, rowH = 34 * s.dp;
        int rows = 0;
        for (int i = 0; i < 3; i++) {
            String[] z = zoneInfo(s, ZONES[i]);
            if (z == null) continue;
            textL(c, z[0], cx - 96 * s.dp, y + rows * rowH, "sans-serif-medium", Typeface.BOLD, 19 * s.dp, WHITE);
            textL(c, z[1], cx - 6 * s.dp, y + rows * rowH, "sans-serif-medium", Typeface.NORMAL, 19 * s.dp, WHITE);
            textL(c, z[2], cx + 78 * s.dp, y + rows * rowH, "sans-serif-medium", Typeface.BOLD, 19 * s.dp, a(WHITE, 0.8f));
            rows++;
        }
        float ry = y + Math.max(1, rows) * rowH * 0.5f - 12 * s.dp, rr = 36 * s.dp;
        // left: the battery; right: a phone with how full its storage is
        float bat = s.battery < 0 ? 0f : s.battery / 100f;
        ring(c, s, s.w * 0.15f, ry, rr, bat, s.charging ? acc(0xFF7CE38B) : (s.battery >= 0 && s.battery <= 15 ? 0xFFFF6B6B : WHITE));
        text(c, s.battery < 0 ? "--" : s.battery + "%", s.w * 0.15f, ry + 7 * s.dp, "sans-serif-medium", Typeface.BOLD, 19 * s.dp, WHITE);
        small(c, s, s.charging ? "CHARGING" : "BATTERY", s.w * 0.15f, ry + rr + 28 * s.dp, 0.6f);
        ring(c, s, s.w * 0.85f, ry, rr, s.storage, WHITE);
        phoneIcon(c, s, s.w * 0.85f, ry);
        small(c, s, Math.round(s.storage * 100) + "% STORAGE", s.w * 0.85f, ry + rr + 28 * s.dp, 0.6f);
    }

    /** One rounded tile per chosen city: the name curved over the top, hour over minute, and the day. */
    private static void cityTiles(Canvas c, T s) {
        java.util.List<String> ids = new java.util.ArrayList<>();
        for (String z : ZONES) if (z != null && !z.isEmpty()) ids.add(z);
        if (ids.isEmpty()) ids.add(java.util.TimeZone.getDefault().getID());
        int n = ids.size();
        float gap = 14 * s.dp, tw = Math.min((s.w * 0.92f - gap * (n - 1)) / n, s.w * 0.34f), th = tw * 1.12f;
        float x0 = (s.w - (n * tw + (n - 1) * gap)) / 2f, y = s.h * 0.10f;
        for (int i = 0; i < n; i++) {
            java.util.TimeZone tz = java.util.TimeZone.getTimeZone(ids.get(i));
            java.util.Calendar cal = java.util.Calendar.getInstance(tz);
            int hr = cal.get(java.util.Calendar.HOUR_OF_DAY);
            if (!s.h24) { hr %= 12; if (hr == 0) hr = 12; }
            String hh = s.h24 && hr < 10 ? "0" + hr : String.valueOf(hr);
            String mm = (cal.get(java.util.Calendar.MINUTE) < 10 ? "0" : "") + cal.get(java.util.Calendar.MINUTE);
            String id = ids.get(i);
            String city = (id.contains("/") ? id.substring(id.lastIndexOf('/') + 1).replace('_', ' ') : id);
            float x = x0 + i * (tw + gap), cx = x + tw / 2f;
            reset();
            P.setColor(ACC != 0 ? a(ACC, 0.22f) : 0xFF3B2F28);
            R.set(x, y, x + tw, y + th);
            c.drawRoundRect(R, tw * 0.22f, tw * 0.22f, P);
            // the city name along an arc over the digits
            float ar = tw * 0.52f, acy = y + th * 0.30f + ar * 0.55f;
            font("sans-serif-medium", Typeface.BOLD, 11 * s.dp, a(TEXTC, 0.9f));
            P.setLetterSpacing(0.08f);
            float arcLen = (float) Math.toRadians(120) * ar;
            PATH.reset();
            R.set(cx - ar, acy - ar, cx + ar, acy + ar);
            PATH.addArc(R, 210, 120);
            c.drawTextOnPath(city, PATH, Math.max(0, (arcLen - width(city)) / 2f), 0, P);
            // hour over minute
            float size = fit("00", "sans-serif-medium", Typeface.BOLD, tw * 0.56f, 200 * s.dp);
            font("sans-serif-medium", Typeface.BOLD, size, WHITE);
            android.graphics.Rect r = new android.graphics.Rect();
            P.getTextBounds("00", 0, 2, r);
            float cap = r.height(), top = y + th * 0.34f, g = 8 * s.dp;
            text(c, hh, cx - 6 * s.dp, top + cap, "sans-serif-medium", Typeface.BOLD, size, acc(0xFFF2B98A));
            text(c, mm, cx - 6 * s.dp, top + 2 * cap + g, "sans-serif-medium", Typeface.BOLD, size, acc(0xFFF2B98A));
            // the day, in a small badge
            reset();
            P.setColor(a(WHITE, 0.22f));
            R.set(x + tw - 26 * s.dp, y + th * 0.52f, x + tw - 8 * s.dp, y + th * 0.52f + 18 * s.dp);
            c.drawRoundRect(R, 5 * s.dp, 5 * s.dp, P);
            text(c, String.valueOf(cal.get(java.util.Calendar.DAY_OF_MONTH)), R.centerX(), R.centerY() + 4.5f * s.dp, "sans-serif-medium", Typeface.BOLD, 11 * s.dp, WHITE);
        }
        small(c, s, sub(s, fmt("EEE d MMM").toUpperCase(Locale.getDefault())), s.w / 2f, y + th + 40 * s.dp, 0.7f);
    }

    /** Just two rounded hands that make a tick mark. */
    private static void checkHands(Canvas c, T s) {
        float cx = s.w / 2f, cy = s.h * 0.38f, r = s.w * 0.36f;
        float min = s.minute + s.second / 60f, hour = (s.hour24 % 12) + min / 60f;
        for (int pass = 0; pass < 2; pass++) {
            reset();
            P.setStyle(Paint.Style.STROKE);
            P.setStrokeCap(Paint.Cap.ROUND);
            float grow = pass == 0 ? 0 : -5 * s.dp;
            P.setStrokeWidth(18 * s.dp + grow);
            P.setColor(pass == 0 ? hourCol(WHITE) : Color.BLACK);
            line(c, cx, cy, hour * 30f, r * 0.42f);
            P.setColor(pass == 0 ? minCol(WHITE) : Color.BLACK);
            line(c, cx, cy, min * 6f, r * 0.72f);
        }
        if (s.showSec) {
            reset();
            P.setStyle(Paint.Style.STROKE);
            P.setStrokeCap(Paint.Cap.ROUND);
            P.setColor(secCol(acc(0xFFFF6B6B)));
            P.setStrokeWidth(2 * s.dp);
            line(c, cx, cy, s.secF * 6f, r * 0.85f);
        }
        small(c, s, fmt("EEEE dd").toUpperCase(Locale.getDefault()), cx, cy + r + 50 * s.dp, 0.6f);
    }
}
