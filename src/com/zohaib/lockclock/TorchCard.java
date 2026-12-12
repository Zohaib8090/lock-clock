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
import android.view.Gravity;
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
    private TextView sub;
    private SeekBar bar;
    private static final int STEPS = 1000; // the slider moves in fine steps; the torch gets the nearest level
    private Listener listener;
    private final Runnable collapse = () -> { expanded = false; render(); };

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
            expanded = !expanded;
            main.removeCallbacks(collapse);
            if (expanded) main.postDelayed(collapse, 10000);
            render();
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

    private void render() {
        removeAllViews();
        if (!on) {
            setVisibility(GONE);
            return;
        }
        setVisibility(VISIBLE);
        Context c = getContext();
        LinearLayout row = Ui.row(c);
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
        if (expanded) {
            TextView off = Ui.chip(c, "Off", true);
            off.setGravity(Gravity.CENTER);
            off.setOnClickListener(v -> turnOff());
            row.addView(off, new LayoutParams(-2, -2));
        }
        addView(row, new LayoutParams(-1, -2));
        bar = null;
        if (expanded && adjustable()) {
            bar = new SeekBar(c);
            Ui.tint(bar);
            bar.setMax(STEPS);
            bar.setProgress(toProgress(level));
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
    }
}
