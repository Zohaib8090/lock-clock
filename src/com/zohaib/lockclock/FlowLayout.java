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
import android.view.View;
import android.view.ViewGroup;

/** Left-to-right layout that wraps to a new line when a child does not fit. */
public class FlowLayout extends ViewGroup {
    private int gap;
    private boolean center;

    public FlowLayout(Context c, int gapPx, boolean centerRows) {
        super(c);
        gap = gapPx;
        center = centerRows;
    }

    @Override
    protected void onMeasure(int wSpec, int hSpec) {
        int maxW = MeasureSpec.getSize(wSpec);
        int x = 0, y = 0, rowH = 0;
        for (int i = 0; i < getChildCount(); i++) {
            View v = getChildAt(i);
            if (v.getVisibility() == GONE) continue;
            measureChild(v, MeasureSpec.makeMeasureSpec(maxW, MeasureSpec.AT_MOST),
                    MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
            if (x > 0 && x + v.getMeasuredWidth() > maxW) { x = 0; y += rowH + gap; rowH = 0; }
            x += v.getMeasuredWidth() + gap;
            rowH = Math.max(rowH, v.getMeasuredHeight());
        }
        setMeasuredDimension(maxW, y + rowH);
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        int maxW = r - l;
        int count = getChildCount();
        int i = 0, y = 0;
        while (i < count) {
            // collect one row
            int j = i, rowW = 0, rowH = 0;
            while (j < count) {
                View v = getChildAt(j);
                if (v.getVisibility() == GONE) { j++; continue; }
                int w = v.getMeasuredWidth();
                if (rowW > 0 && rowW + w > maxW) break;
                rowW += w + gap;
                rowH = Math.max(rowH, v.getMeasuredHeight());
                j++;
            }
            int x = center ? Math.max(0, (maxW - (rowW - gap)) / 2) : 0;
            for (int k = i; k < j; k++) {
                View v = getChildAt(k);
                if (v.getVisibility() == GONE) continue;
                v.layout(x, y, x + v.getMeasuredWidth(), y + v.getMeasuredHeight());
                x += v.getMeasuredWidth() + gap;
            }
            y += rowH + gap;
            i = Math.max(j, i + 1);
        }
    }
}
