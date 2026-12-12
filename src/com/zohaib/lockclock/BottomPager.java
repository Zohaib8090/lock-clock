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
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;

/**
 * The bottom tile of the clock screen. It holds the music player and the charging capsule as two
 * pages you swipe between vertically: swipe up for the capsule, down for the player. Plugging in
 * brings the capsule up for a few seconds. The capsule is a small pill you tap to expand, or
 * always the big one if that is chosen.
 */
public class BottomPager extends FrameLayout {
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final ChargeCapsule capsule;
    private final int slop;
    private MusicCard music;
    private LiveCard live;
    /** What the first page holds: the live notifications card stacked on the player, bottom aligned. */
    private LinearLayout player;
    private boolean charging, swipeEnabled = true, capsuleBig, wasCharging, userPicked, first = true, lastAvail;
    private int page; // 0 = player, 1 = capsule
    private float downX, downY, lastDy;
    private boolean dragging;
    private java.util.function.IntConsumer pageListener;

    public BottomPager(Context c) {
        super(c);
        slop = ViewConfiguration.get(c).getScaledTouchSlop();
        capsule = new ChargeCapsule(c);
        capsule.setVisibility(INVISIBLE);
        capsule.setOnClickListener(v -> {
            if (capsuleBig) return;
            capsule.setExpand(capsule.expand() > 0.5f ? 0f : 1f, true); // tap the small pill: open it
        });
        addView(capsule, new LayoutParams(-1, capsule.heightPx(), Gravity.BOTTOM));
        setClipChildren(false);
    }

    /** The first page: live notifications (if any) sit right above the player, in the player's own spot. */
    void setPlayer(MusicCard m, LiveCard l) {
        music = m;
        live = l;
        player = new LinearLayout(getContext());
        player.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = Ui.dp(getContext(), 8);
        player.addView(l, lp);
        if (m != null) player.addView(m, new LinearLayout.LayoutParams(-1, -2));
        addView(player, 0, new LayoutParams(-1, -2, Gravity.BOTTOM));
    }

    void setSwipeEnabled(boolean e) { swipeEnabled = e; }
    void setPageListener(java.util.function.IntConsumer l) { pageListener = l; }
    void setCapsuleBig(boolean b) { capsuleBig = b; capsule.setExpand(b ? 1f : 0f, false); }

    private boolean musicAvailable() {
        return (music != null && music.getVisibility() == VISIBLE) || (live != null && live.getVisibility() == VISIBLE);
    }
    private boolean twoPages() { return charging && musicAvailable(); }

    /** Called every few seconds. Picks the page from: charging, whether a player exists, and the user's choice. */
    void update(BatteryInfo b) {
        boolean avail = musicAvailable();
        charging = b.plugged;
        if (charging) capsule.set(b);
        if (first) { // already charging when the clock opened: not a plug-in, so no capsule pop-up
            first = false;
            wasCharging = charging;
            lastAvail = avail;
        }
        if (charging && !wasCharging) {
            pulse(b);
            lastAvail = avail;
            return;
        }
        if (!charging && wasCharging) handler.removeCallbacksAndMessages(null);
        int want = page;
        if (!charging) want = 0;                                   // nothing to show but the player
        else if (!avail) want = 1;                                 // no player: the capsule is the only tile
        else if (!lastAvail && !userPicked) want = 0;              // a player just appeared: show it
        if (want != page || avail != lastAvail) show(want, want != page);
        lastAvail = avail;
        wasCharging = charging;
    }

    /** Plug-in effect (also the Test button): the big capsule comes up, then hands back. */
    void pulse(BatteryInfo b) {
        charging = true;
        wasCharging = true;
        capsule.set(b);
        userPicked = false;
        handler.removeCallbacksAndMessages(null);
        show(1, true);
        capsule.setExpand(1f, true);
        handler.postDelayed(() -> {
            if (userPicked) return;
            if (musicAvailable()) show(0, true);
            else if (!capsuleBig) capsule.setExpand(0f, true); // nothing to hand back to: shrink to the small pill
        }, 5000);
    }

    private void show(int p, boolean animate) {
        page = p;
        if (pageListener != null) pageListener.accept(p);
        float h = Math.max(1, getHeight());
        applyPage(player, p == 0, -h, animate);   // the player leaves upward
        applyPage(capsule, p == 1, h, animate);  // the capsule rises from below
    }

    private void applyPage(View v, boolean in, float outY, boolean animate) {
        if (v == null) return;
        if (v == capsule && in) v.setVisibility(VISIBLE);
        float y = in ? 0f : outY;
        float alpha = in ? 1f : 0f;
        if (animate) {
            v.animate().translationY(y).alpha(alpha).setDuration(280).setInterpolator(new DecelerateInterpolator()).start();
        } else {
            v.animate().cancel();
            v.setTranslationY(y);
            v.setAlpha(alpha);
        }
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        super.onLayout(changed, l, t, r, b);
        if (changed && !dragging) show(page, false);
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent e) {
        if (!swipeEnabled || !twoPages()) return false;
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = e.getX();
                downY = e.getY();
                dragging = false;
                break;
            case MotionEvent.ACTION_MOVE:
                float dx = e.getX() - downX, dy = e.getY() - downY;
                if (Math.abs(dy) > slop && Math.abs(dy) > Math.abs(dx) * 1.5f) {
                    dragging = true;
                    lastDy = 0;
                    return true;
                }
                break;
            default:
                break;
        }
        return false;
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (!dragging) return super.onTouchEvent(e);
        float h = Math.max(1, getHeight());
        float dy = e.getY() - downY;
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_MOVE: {
                // swipe up goes from the player to the capsule, swipe down back; resist the other way
                boolean valid = (page == 0 && dy < 0) || (page == 1 && dy > 0);
                float move = valid ? dy : dy / 4f;
                lastDy = move;
                float frac = Math.min(1f, Math.abs(move) / h);
                View cur = page == 0 ? player : capsule, other = page == 0 ? capsule : player;
                cur.setTranslationY(move);
                cur.setAlpha(1f - frac);
                if (valid && other != null) {
                    other.setVisibility(VISIBLE);
                    other.setTranslationY(move + (page == 0 ? h : -h));
                    other.setAlpha(frac);
                }
                return true;
            }
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL: {
                boolean go = Math.abs(lastDy) > Math.min(h * 0.22f, 120 * getResources().getDisplayMetrics().density)
                        && ((page == 0 && lastDy < 0) || (page == 1 && lastDy > 0));
                dragging = false;
                if (go) userPicked = true;
                handler.removeCallbacksAndMessages(null);
                int target = go ? 1 - page : page;
                show(target, true);
                if (go && target == 1) capsule.setExpand(capsuleBig ? 1f : 0f, true);
                return true;
            }
            default:
                return true;
        }
    }
}
