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
import android.hardware.camera2.CameraAccessException;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.graphics.PorterDuff;
import android.transition.ChangeBounds;
import android.transition.Fade;
import android.transition.TransitionManager;
import android.transition.TransitionSet;
import android.view.Gravity;
import android.view.ViewGroup;
import android.view.animation.PathInterpolator;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

/**
 * The torch capsule. It exists while the torch is on, whoever turned it on. Tap it to open a
 * brightness slider (phones with torch strength levels) and a button that turns the torch off.
 */
public class TorchCard extends LinearLayout {
    interface Listener { void onTorchChanged(boolean on); }

    private final CameraManager cm;
    private final Handler main = new Handler(Looper.getMainLooper());
    private String camId;
    private int max = 1, level = 1;
    private boolean on, expanded, registered, dragging;
    private LinearLayout row;
    private TextView sub, off;
    private SeekBar bar;
    private static final int STEPS = 1000; // the slider moves in fine steps; the torch gets the nearest level
    private Listener listener;
    private final Runnable collapse = () -> setExpanded(false);

    private final CameraManager.TorchCallback callback = new CameraManager.TorchCallback() {
        @Override public void onTorchModeChanged(String id, boolean enabled) {
            if (!id.equals(camId)) return;
            on = enabled;
            if (enabled) readLevel();
            else expanded = false;
            render();
            if (listener != null) listener.onTorchChanged(on);
        }

        @Override public void onTorchStrengthLevelChanged(String id, int newLevel) {
            if (!id.equals(camId)) return;
            level = newLevel;
            if (on && expanded && !dragging) syncLive();
        }
    };

    public TorchCard(Context c) {
        super(c);
        cm = c.getSystemService(CameraManager.class);
        setOrientation(VERTICAL);
        setBackground(Ui.shape(c, Ui.SURFACE, 24, Ui.LINE));
        setPadding(Ui.dp(c, 16), Ui.dp(c, 6), Ui.dp(c, 16), Ui.dp(c, 6));
        setVisibility(GONE);
        findTorchCamera();
        setOnClickListener(v -> {
            if (!on) return;
            main.removeCallbacks(collapse);
            if (!expanded) main.postDelayed(collapse, 10000);
            setExpanded(!expanded);
        });
    }

    void setListener(Listener l) { listener = l; }
    boolean isOn() { return on; }

    private void findTorchCamera() {
        try {
            for (String id : cm.getCameraIdList()) {
                CameraCharacteristics ch = cm.getCameraCharacteristics(id);
                Boolean flash = ch.get(CameraCharacteristics.FLASH_INFO_AVAILABLE);
                Integer facing = ch.get(CameraCharacteristics.LENS_FACING);
                if (Boolean.TRUE.equals(flash) && facing != null && facing == CameraCharacteristics.LENS_FACING_BACK) {
                    camId = id;
                    if (Build.VERSION.SDK_INT >= 33) {
                        Integer m = ch.get(CameraCharacteristics.FLASH_INFO_STRENGTH_MAXIMUM_LEVEL);
                        if (m != null) max = Math.max(1, m);
                    }
                    return;
                }
            }
        } catch (CameraAccessException | RuntimeException ignored) {
        }
    }

    private void readLevel() {
        if (Build.VERSION.SDK_INT >= 33 && camId != null) {
            try { level = cm.getTorchStrengthLevel(camId); } catch (CameraAccessException | RuntimeException ignored) {}
        }
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (camId != null && !registered) {
            cm.registerTorchCallback(callback, main);
            registered = true;
        }
    }

    @Override protected void onDetachedFromWindow() {
        if (registered) {
            cm.unregisterTorchCallback(callback);
            registered = false;
        }
        main.removeCallbacks(collapse);
        super.onDetachedFromWindow();
    }

    private void setLevel(int l) {
        level = Math.max(1, Math.min(max, l));
        try { cm.turnOnTorchWithStrengthLevel(camId, level); } catch (CameraAccessException | RuntimeException ignored) {}
    }

    private void turnOff() {
        try { cm.setTorchMode(camId, false); } catch (CameraAccessException | RuntimeException ignored) {}
    }

