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
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.drawable.Drawable;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

/** Weather, next calendar event and unread-notification icons, stacked under the clock and date. */
public class InfoStrip extends LinearLayout {
    private final int color;
    private final LinearLayout weatherRow, iconRow;
    private final WeatherIcon weatherIcon;
    private final TextView temp, event, alarm;
    private final LinearLayout alarmRow;

    public InfoStrip(Context c) {
        super(c);
        setOrientation(VERTICAL);
        setGravity(Gravity.CENTER_HORIZONTAL);
        int t = Prefs.colorText(c);
        color = t != 0 ? t : Ui.MUTED;

        weatherRow = Ui.row(c);
        weatherRow.setGravity(Gravity.CENTER);
        weatherIcon = new WeatherIcon(c, color);
        weatherRow.addView(weatherIcon, new LayoutParams(Ui.dp(c, 22), Ui.dp(c, 22)));
        temp = Ui.text(c, "", 16, color, false);
        LayoutParams tp = new LayoutParams(-2, -2);
        tp.leftMargin = Ui.dp(c, 6);
        weatherRow.addView(temp, tp);
        addView(weatherRow, new LayoutParams(-2, -2));

        event = Ui.text(c, "", 15, color, false);
        event.setGravity(Gravity.CENTER);
        event.setSingleLine(true);
        event.setEllipsize(android.text.TextUtils.TruncateAt.END);
        addView(event, Ui.lp(-2, -2, Ui.dp(c, 6)));

        alarmRow = Ui.row(c);
        alarmRow.setGravity(Gravity.CENTER);
        ImageView ai = new ImageView(c);
        ai.setImageResource(R.drawable.ic_alarm);
        ai.setColorFilter(color, PorterDuff.Mode.SRC_IN);
        alarmRow.addView(ai, new LayoutParams(Ui.dp(c, 16), Ui.dp(c, 16)));
        alarm = Ui.text(c, "", 15, color, false);
        alarm.setGravity(Gravity.CENTER);
        LayoutParams ap = new LayoutParams(-2, -2);
        ap.leftMargin = Ui.dp(c, 5);
        alarmRow.addView(alarm, ap);
        addView(alarmRow, Ui.lp(-2, -2, Ui.dp(c, 6)));
        alarmRow.setVisibility(GONE);

        iconRow = Ui.row(c);
        iconRow.setGravity(Gravity.CENTER);
        addView(iconRow, Ui.lp(-2, -2, Ui.dp(c, 10)));
        setWeather(null, 0);
        setEvent(null);
        setIcons(null);
    }

    void setWeather(String t, int kind) {
        weatherRow.setVisibility(t == null ? GONE : VISIBLE);
        if (t == null) return;
        temp.setText(t);
        weatherIcon.kind = kind;
        weatherIcon.invalidate();
    }

    void setEvent(String text) {
        event.setVisibility(text == null ? GONE : VISIBLE);
        if (text != null) event.setText(text);
    }

    void setAlarm(String text) {
        alarmRow.setVisibility(text == null ? GONE : VISIBLE);
        if (text != null) alarm.setText(text);
    }

    void setIcons(List<Drawable> icons) {
        iconRow.removeAllViews();
        iconRow.setVisibility(icons == null || icons.isEmpty() ? GONE : VISIBLE);
        if (icons == null) return;
        int s = Ui.dp(getContext(), 20), gap = Ui.dp(getContext(), 7);
        for (Drawable d : icons) {
            ImageView v = new ImageView(getContext());
            v.setImageDrawable(d);
            v.setColorFilter(color, PorterDuff.Mode.SRC_IN);
            LayoutParams lp = new LayoutParams(s, s);
            lp.leftMargin = gap;
            lp.rightMargin = gap;
            iconRow.addView(v, lp);
        }
    }

    /** A small line-drawn weather symbol, so no coloured emoji lights up the always-on screen. */
    private static final class WeatherIcon extends View {
        int kind;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        WeatherIcon(Context c, int color) {
            super(c);
            p.setColor(color);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeWidth(Ui.dp(c, 1.6f));
        }

        @Override
        protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight();
            switch (kind) {
                case WeatherInfo.CLEAR: sun(c, w / 2, h / 2, w * 0.2f); break;
                case WeatherInfo.PARTLY: sun(c, w * 0.62f, h * 0.36f, w * 0.15f); cloud(c, w, h, 0.12f); break;
                case WeatherInfo.CLOUDY: cloud(c, w, h, 0f); break;
                case WeatherInfo.FOG:
                    cloud(c, w, h, -0.08f);
                    c.drawLine(w * 0.2f, h * 0.78f, w * 0.8f, h * 0.78f, p);
                    c.drawLine(w * 0.3f, h * 0.92f, w * 0.7f, h * 0.92f, p);
                    break;
                case WeatherInfo.RAIN:
                    cloud(c, w, h, -0.1f);
                    for (int i = 0; i < 3; i++) c.drawLine(w * (0.32f + i * 0.18f), h * 0.74f, w * (0.26f + i * 0.18f), h * 0.94f, p);
                    break;
                case WeatherInfo.SNOW:
                    cloud(c, w, h, -0.1f);
                    p.setStyle(Paint.Style.FILL);
                    for (int i = 0; i < 3; i++) c.drawCircle(w * (0.3f + i * 0.2f), h * (i == 1 ? 0.92f : 0.82f), w * 0.04f, p);
                    p.setStyle(Paint.Style.STROKE);
                    break;
                default: // storm
                    cloud(c, w, h, -0.1f);
                    c.drawLine(w * 0.52f, h * 0.7f, w * 0.4f, h * 0.84f, p);
                    c.drawLine(w * 0.4f, h * 0.84f, w * 0.58f, h * 0.84f, p);
                    c.drawLine(w * 0.58f, h * 0.84f, w * 0.46f, h * 0.98f, p);
            }
        }

        private void sun(Canvas c, float x, float y, float r) {
            c.drawCircle(x, y, r, p);
            for (int i = 0; i < 8; i++) {
                double a = i * Math.PI / 4;
                c.drawLine(x + (float) Math.cos(a) * (r + r * 0.5f), y + (float) Math.sin(a) * (r + r * 0.5f),
                        x + (float) Math.cos(a) * (r + r * 1.0f), y + (float) Math.sin(a) * (r + r * 1.0f), p);
            }
        }

        /** Cloud outline; dy moves it up (negative) or down as a fraction of the height. */
        private void cloud(Canvas c, float w, float h, float dy) {
            float y = h * (0.62f + dy);
            android.graphics.Path path = new android.graphics.Path();
            path.moveTo(w * 0.22f, y);
            path.arcTo(w * 0.08f, y - h * 0.2f, w * 0.36f, y + h * 0.08f, 90, 180, false);
            path.arcTo(w * 0.24f, y - h * 0.46f, w * 0.64f, y - h * 0.06f, 180, 180, false);
            path.arcTo(w * 0.56f, y - h * 0.3f, w * 0.9f, y + h * 0.08f, 270, 180, false);
            path.close();
            c.drawPath(path, p);
        }
    }
}
