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
import android.graphics.Paint;
import android.os.SystemClock;
import android.view.View;

/**
 * A progress bar for work with no known percentage: a short piece keeps sliding along the track.
 * Where it is comes from the clock, so the card can be rebuilt on every update without a jump, and
 * it draws only about 20 times a second, and only while it is on screen, to go easy on the battery.
 */
final class SweepBar extends View {
    private static final long SWEEP_MS = 2400, FRAME_MS = 50;
    private static final float PIECE = 0.3f; // of the bar's width

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

    SweepBar(Context c) { super(c); }

    @Override
    protected void onDraw(Canvas g) {
        float w = getWidth(), h = getHeight(), r = h / 2f;
        paint.setColor(Ui.LINE);
        g.drawRoundRect(0, 0, w, h, r, r, paint);
        float t = (SystemClock.uptimeMillis() % SWEEP_MS) / (float) SWEEP_MS;
        float left = -PIECE * w + t * (1 + PIECE) * w; // from just off the left end to just off the right
        float from = Math.max(0, left), to = Math.min(w, left + PIECE * w);
        paint.setColor(Ui.ACCENT);
        if (to > from) g.drawRoundRect(from, 0, to, h, r, r, paint);
        postInvalidateDelayed(FRAME_MS);
    }
}