    /** Brightness steps exist only on Android 13+ phones whose torch reports more than one level. */
    private boolean adjustable() { return Build.VERSION.SDK_INT >= 33 && max > 1; }

    /** Updates the percent text and slider in place (a rebuild mid-drag would drop the finger). */
    private void syncLive() {
        if (sub != null) sub.setText(subText());
        if (bar != null && !dragging) bar.setProgress(toProgress(level));
    }

    private int toProgress(int l) { return max <= 1 ? 0 : Math.round((l - 1) * (float) STEPS / (max - 1)); }
    private int toLevel(int p) { return 1 + Math.round(p * (float) (max - 1) / STEPS); }

    private String subText() {
        String t = adjustable() ? "On \u00b7 " + (level * 100 / max) + "%" : "On";
        return expanded || !adjustable() ? t : t + " \u00b7 tap to adjust";
    }

    /** Opens or closes the slider and Off button: the capsule grows and shrinks smoothly. */
    private void setExpanded(boolean e) {
        if (e == expanded) return;
        if (isAttachedToWindow() && getVisibility() == VISIBLE) {
            TransitionSet t = new TransitionSet().setOrdering(TransitionSet.ORDERING_TOGETHER)
                    .addTransition(new ChangeBounds()).addTransition(new Fade());
            t.setDuration(340);
            t.setInterpolator(new PathInterpolator(0.2f, 0f, 0f, 1f)); // eases out: quick start, soft landing
            TransitionManager.beginDelayedTransition((ViewGroup) getRootView(), t);
        }
        expanded = e;
        render();
    }

    /** The capsule's views are made once and only shown or hidden, so the change can animate. */
    private void build() {
        Context c = getContext();
        row = Ui.row(c);
        row.setPadding(0, Ui.dp(c, 8), 0, Ui.dp(c, 6));
        ImageView icon = new ImageView(c);
        icon.setImageResource(R.drawable.ic_torch);
        icon.setColorFilter(Ui.ACCENT, PorterDuff.Mode.SRC_IN);
        row.addView(icon, new LayoutParams(Ui.dp(c, 24), Ui.dp(c, 24)));
        LinearLayout col = new LinearLayout(c);
        col.setOrientation(VERTICAL);
        col.addView(Ui.text(c, "Torch", 15, Ui.TEXT, true));
        sub = Ui.text(c, subText(), 13, Ui.MUTED, false);
        col.addView(sub);
        LayoutParams cp = new LayoutParams(0, -2, 1f);
        cp.leftMargin = Ui.dp(c, 10);
        row.addView(col, cp);
        off = Ui.chip(c, "Off", true);
        off.setGravity(Gravity.CENTER);
        off.setOnClickListener(v -> turnOff());
        row.addView(off, new LayoutParams(-2, -2));
        addView(row, new LayoutParams(-1, -2));

        bar = new SeekBar(c);
        Ui.tint(bar);
        bar.setMax(STEPS);
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int p, boolean user) {
                if (!user) return;
                int l = Math.max(1, Math.min(max, toLevel(p)));
                if (l != level) {
                    setLevel(l);
                    sub.setText(subText());
                }
            }
            @Override public void onStartTrackingTouch(SeekBar s) {
                dragging = true;
                main.removeCallbacks(collapse);
                for (android.view.ViewParent v = getParent(); v != null; v = v.getParent()) v.requestDisallowInterceptTouchEvent(true);
            }
            @Override public void onStopTrackingTouch(SeekBar s) {
                dragging = false;
                main.postDelayed(collapse, 10000);
            }
        });
        addView(bar, Ui.lp(-1, -2, Ui.dp(c, 2)));
    }

    private void render() {
        if (!on) {
            setVisibility(GONE);
            return;
        }
        if (row == null) build();
        setVisibility(VISIBLE);
        sub.setText(subText());
        off.setVisibility(expanded ? VISIBLE : GONE);
        boolean slider = expanded && adjustable();
        if (slider && !dragging) bar.setProgress(toProgress(level));
        bar.setVisibility(slider ? VISIBLE : GONE);
    }
}
