/*
 * Lock Clock - an always-on-display style clock for Android.
 * Copyright (C) 2026 Zohaib Baig
 *
 * This program is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, either version 3 of the
 * License, or (at your option) any later version. See the LICENSE file.
 */

package com.zohaib.lockclock;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ServiceInfo;
import android.graphics.PixelFormat;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.provider.Settings;
import android.telephony.TelephonyCallback;
import android.telephony.TelephonyManager;
import android.util.Log;
import android.view.WindowManager;

/**
 * Watches the screen, the proximity sensor, charging, calls and notifications, and decides when
 * the clock (or an edge-glow effect) should appear.
 */
public class ClockService extends Service {
    static final String ACTION_STOP = "com.zohaib.lockclock.STOP";
    static final String ACTION_NOTIF = "com.zohaib.lockclock.NOTIF";
    static final String ACTION_TEST = "com.zohaib.lockclock.TEST";
    static final String EXTRA_TYPE = "type";
    private static final String CHANNEL = "service";
    private static final String TAG = "LockClock";

    /** True while ClockActivity is on screen. */
    static volatile boolean clockShowing = false;
    /** uptimeMillis when the clock last closed; a screen-off right after it belongs to that close. */
    static volatile long clockEndedAt = -10_000;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private SensorManager sensors;
    private Sensor proximity;
    private boolean proximityOn, near, pendingLaunch, screenLocked, callActive;
    private long nearSince;
    private EdgeGlowView overlayGlow;
    private CallCallback callCallback;

    private final Runnable launchPending = () -> {
        // No proximity reading arrived in time (no sensor?): assume the phone is not covered.
        if (pendingLaunch && screenLocked) { pendingLaunch = false; launchClock(this); }
    };

    private final SensorEventListener proximityListener = new SensorEventListener() {
        @Override
        public void onSensorChanged(SensorEvent e) {
            boolean n = e.values[0] < Math.min(proximity.getMaximumRange(), 5f);
            boolean changed = n != near;
            long now = SystemClock.uptimeMillis();
            if (changed && n) nearSince = now;
            long coveredFor = now - nearSince;
            near = n;
            if (pendingLaunch) {
                // First reading after the screen turned off decides whether to show the clock.
                pendingLaunch = false;
                handler.removeCallbacks(launchPending);
                if (!n && screenLocked) launchClock(ClockService.this);
                return;
            }
            if (!changed) return;
            if (clockShowing) {
                sendBroadcast(new Intent(ClockActivity.ACTION_POCKET)
                        .setPackage(getPackageName()).putExtra("near", n));
            } else if (!n && screenLocked && !callActive && coveredFor >= 2000
                    && Prefs.showNow(ClockService.this)
                    && !getSystemService(PowerManager.class).isInteractive()) {
                launchClock(ClockService.this); // taken out of a pocket / lifted off a table face-down
            }
        }
        @Override public void onAccuracyChanged(Sensor s, int a) {}
    };

    private final BroadcastReceiver system = new BroadcastReceiver() {
        @Override
        public void onReceive(Context c, Intent i) {
            String a = i.getAction();
            if (Intent.ACTION_SCREEN_OFF.equals(a)) {
                screenLocked = true;
                if (Prefs.pocket(c)) startProximity();
                if (clockShowing) {
                    // The screen went off while the clock was up (power button or the system
                    // timeout): this is the end of the clock, not a new lock.
                    dismiss(c);
                } else if (SystemClock.uptimeMillis() - clockEndedAt < 1500) {
                    // The clock closed itself a moment ago (its onStop can beat this broadcast).
                } else if (callActive) {
                    // Never cover an incoming or ongoing call.
                } else if (!Prefs.showNow(c)) {
                    // Outside the schedule / not charging: the phone's normal lock screen is left alone.
                } else if (Prefs.pocket(c)) {
                    pendingLaunch = true;
                    handler.postDelayed(launchPending, 450);
                } else {
                    launchClock(c);
                }
            } else if (Intent.ACTION_USER_PRESENT.equals(a)) {
                screenLocked = false;
                pendingLaunch = false;
                stopProximity();
                if (clockShowing) dismiss(c);
            } else if (Intent.ACTION_POWER_CONNECTED.equals(a)) {
                if (Prefs.fxCharge(c)) triggerEffect(c, "charging", 6500, false);
            }
        }
    };

    private final BroadcastReceiver internal = new BroadcastReceiver() {
        @Override
        public void onReceive(Context c, Intent i) {
            if (ACTION_NOTIF.equals(i.getAction())) {
                if (Prefs.fxNotif(c)) triggerEffect(c, "notification", 5000, false);
            } else if (ACTION_TEST.equals(i.getAction())) {
                String type = i.getStringExtra(EXTRA_TYPE);
                if ("call".equals(type)) showOverlayGlow(0xFF4DA3FF, 6000);
                else if (type != null) triggerEffect(c, type, 6500, true);
            }
        }
    };

    static void dismiss(Context c) {
        c.sendBroadcast(new Intent(ClockActivity.ACTION_DISMISS).setPackage(c.getPackageName()));
    }

    static void launchClock(Context c) { launchClock(c, null, 0); }

    static void launchClock(Context c, String event, long ms) { launchClock(c, event, ms, false); }

