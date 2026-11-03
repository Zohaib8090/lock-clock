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
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ImageSpan;
import android.view.Gravity;
import android.view.View;
import android.view.animation.OvershootInterpolator;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Charging display modelled on One UI's lock screen, from a capture of the real thing:
 * on plugging in, a white pill with a teal bolt and the percentage appears for a few seconds, and
 * under it the text "Super fast charging: 25%" over "37 m until 80%". A few seconds later the
 * first line turns into a bolt and "25%", and that text stays. It sits at the bottom, above the
 * player, like One UI's bottom bar.
 */
public class ChargingBadge extends LinearLayout {
    private static final long CHIP_MS = 3600;
    private static final long INTRO_MS = 8000;

    private final ChipView chip;
    private final TextView text;
    private final android.os.Handler handler = new android.os.Handler(android.os.Looper.getMainLooper());
    private BatteryInfo last;
    private boolean showText = true;
    private boolean intro;
    private boolean suppressed;

    public ChargingBadge(Context c) {
        super(c);
        setOrientation(VERTICAL);
        setGravity(Gravity.CENTER_HORIZONTAL);
        chip = new ChipView(c);
        chip.setVisibility(GONE);
        LayoutParams cp = new LayoutParams(Ui.dp(c, 230), Ui.dp(c, 56));
        cp.bottomMargin = Ui.dp(c, 10);
        addView(chip, cp);
        text = Ui.text(c, "", 15, 0xFFFFFFFF, false);
        text.setGravity(Gravity.CENTER);
        text.setLineSpacing(0, 1.1f);
        addView(text, new LayoutParams(-2, -2));
        setVisibility(GONE);
    }

    /** True while the charging capsule is on screen: the text above it would just repeat it. */
    void setSuppressed(boolean s) {
        suppressed = s;
        render();
    }

    /** Refreshes the numbers; hides everything when unplugged. showText: keep the text visible. */
    void update(BatteryInfo b, boolean showText) {
        last = b;
        this.showText = showText;
        if (!b.plugged) {
            handler.removeCallbacksAndMessages(null);
            chip.setVisibility(GONE);
            setVisibility(GONE);
            return;
        }
        setVisibility(VISIBLE);
        chip.percent = b.percent;
        chip.invalidate();
        render();
    }

    private void render() {
        BatteryInfo b = last;
        if (b == null) return;
        boolean visible = (showText || intro) && !suppressed; // the capsule already says it, so hide the text then
        text.setVisibility(visible ? VISIBLE : GONE);
        if (!visible) return;
        String time = b.timeLabel();
        SpannableStringBuilder s = new SpannableStringBuilder();
        if (intro) {
            s.append(b.speedLabel()).append(": ").append(b.percent + "%");
        } else {
            Drawable bolt = getContext().getDrawable(R.drawable.ic_bolt).mutate();
            int sz = Ui.dp(getContext(), 15);
            bolt.setBounds(0, 0, sz, sz);
            s.append(" ");
            s.setSpan(new ImageSpan(bolt, ImageSpan.ALIGN_BASELINE), 0, 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            s.append(" ").append(b.percent + "%");
        }
        if (time != null) s.append("\n").append(time);
        text.setText(s);
    }

    /** The plug-in sequence: the pill pops in, holds, and leaves; the intro text switches later. */
    void play(BatteryInfo b) {
        update(b, showText);
        handler.removeCallbacksAndMessages(null);
        intro = true;
        render();
        handler.postDelayed(() -> { intro = false; render(); }, INTRO_MS);
    }

    /** The white pill: teal circle with a dark bolt and the percentage. */
    private static final class ChipView extends View {
        int percent;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF r = new RectF();
        private final float dp;
        private final Drawable bolt;

        ChipView(Context c) {
            super(c);
            dp = c.getResources().getDisplayMetrics().density;
            bolt = c.getDrawable(R.drawable.ic_bolt).mutate();
            bolt.setTint(0xFF0B3B36);
        }

        @Override
        protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight();
            p.setStyle(Paint.Style.FILL);
            p.setColor(0xFFFFFFFF);
            r.set(0, 0, w, h);
            c.drawRoundRect(r, h / 2, h / 2, p);

            float cr = 22 * dp, cx = 4 * dp + cr, cy = h / 2f;
            p.setColor(0xFF3DDBC8);
            c.drawCircle(cx, cy, cr, p);
            int bs = (int) (22 * dp);
            bolt.setBounds((int) (cx - bs / 2f), (int) (cy - bs / 2f), (int) (cx + bs / 2f), (int) (cy + bs / 2f));
            bolt.draw(c);

            p.setColor(0xFF14171A);
            p.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
            p.setTextSize(24 * dp);
            String t = percent + "%";
            float tx = cx + cr + 16 * dp;
            c.drawText(t, tx, cy + 8.5f * dp, p);

        }
    }
}
