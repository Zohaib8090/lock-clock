/*
 * Lock Clock - an always-on-display style clock for Android.
 * Copyright (C) 2026 Zohaib Baig
 *
 * This program is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, either version 3 of the
 * License, or (at your option) any later version. See the LICENSE file.
 */

package com.zohaib.lockclock;

import android.app.Activity;
import android.appwidget.AppWidgetHostView;
import android.appwidget.AppWidgetProviderInfo;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Color;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.BatteryManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.Display;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;
import java.util.Locale;
import java.util.Random;

/**
 * Full-screen clock shown over the lock screen. The system wallpaper is visible at first and a
 * black scrim fades over it, so the screen ends up pure black (AMOLED pixels off) apart from the
 * clock, the widgets and the music card. It also reacts to the phone: it goes dark in a pocket,
 * brightens a little while the phone is moved or touched, and plays edge-glow effects.
 */
public class ClockActivity extends Activity {
    static final String ACTION_DISMISS = "com.zohaib.lockclock.DISMISS";
    static final String ACTION_EFFECT = "com.zohaib.lockclock.EFFECT";
    static final String ACTION_POCKET = "com.zohaib.lockclock.POCKET";
    static final String EXTRA_EVENT = "event";
    static final String EXTRA_EVENT_MS = "eventMs";
    static final String EXTRA_KEEP = "keep";
    static final String EXTRA_TEST = "test";
    static final String EXTRA_ALARM_PREVIEW = "alarmPreview";

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Random random = new Random();
    private ClockView clock;
    private LinearLayout content;
    private EdgeGlowView effect;
    private ChargingBadge badge;
    private BottomPager pager;
    private InfoStrip info;
    private long plugWindowUntil;
    /** The Test button on an unplugged phone: pretend a fast charger was just connected. */
    private BatteryInfo simulated;
    private long simulatedUntil;
    private MusicCard music;
    private SensorManager sensors;
    private boolean registered;
    private float baseBrightness;
    /** Opened only to play an event effect (charging, notification): closes itself soon after. */
    private boolean eventOnly;
    private long eventMs;

    private boolean pocketed, touched, effectActive, held;
    private long lastMotion;
    private SensorManager lightSensors;
    private boolean dark;
    private float lux = -1;
    private final SensorEventListener light = new SensorEventListener() {
        @Override public void onSensorChanged(SensorEvent e) {
            lux = e.values[0];
            boolean d = dark ? lux < 25f : lux < 8f; // a gap between the two, so it does not flicker
            if (d != dark) { dark = d; applyBrightness(); }
        }
        @Override public void onAccuracyChanged(Sensor s, int a) {}
    };

