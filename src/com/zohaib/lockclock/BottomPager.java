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
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.GestureDetector;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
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
    private TorchCard torch;
    private FrameLayout musicHolder;
    private LinearLayout dots;
    private int slot;
    private final java.util.List<MediaNotificationListener.Live> liveItems = new java.util.ArrayList<>();
    /** What the first page holds: the live notifications card stacked on the player, bottom aligned. */
    private LinearLayout player;
    private boolean charging, swipeEnabled = true, capsuleBig, wasCharging, userPicked, first = true, lastAvail;
    private int page; // 0 = player, 1 = capsule
    private float downX, downY, lastDy;
    private boolean dragging;
    private java.util.function.IntConsumer pageListener;
    /** A faint picture of the next (or previous) item that follows the finger while swiping between items. */
    private ImageView preview;
    private int previewSlot = -1, previewH;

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

    /**
     * The first page is one slot shared by the player and the live notifications: the player first
     * (when there is one), then each live item. Swipe up to go to the next one and down to go back;
     * from the last one, swipe up again to reach the charging capsule while charging. Dots under it
     * show how many there are, and tapping one jumps to it.
     */
    void setPlayer(MusicCard m) {
        Context c = getContext();
        music = m;
        live = new LiveCard(c);
        player = new LinearLayout(c);
        player.setOrientation(LinearLayout.VERTICAL);
        if (m != null) {
            musicHolder = new FrameLayout(c);
            musicHolder.addView(m, new FrameLayout.LayoutParams(-1, -2));
            player.addView(musicHolder, new LinearLayout.LayoutParams(-1, -2));
        }
        torch = new TorchCard(c);
        torch.setListener(on -> {
            if (on) { // the torch just came on: show it
                slot = hasMusic() ? 1 : 0;
                if (page != 0) show(0, true);
            }
            refreshSlots();
        });
        player.addView(torch, new LinearLayout.LayoutParams(-1, -2));
        player.addView(live, new LinearLayout.LayoutParams(-1, -2));
        dots = new LinearLayout(c);
        dots.setGravity(Gravity.CENTER);
        dots.setVisibility(GONE);
        player.addView(dots, new LinearLayout.LayoutParams(-1, Ui.dp(c, 22)));
        addView(player, 0, new LayoutParams(-1, -2, Gravity.BOTTOM));
        preview = new ImageView(c);
        preview.setScaleType(ImageView.ScaleType.FIT_XY);
        preview.setVisibility(GONE);
        addView(preview, 1, new LayoutParams(-1, -2, Gravity.BOTTOM));
    }

    /**
     * Draws the item at slot {@code to} into the preview image without showing it: the player is
     * switched to that item, laid out off screen and drawn into a bitmap, then switched back, all
     * before the next frame, so nothing flickers.
     */
    private void preparePreview(int to) {
        if (previewSlot == to && preview.getDrawable() != null) return;
        int w = player.getWidth();
        if (w <= 0) return;
        int cur = slot;
        slot = to;
        refreshSlots();
        player.measure(MeasureSpec.makeMeasureSpec(w, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
        int ph = player.getMeasuredHeight() - (dots.getVisibility() == VISIBLE ? dots.getMeasuredHeight() : 0);
        Bitmap bm = null;
        if (ph > 0) {
            player.layout(player.getLeft(), 0, player.getLeft() + w, player.getMeasuredHeight());
            bm = Bitmap.createBitmap(w, ph, Bitmap.Config.ARGB_8888);
            player.draw(new Canvas(bm)); // the dots are left out: they stay with the real card
        }
        slot = cur;
        refreshSlots();
        player.requestLayout();
        previewSlot = to;
        previewH = ph;
        preview.setImageBitmap(bm);
        LayoutParams lp = (LayoutParams) preview.getLayoutParams();
        lp.height = Math.max(1, ph);
        lp.bottomMargin = dots.getVisibility() == VISIBLE ? dots.getHeight() : 0;
        preview.setLayoutParams(lp);
    }

    /** Places the preview under the card (next item) or above it (previous item), following the drag. */
    private void movePreview(float move, boolean next) {
        float curH = player.getHeight() - (dots.getVisibility() == VISIBLE ? dots.getHeight() : 0);
        float gap = Ui.dp(getContext(), 10);
        float home = next ? previewH + gap : -(curH + gap);
        float frac = Math.min(1f, Math.abs(move) / Math.max(1f, Math.abs(home)));
        preview.setVisibility(VISIBLE);
        preview.setTranslationY(home + move);
        preview.setAlpha(0.35f + 0.65f * frac); // faint at rest, solid as it arrives
        float s = 0.92f + 0.08f * frac;
        preview.setScaleX(s);
        preview.setScaleY(s);
    }

    private void hidePreview(boolean animate) {
        previewSlot = -1;
        if (preview == null || preview.getVisibility() != VISIBLE) return;
        if (!animate) { preview.animate().cancel(); preview.setVisibility(GONE); preview.setImageDrawable(null); return; }
        preview.animate().alpha(0f).setDuration(180).withEndAction(() -> {
            preview.setVisibility(GONE);
            preview.setImageDrawable(null);
        }).start();
    }

    /** The live notifications to show after the player; null or empty for none. */
    void setLive(java.util.List<MediaNotificationListener.Live> list) {
        liveItems.clear();
        if (list != null) liveItems.addAll(list);
        refreshSlots();
    }

    private void step(int by) {
        int n = slotCount();
        if (n < 2) return;
        slot = (slot + by + n) % n;
        refreshSlots();
    }

    private boolean hasMusic() { return music != null && music.getVisibility() == VISIBLE; }
    private boolean hasTorch() { return torch != null && torch.isOn(); }
    private int slotCount() { return (hasMusic() ? 1 : 0) + (hasTorch() ? 1 : 0) + liveItems.size(); }

    /** Shows the player or the live item the current slot points at, and redraws the dots. */
    private void refreshSlots() {
        if (player == null) return;
        boolean m = hasMusic();
        int n = slotCount();
        if (slot >= n) slot = 0;
        boolean t = hasTorch();
        boolean onMusic = m && slot == 0;
        boolean onTorch = t && slot == (m ? 1 : 0);
        int liveIdx = slot - (m ? 1 : 0) - (t ? 1 : 0);
        if (musicHolder != null) musicHolder.setVisibility(onMusic || !m ? VISIBLE : GONE);
        torch.setVisibility(onTorch ? VISIBLE : GONE);
        live.setItem(onMusic || onTorch || liveIdx < 0 || liveIdx >= liveItems.size() ? null : liveItems.get(liveIdx));
        dots.removeAllViews();
        dots.setVisibility(n > 1 ? VISIBLE : GONE);
        Context c = getContext();
        for (int i = 0; i < n && n > 1; i++) {
            final int to = i;
            View d = new View(c);
            d.setBackground(Ui.shape(c, i == slot ? Ui.ACCENT : Ui.LINE, 3, 0));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Ui.dp(c, i == slot ? 14 : 6), Ui.dp(c, 6));
            lp.leftMargin = Ui.dp(c, 4);
            lp.rightMargin = Ui.dp(c, 4);
            d.setOnClickListener(v -> { slot = to; refreshSlots(); });
            dots.addView(d, lp);
        }
    }

    void setSwipeEnabled(boolean e) { swipeEnabled = e; }
    void setPageListener(java.util.function.IntConsumer l) { pageListener = l; }
    void setCapsuleBig(boolean b) { capsuleBig = b; capsule.setExpand(b ? 1f : 0f, false); }

    private boolean musicAvailable() { return slotCount() > 0; }
    private boolean twoPages() { return charging && musicAvailable(); }

    /** Called every few seconds. Picks the page from: charging, whether a player exists, and the user's choice. */
    void update(BatteryInfo b) {
        refreshSlots(); // the player may have appeared or gone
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
        if (!canDrag()) return false;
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

    private boolean canDrag() { return slotCount() > 1 || (swipeEnabled && twoPages()); }

    /** True while this area shows something, so touches on and around it should be kept here. */
    boolean zoneActive() { return slotCount() > 0 || page == 1; }

    private static final int NONE = 0, SLOT = 1, CAPSULE = 2;

    /** What a vertical drag of this sign does from the current page: nothing, change slot, or swap with the capsule. */
    private int dragKind(float dy) {
        boolean capsuleSwap = swipeEnabled && twoPages();
        if (page == 1) return dy > 0 && capsuleSwap ? CAPSULE : NONE;
        int last = slotCount() - 1;
        if (dy < 0) return slot < last ? SLOT : (slot == last && capsuleSwap ? CAPSULE : NONE);
        return slot > 0 ? SLOT : NONE;
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (!dragging) {
            // Touches that no child took (gaps in the card, or the touch-safe margin around it).
            if (!zoneActive() || !Prefs.touchLock(getContext())) return super.onTouchEvent(e);
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    downX = e.getX();
                    downY = e.getY();
                    return true;
                case MotionEvent.ACTION_MOVE: {
                    float mx = e.getX() - downX, my = e.getY() - downY;
                    if (canDrag() && Math.abs(my) > slop && Math.abs(my) > Math.abs(mx) * 1.5f) {
                        dragging = true;
                        lastDy = 0;
                        break; // carry on into the drag handling below
                    }
                    return true;
                }
                default:
                    return true;
            }
        }
        float h = Math.max(1, getHeight());
        float dy = e.getY() - downY;
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_MOVE: {
                int kind = dragKind(dy);
                float move = kind != NONE ? dy : dy / 4f; // resist when there is nothing that way
                lastDy = move;
                float frac = Math.min(1f, Math.abs(move) / h);
                View cur = page == 0 ? player : capsule, other = page == 0 ? capsule : player;
                cur.setTranslationY(move);
                cur.setAlpha(1f - frac);
                if (kind == SLOT) {
                    // Instead of an empty gap, the next item peeks in and rises with the finger.
                    preparePreview(slot + (move < 0 ? 1 : -1));
                    movePreview(move, move < 0);
                    cur.setAlpha(1f - frac * 0.6f);
                } else if (preview.getVisibility() == VISIBLE) {
                    hidePreview(false);
                }
                if (kind == CAPSULE && other != null) {
                    other.setVisibility(VISIBLE);
                    other.setTranslationY(move + (page == 0 ? h : -h));
                    other.setAlpha(frac);
                }
                return true;
            }
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL: {
                int kind = dragKind(lastDy);
                boolean go = kind != NONE && Math.abs(lastDy) > Math.min(h * 0.22f, 120 * getResources().getDisplayMetrics().density);
                dragging = false;
                handler.removeCallbacksAndMessages(null);
                if (go && kind == SLOT) {
                    userPicked = true;
                    slot += lastDy < 0 ? 1 : -1;
                    refreshSlots();
                    // the new item carries on from where its preview was, so the motion is unbroken
                    float from = preview.getVisibility() == VISIBLE ? preview.getTranslationY() : (lastDy < 0 ? h * 0.3f : -h * 0.3f);
                    float fromAlpha = preview.getVisibility() == VISIBLE ? preview.getAlpha() : 0f;
                    hidePreview(false);
                    player.animate().cancel();
                    player.setTranslationY(from);
                    player.setAlpha(fromAlpha);
                    player.animate().translationY(0).alpha(1f).setDuration(220).setInterpolator(new DecelerateInterpolator()).start();
                    return true;
                }
                hidePreview(true);
                if (go) userPicked = true;
                int target = go ? 1 - page : page;
                if (go && target == 0) slot = Math.max(0, slotCount() - 1); // back from the capsule: to the last item
                if (go && target == 0) refreshSlots();
                show(target, true);
                if (go && target == 1) capsule.setExpand(capsuleBig ? 1f : 0f, true);
                return true;
            }
            default:
                return true;
        }
    }
}