    static void launchClock(Context c, String event, long ms, boolean test) {
        try {
            Intent i = new Intent(c, ClockActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION);
            if (event != null) {
                i.putExtra(ClockActivity.EXTRA_EVENT, event).putExtra(ClockActivity.EXTRA_EVENT_MS, ms)
                        .putExtra(ClockActivity.EXTRA_KEEP, Prefs.showNow(c))
                        .putExtra(ClockActivity.EXTRA_TEST, test);
            }
            c.startActivity(i);
        } catch (RuntimeException ignored) {
        }
    }

    /** Plays an effect on the clock: on the running one, or by waking a screen that is off. */
    private void triggerEffect(Context c, String type, long ms, boolean force) {
        if (clockShowing) {
            c.sendBroadcast(new Intent(ClockActivity.ACTION_EFFECT).setPackage(c.getPackageName())
                    .putExtra(EXTRA_TYPE, type).putExtra("ms", ms).putExtra("test", force));
            return;
        }
        if (callActive) return;
        if (!force && c.getSystemService(PowerManager.class).isInteractive()) return; // phone in use
        launchClock(c, type, ms, force);
    }

    private void startProximity() {
        if (proximityOn) return;
        sensors = getSystemService(SensorManager.class);
        proximity = sensors.getDefaultSensor(Sensor.TYPE_PROXIMITY, true); // wake-up variant
        if (proximity == null) proximity = sensors.getDefaultSensor(Sensor.TYPE_PROXIMITY);
        if (proximity == null) return;
        near = false;
        proximityOn = sensors.registerListener(proximityListener, proximity, SensorManager.SENSOR_DELAY_NORMAL);
    }

    private void stopProximity() {
        if (!proximityOn) return;
        sensors.unregisterListener(proximityListener);
        proximityOn = false;
    }

    private void showOverlayGlow(int color, long ms) {
        if (!Settings.canDrawOverlays(this)) return;
        hideOverlayGlow();
        try {
            WindowManager wm = getSystemService(WindowManager.class);
            EdgeGlowView v = new EdgeGlowView(this, color);
            WindowManager.LayoutParams lp = new WindowManager.LayoutParams(-1, -1,
                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                            | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
                            | WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED,
                    PixelFormat.TRANSLUCENT);
            lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
            wm.addView(v, lp);
            overlayGlow = v;
            v.play(ms, this::hideOverlayGlow);
        } catch (RuntimeException e) {
            Log.w(TAG, "overlay glow failed", e);
        }
    }

    private void hideOverlayGlow() {
        if (overlayGlow == null) return;
        try {
            overlayGlow.stop();
            getSystemService(WindowManager.class).removeView(overlayGlow);
        } catch (RuntimeException ignored) {
        }
        overlayGlow = null;
    }

    private class CallCallback extends TelephonyCallback implements TelephonyCallback.CallStateListener {
        @Override
        public void onCallStateChanged(int state) {
            callActive = state != TelephonyManager.CALL_STATE_IDLE;
            if (state == TelephonyManager.CALL_STATE_RINGING) {
                if (clockShowing) dismiss(ClockService.this); // let the call screen through
                if (Prefs.fxCall(ClockService.this)) showOverlayGlow(0xFF4DA3FF, 0);
            } else {
                hideOverlayGlow();
            }
        }
    }

    private void registerCalls() {
        if (callCallback != null) return;
        try {
            CallCallback cb = new CallCallback();
            getSystemService(TelephonyManager.class).registerTelephonyCallback(getMainExecutor(), cb);
            callCallback = cb;
        } catch (RuntimeException e) {
            Log.w(TAG, "call state unavailable (READ_PHONE_STATE not granted?)", e);
        }
    }

    @Override
    public void onCreate() {
        super.onCreate();
        IntentFilter f = new IntentFilter();
        f.addAction(Intent.ACTION_SCREEN_OFF);
        f.addAction(Intent.ACTION_USER_PRESENT);
        f.addAction(Intent.ACTION_POWER_CONNECTED);
        registerReceiver(system, f);
        IntentFilter g = new IntentFilter();
        g.addAction(ACTION_NOTIF);
        g.addAction(ACTION_TEST);
        registerReceiver(internal, g, Context.RECEIVER_NOT_EXPORTED);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && ACTION_STOP.equals(intent.getAction())) {
            stopForeground(STOP_FOREGROUND_REMOVE);
            stopSelf();
            return START_NOT_STICKY;
        }
        NotificationManager nm = getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel(
                CHANNEL, "Lock Clock service", NotificationManager.IMPORTANCE_MIN));
        Notification n = new Notification.Builder(this, CHANNEL)
                .setSmallIcon(R.drawable.ic_launcher)
                .setContentTitle("Lock Clock is on")
                .setOngoing(true)
                .build();
        startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        ExtraDim.restore(this);
        registerCalls();
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        stopProximity();
        hideOverlayGlow();
        if (callCallback != null) {
            try { getSystemService(TelephonyManager.class).unregisterTelephonyCallback(callCallback); }
            catch (RuntimeException ignored) {}
        }
        for (BroadcastReceiver r : new BroadcastReceiver[]{system, internal}) {
            try { unregisterReceiver(r); } catch (RuntimeException ignored) {}
        }
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) { return null; }
}