    /** Dark room (light sensor), or night time when the phone has no light sensor. */
    private boolean isDark() {
        if (!Prefs.autoDim(this)) return false;
        if (lux >= 0) return dark;
        int h = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY);
        return lightSensors != null && lightSensors.getDefaultSensor(Sensor.TYPE_LIGHT) == null && (h >= 23 || h < 6);
    }
    private float lastMag;

    private final BroadcastReceiver receiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context c, Intent i) {
            String a = i.getAction();
            if (ACTION_DISMISS.equals(a)) {
                finishAndRemoveTask();
            } else if (ACTION_POCKET.equals(a)) {
                setPocketed(i.getBooleanExtra("near", false));
            } else if (MediaNotificationListener.ACTION_CHANGED.equals(a)) {
                refreshNotifIcons();
            } else if (ACTION_EFFECT.equals(a)) {
                playEffect(i.getStringExtra(ClockService.EXTRA_TYPE), i.getLongExtra("ms", 5000),
                        i.getBooleanExtra("test", false));
            }
        }
    };

    private final Runnable shift = new Runnable() {
        @Override
        public void run() {
            float d = getResources().getDisplayMetrics().density;
            float x = (random.nextFloat() * 2 - 1) * 10 * d, y = (random.nextFloat() * 2 - 1) * 14 * d;
            clock.shiftTo(x, y);
            content.animate().translationX(x).translationY(y).setDuration(4000).start();
            handler.postDelayed(this, 60_000);
        }
    };

    private final Runnable releaseScreen = () ->
            getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

    private final Runnable untouch = () -> { touched = false; applyBrightness(); };

    /** Refreshes the calendar line once a minute, and the weather when its cached reading is old. */
    private final Runnable infoTick = new Runnable() {
        @Override
        public void run() {
            refreshInfo();
            handler.postDelayed(this, 60_000);
        }
    };

    private final Runnable batteryTick = new Runnable() {
        @Override
        public void run() {
            updateBattery();
            handler.postDelayed(this, 3000);
        }
    };

    private final SensorEventListener motion = new SensorEventListener() {
        @Override
        public void onSensorChanged(SensorEvent e) {
            float m = (float) Math.sqrt(e.values[0] * e.values[0] + e.values[1] * e.values[1] + e.values[2] * e.values[2]);
            if (lastMag != 0 && Math.abs(m - lastMag) > 0.45f) lastMotion = SystemClock.uptimeMillis();
            lastMag = m;
        }
        @Override public void onAccuracyChanged(Sensor s, int a) {}
    };

    private final Runnable holdCheck = new Runnable() {
        @Override
        public void run() {
            boolean now = SystemClock.uptimeMillis() - lastMotion < 3500;
            if (now != held) { held = now; applyBrightness(); }
            handler.postDelayed(this, 500);
        }
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setShowWhenLocked(true);
        setTurnScreenOn(true);

        Window w = getWindow();
        w.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        baseBrightness = Math.max(0.004f, Prefs.brightness(this) / 100f);
        WindowManager.LayoutParams lp = w.getAttributes();
        lp.screenBrightness = baseBrightness;
        lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
        w.setAttributes(lp);
        w.setDecorFitsSystemWindows(false);

        final int style = Prefs.style(this);
        final int screenH = getResources().getDisplayMetrics().heightPixels;
        final int pad = Ui.dp(this, 20);
        final String event = getIntent().getStringExtra(EXTRA_EVENT);
        // An effect-only launch closes soon after, unless the clock is meant to be showing anyway.
        eventOnly = event != null && !getIntent().getBooleanExtra(EXTRA_KEEP, false);
        eventMs = getIntent().getLongExtra(EXTRA_EVENT_MS, 6000);

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.TRANSPARENT);

        final View scrim = new View(this);
        scrim.setBackgroundColor(Color.BLACK);
        scrim.setAlpha(0f);
        root.addView(scrim, new FrameLayout.LayoutParams(-1, -1));

        clock = new ClockView(this);
        clock.setStyle(style);
        clock.setUse24h(Prefs.h24(this));
        clock.setShowSeconds(Prefs.seconds(this));
        clock.applyPrefs(this);
        root.addView(clock, new FrameLayout.LayoutParams(-1, -1));

        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(pad, (int) (screenH * ClockView.contentTop(style)), pad, Ui.dp(this, 28));
        root.addView(content, new FrameLayout.LayoutParams(-1, -1));

        badge = new ChargingBadge(this);

        // The info strip and widgets share the space between the clock and the bottom area. If they
        // are too tall they are cut off here, so they can never push the charging info and the
        // player (the bottom area) off the screen.
        LinearLayout middle = new LinearLayout(this);
        middle.setOrientation(LinearLayout.VERTICAL);
        middle.setClipChildren(true);
        info = new InfoStrip(this);
        middle.addView(info, new LinearLayout.LayoutParams(-1, -2));
        addWidgets(middle, pad);
        content.addView(middle, new LinearLayout.LayoutParams(-1, 0, 1f));
        // Charging info sits at the bottom, above the player, like One UI's lock screen.
        content.addView(badge, Ui.lp(-1, -2, 0));
        pager = new BottomPager(this);
        pager.setSwipeEnabled(Prefs.capsuleSwap(this));
        pager.setCapsuleBig(Prefs.capsuleBig(this));
        pager.setPageListener(p -> badge.setSuppressed(p == 1));
        // A touch-safe margin around the bottom area: touches there stay there (see TouchZone).
        final int zp = Ui.dp(this, 24);
        LinearLayout.LayoutParams zlp = new LinearLayout.LayoutParams(-1, -2);
        zlp.setMargins(-zp, -zp, -zp, -zp);
        content.addView(new TouchZone(this, pager, zp), zlp);
        if (Prefs.music(this)) {
            music = new MusicCard(this);
            music.setOnPlayChange(() -> {
                // Music started or stopped: keep the screen on while it plays, else the normal timeout
                if (music.isPlaying() && Prefs.musicKeep(this) && !pocketed) {
                    getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                    handler.removeCallbacks(releaseScreen);
                } else {
                    scheduleRelease();
                }
            });
        }

        pager.setPlayer(music);

        effect = new EdgeGlowView(this, Color.WHITE);
        root.addView(effect, new FrameLayout.LayoutParams(-1, -1));

        if (Prefs.doubleTap(this)) {
            // A single tap only brightens (see dispatchTouchEvent); tapping twice wakes the phone.
            final android.view.GestureDetector taps = new android.view.GestureDetector(this,
                    new android.view.GestureDetector.SimpleOnGestureListener() {
                        @Override public boolean onDown(MotionEvent e) { return true; }
                        @Override public boolean onDoubleTap(MotionEvent e) { wake(); return true; }
                    });
            root.setOnTouchListener((v, e) -> taps.onTouchEvent(e));
        } else {
            root.setOnClickListener(v -> finishAndRemoveTask());
        }
        setContentView(root);

        WindowInsetsController ic = w.getInsetsController();
        if (ic != null) {
            ic.hide(WindowInsets.Type.systemBars());
            ic.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
        }

        // Wallpaper fades to black. The Lock screen style's clock is already where the real one is,
        // so it stays put; other styles rise in. Widgets and music fade in a little later.
        scrim.animate().alpha(1f).setDuration(1200).setInterpolator(new DecelerateInterpolator()).start();
        if (style == 0) {
            clock.setAlpha(1f);
        } else {
            clock.setAlpha(0f);
            clock.setScaleX(0.94f);
            clock.setScaleY(0.94f);
            clock.animate().alpha(1f).scaleX(1f).scaleY(1f).setStartDelay(350).setDuration(1100)
                    .setInterpolator(new DecelerateInterpolator()).start();
        }
        content.setAlpha(0f);
        content.animate().alpha(1f).setStartDelay(600).setDuration(800).start();

        if (Prefs.extraDim(this)) ExtraDim.apply(this, Prefs.dimLevel(this));

        IntentFilter f = new IntentFilter();
        f.addAction(ACTION_DISMISS);
        f.addAction(ACTION_POCKET);
        f.addAction(ACTION_EFFECT);
        f.addAction(MediaNotificationListener.ACTION_CHANGED);
        registerReceiver(receiver, f, Context.RECEIVER_NOT_EXPORTED);
        registered = true;
        ClockService.clockShowing = true;

        // After the timeout stop forcing the screen on: the system timeout then turns it off
        // and the service sees that screen-off and dismisses the clock. Timeout 0 = never.
        scheduleRelease();
        handler.postDelayed(shift, 60_000);
        handler.post(batteryTick);
        handler.post(infoTick);
        if (event != null) {
            final boolean test = getIntent().getBooleanExtra(EXTRA_TEST, false);
            handler.postDelayed(() -> playEffect(event, eventMs, test), 700);
        }
    }

    /** Weather, next calendar event and notification icons under the clock. */
    private void refreshInfo() {
        refreshNotifIcons();
        if (getIntent().getBooleanExtra(EXTRA_ALARM_PREVIEW, false)) {
            info.setAlarm((Prefs.h24(this) ? "07:30" : "7:30 AM") + "\nThis is a preview: your next alarm will appear here");
        } else {
            info.setAlarm(NextAlarm.find(this));
        }
        if (Prefs.weather(this)) {
            showWeather();
            WeatherInfo.refresh(this, this::showWeather);
        } else {
            info.setWeather(null, 0);
        }
        if (Prefs.calEvent(this)) {
            final Context app = getApplicationContext();
            new Thread(() -> {
                final String text = NextEvent.find(app);
                handler.post(() -> { if (!isDestroyed()) info.setEvent(text); });
            }, "next-event").start();
        } else {
            info.setEvent(null);
        }
    }

    private void showWeather() {
        if (!isDestroyed()) info.setWeather(WeatherInfo.temp(this), WeatherInfo.cachedKind(this));
    }

    private void refreshNotifIcons() {
        info.setIcons(Prefs.notifIcons(this) ? MediaNotificationListener.icons(this) : null);
        pager.setLive(Prefs.liveNotifs(this) ? MediaNotificationListener.live(this) : null);
    }

    /** Double tap: back to the normal brightness and on to the real lock screen, screen on. */
    private void wake() {
        handler.removeCallbacksAndMessages(null);
        setBrightness(WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE);
        ExtraDim.restore(this);
        finishAndRemoveTask();
    }

    /** How long to keep the screen on from now, in ms (0 = keep it on until the user locks). */
    private long awakeMs() {
        if (Prefs.musicKeep(this) && music != null && music.isPlaying()) return 0; // music playing: stay on
        if (eventOnly && !touched) return eventMs + 2500;
        int t = Prefs.timeout(this);
        return t == 0 ? 0 : t * 1000L;
    }

    private void scheduleRelease() {
        handler.removeCallbacks(releaseScreen);
        long ms = awakeMs();
        if (ms > 0 && !pocketed) handler.postDelayed(releaseScreen, ms);
    }

    private void setBrightness(float v) {
        WindowManager.LayoutParams lp = getWindow().getAttributes();
        lp.screenBrightness = v;
        getWindow().setAttributes(lp);
    }

    /** One place decides brightness and Extra Dim from: pocket, effect, touch, being held. */
    private void applyBrightness() {
        float b = baseBrightness;
        int level = Prefs.dimLevel(this);
        int boost = Prefs.holdAmount(this);
        if (pocketed) {
            b = 0.004f;
        } else if (effectActive || touched) {
            b = Math.max(b, 0.3f);
            level = Math.max(0, level - 60);
        } else if (held && Prefs.hold(this)) {
            b = Math.min(1f, b + boost / 100f);
            level = Math.max(0, level - boost * 2);
        } else if (isDark()) { // dark room: dimmer panel and stronger Extra Dim
            int amt = Prefs.autoDimAmount(this);
            b = Math.max(0.004f, b * (1f - amt * 0.9f / 100f));
            level = Math.min(100, level + amt / 2);
        }
        setBrightness(b);
        if (Prefs.extraDim(this) && !pocketed) ExtraDim.apply(this, level);
    }

    private void setPocketed(boolean p) {
        if (pocketed == p) return;
        pocketed = p;
        float a = p ? 0f : 1f;
        clock.animate().alpha(a).setStartDelay(0).setDuration(180).start();
        content.animate().alpha(a).setStartDelay(0).setDuration(180).start();
        effect.animate().alpha(a).setStartDelay(0).setDuration(180).start();
        if (p) {
            getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            handler.removeCallbacks(releaseScreen);
        } else {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            scheduleRelease();
        }
        applyBrightness();
    }

    private void playEffect(String type, long ms, boolean test) {
        if (type == null || pocketed) return;
        if ("charging".equals(type)) {
            plugWindowUntil = SystemClock.uptimeMillis() + 15000;
            BatteryInfo b = BatteryInfo.read(this);
            if (test && !b.plugged) {
                b.plugged = true;
                b.highVoltage = true;
                b.online = 38;
                b.limit = 80;
                b.remainingMs = 37 * 60000L;
                simulated = b;
                simulatedUntil = SystemClock.uptimeMillis() + 9000;
            }
            badge.play(b);
            pager.pulse(b);
            effectActive = true;
            applyBrightness();
            handler.postDelayed(() -> { effectActive = false; applyBrightness(); }, 4200);
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            if (eventOnly) scheduleRelease();
            return;
        }
        int color = "charging".equals(type) ? 0xFF3DDC84 : "call".equals(type) ? 0xFF4DA3FF : 0xFFCFE3FF;
        effect.setAlpha(1f);
        effect = replaceEffect(color);
        effect.play(ms, null);
        effectActive = true;
        applyBrightness();
        handler.postDelayed(() -> { effectActive = false; applyBrightness(); }, ms);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        if (eventOnly) { scheduleRelease(); }
    }

    /** The glow colour is fixed per view, so swap in a fresh view for each effect. */
    private EdgeGlowView replaceEffect(int color) {
        FrameLayout root = (FrameLayout) effect.getParent();
        effect.stop();
        root.removeView(effect);
        EdgeGlowView v = new EdgeGlowView(this, color);
        root.addView(v, new FrameLayout.LayoutParams(-1, -1));
        return v;
    }

    private void updateBattery() {
        BatteryInfo b = SystemClock.uptimeMillis() < simulatedUntil && simulated != null ? simulated : BatteryInfo.read(this);
        int mode = Prefs.chargeInfo(this); // 0 nothing, 1 only right after plugging in, 2 always
        boolean label = mode == 2 || (mode == 1 && SystemClock.uptimeMillis() < plugWindowUntil);
        badge.update(b, label);
        pager.update(b);
    }

    private void addWidgets(LinearLayout parent, int pad) {
        List<Integer> ids = WidgetStore.valid(this);
        if (ids.isEmpty()) return;
        final int screenW = getResources().getDisplayMetrics().widthPixels - 2 * pad;
        final float d = getResources().getDisplayMetrics().density;
        FlowLayout flow = new FlowLayout(this, Ui.dp(this, 8), true);
        for (int id : ids) {
            AppWidgetHostView hv = WidgetStore.view(this, id);
            if (hv == null) continue;
            AppWidgetProviderInfo info = hv.getAppWidgetInfo();
            int[] chosen = WidgetStore.size(this, id);
            int ww, hh;
            if (chosen != null) {
                ww = Math.min(screenW, Ui.dp(this, chosen[0]));
                hh = Ui.dp(this, chosen[1]);
            } else {
                ww = Math.max(Ui.dp(this, 72), Math.min(screenW, info.minWidth));
                hh = Math.max(Ui.dp(this, 72), Math.min(Ui.dp(this, 260), info.minHeight));
            }
            hv.updateAppWidgetSize(null, Math.round(ww / d), Math.round(hh / d), Math.round(ww / d), Math.round(hh / d));
            FrameLayout cell = new FrameLayout(this);
            cell.setBackground(Ui.shape(this, Ui.SURFACE, 24, Ui.LINE));
            cell.setClipToOutline(true);
            cell.setOutlineProvider(ViewOutlineProvider.BACKGROUND);
            cell.setClickable(true); // taps inside a widget must not dismiss the clock
            cell.addView(hv, new FrameLayout.LayoutParams(-1, -1));
            flow.addView(cell, new FrameLayout.LayoutParams(ww, hh));
        }
        parent.addView(flow, new LinearLayout.LayoutParams(-1, -2));
    }

    // The clock barely moves, so after a few idle seconds ask for the display's lowest refresh
    // rate (60 Hz on most phones) instead of holding 120 Hz; touching restores the normal rate.
    private static final long LOW_RATE_DELAY_MS = 3000;
    // Samsung with Motion smoothness on High lists only the current 120 Hz mode to apps, so the
    // lower mode cannot be found in getSupportedModes(); asking for 60 Hz by rate still works there.
    private static final float FALLBACK_LOW_RATE = 60f;
    private final Runnable lowRate = () -> setLowRefreshRate(true);

    private void setLowRefreshRate(boolean low) {
        Window w = getWindow();
        if (w == null) return;
        WindowManager.LayoutParams lp = w.getAttributes();
        if (low && (lp.preferredRefreshRate > 0 || lp.preferredDisplayModeId != 0)) return; // already asked
        int modeId = 0;
        float rate = 0f;
        Display d = low ? getDisplay() : null;
        if (d != null) {
            Display.Mode cur = d.getMode();
            float now = cur.getRefreshRate();
            rate = now;
            for (Display.Mode m : d.getSupportedModes()) {
                if (m.getPhysicalWidth() != cur.getPhysicalWidth()
                        || m.getPhysicalHeight() != cur.getPhysicalHeight()) continue;
                if (m.getRefreshRate() < rate) {
                    modeId = m.getModeId();
                    rate = m.getRefreshRate();
                }
            }
            for (float r : cur.getAlternativeRefreshRates()) {
                if (r < rate) {
                    modeId = 0; // a rate without a visible mode: ask by rate alone
                    rate = r;
                }
            }
            // Nothing lower is listed: ask for 60 Hz anyway; the system ignores it if it has no such mode.
            // Never ask for the current rate by mode id: that would hold the screen at 120 Hz.
            if (rate >= now - 1f) rate = now > FALLBACK_LOW_RATE + 1f ? FALLBACK_LOW_RATE : 0f;
        }
        if (lp.preferredDisplayModeId == modeId && lp.preferredRefreshRate == rate) return;
        lp.preferredDisplayModeId = modeId;
        lp.preferredRefreshRate = rate;
        w.setAttributes(lp);
    }

    private void scheduleLowRefreshRate() {
        handler.removeCallbacks(lowRate);
        handler.postDelayed(lowRate, LOW_RATE_DELAY_MS);
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        int a = ev.getActionMasked();
        if (a == MotionEvent.ACTION_DOWN) {
            handler.removeCallbacks(lowRate);
            setLowRefreshRate(false);
        } else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
            scheduleLowRefreshRate();
        }
        if (ev.getAction() == MotionEvent.ACTION_DOWN && !pocketed) {
            // Interacting with a widget or the music card: brighten and stay awake a while longer.
            touched = Prefs.touchBright(this); // off: touching does not light the screen up
            eventOnly = false;
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            applyBrightness();
            handler.removeCallbacks(untouch);
            handler.postDelayed(untouch, 6000);
            handler.removeCallbacks(releaseScreen);
            long ms = awakeMs();
            if (ms > 0) handler.postDelayed(releaseScreen, Math.max(6000, ms));
        }
        return super.dispatchTouchEvent(ev);
    }

    @Override
    protected void onStart() {
        super.onStart();
        scheduleLowRefreshRate();
        try { WidgetStore.host(this).startListening(); } catch (RuntimeException ignored) {}
        if (music != null) music.start();
        if (Prefs.autoDim(this)) {
            lightSensors = getSystemService(SensorManager.class);
            Sensor ls = lightSensors.getDefaultSensor(Sensor.TYPE_LIGHT);
            if (ls != null) lightSensors.registerListener(light, ls, SensorManager.SENSOR_DELAY_NORMAL);
            applyBrightness();
        }
        if (Prefs.hold(this)) {
            sensors = getSystemService(SensorManager.class);
            Sensor acc = sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
            if (acc != null) sensors.registerListener(motion, acc, SensorManager.SENSOR_DELAY_NORMAL);
            handler.post(holdCheck);
        }
    }

    @Override
    protected void onStop() {
        handler.removeCallbacks(lowRate);
        try { WidgetStore.host(this).stopListening(); } catch (RuntimeException ignored) {}
        if (music != null) music.stop();
        if (sensors != null) sensors.unregisterListener(motion);
        if (lightSensors != null) lightSensors.unregisterListener(light);
        handler.removeCallbacks(holdCheck);
        ExtraDim.restore(this);
        // Anything that takes the clock off screen (Home, unlock, screen off) ends it.
        ClockService.clockEndedAt = SystemClock.uptimeMillis();
        finishAndRemoveTask();
        super.onStop();
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        effect.stop();
        ClockService.clockShowing = false;
        ClockService.clockEndedAt = SystemClock.uptimeMillis();
        if (registered) {
            try {
                unregisterReceiver(receiver);
            } catch (RuntimeException ignored) {
            }
        }
        ExtraDim.restore(this);
        super.onDestroy();
    }
}
