/*
 * Lock Clock - an always-on-display style clock for Android.
 * Copyright (C) 2026 Zohaib Baig
 *
 * This program is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, either version 3 of the
 * License, or (at your option) any later version. See the LICENSE file.
 */

package com.zohaib.lockclock;

import android.Manifest;
import android.app.Activity;
import android.app.NotificationManager;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.Settings;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;

/** Settings: enable switch, permissions, lock layout, clock style, timing and Extra Dim. */
public class MainActivity extends Activity {
    private LinearLayout box;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        build(); // rebuilt on every resume so permission status and widget count are current
        if (UpdateChecker.due(this)) {
            UpdateChecker.check(this, r -> {
                if (!r.failed && r.newer && !isFinishing()) build(); // show the banner
            });
        }
    }

    private void build() {
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(Ui.BG);
        box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = Ui.dp(this, 20);
        box.setPadding(pad, Ui.dp(this, 40), pad, Ui.dp(this, 32));
        sv.addView(box);
        setContentView(sv);

        box.addView(Ui.display(this, "Lock Clock", 34));
        box.addView(Ui.text(this, "An animated clock for when you lock your phone", 14, Ui.MUTED, false));

        if (UpdateChecker.pending(this)) updateBanner();
        enableCard();
        permissionsCard();
        layoutCard();
        styleSection();
        tuningCard();
        whenCard();
        behaviorCard();
        effectsCard();
        infoCard();
        backupCard();

        Button preview = Ui.pill(this, "Preview now", false);
        preview.setOnClickListener(v -> startActivity(new Intent(this, ClockActivity.class)));
        box.addView(preview, Ui.lp(-1, -2, Ui.dp(this, 20)));
        aboutCard();
    }

    private void open(String url) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url)));
        } catch (Exception e) {
            android.widget.Toast.makeText(this, "No browser found", android.widget.Toast.LENGTH_SHORT).show();
        }
    }

    /** A new release exists: say so, with a button to the download page. */
    private void updateBanner() {
        String tag = Prefs.updateTag(this);
        LinearLayout card = Ui.card(this);
        card.setPadding(Ui.dp(this, 20), Ui.dp(this, 16), Ui.dp(this, 20), Ui.dp(this, 16));
        card.addView(Ui.text(this, "Update available: " + tag, 17, Ui.TEXT, true));
        card.addView(Ui.text(this, "You have " + UpdateChecker.installed(this) + ". Download the new APK and install it over this one; your settings are kept.", 13, Ui.MUTED, false),
                Ui.lp(-2, -2, Ui.dp(this, 4)));
        LinearLayout row = Ui.row(this);
        Button get = Ui.pill(this, "Download", true);
        get.setOnClickListener(v -> open(UpdateChecker.REPO_URL + "/releases/latest"));
        Button later = Ui.pill(this, "Later", false);
        later.setOnClickListener(v -> {
            Prefs.p(this).edit().putString(Prefs.UPDATE_SKIP, tag).apply();
            build();
        });
        row.addView(get);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.leftMargin = Ui.dp(this, 8);
        row.addView(later, lp);
        card.addView(row, Ui.lp(-2, -2, Ui.dp(this, 12)));
        box.addView(card, Ui.lp(-1, -2, Ui.dp(this, 20)));
    }

    private void aboutCard() {
        box.addView(Ui.label(this, "ABOUT"), Ui.lp(-1, -2, Ui.dp(this, 26)));
        LinearLayout card = Ui.card(this);
        card.setPadding(Ui.dp(this, 20), Ui.dp(this, 14), Ui.dp(this, 20), Ui.dp(this, 16));
        card.addView(Ui.text(this, "Lock Clock " + UpdateChecker.installed(this), 16, Ui.TEXT, true));
        card.addView(Ui.text(this, "Free software under the GPL-3.0. No ads, no tracking.", 13, Ui.MUTED, false), Ui.lp(-2, -2, Ui.dp(this, 2)));
        Switch auto = Ui.switchRow(this, card, "Check for updates automatically", Prefs.updateAuto(this));
        auto.setOnCheckedChangeListener((v, on) -> Prefs.p(this).edit().putBoolean(Prefs.UPDATE_AUTO, on).apply());
        LinearLayout row = Ui.row(this);
        Button check = Ui.pill(this, "Check now", false);
        check.setOnClickListener(v -> {
            check.setText("Checking\u2026");
            UpdateChecker.check(this, r -> {
                check.setText("Check now");
                if (r.failed) android.widget.Toast.makeText(this, "Couldn't reach GitHub", android.widget.Toast.LENGTH_SHORT).show();
                else if (r.newer) { Prefs.p(this).edit().remove(Prefs.UPDATE_SKIP).apply(); build(); }
                else android.widget.Toast.makeText(this, "You're up to date", android.widget.Toast.LENGTH_SHORT).show();
            });
        });
        Button src = Ui.pill(this, "Source code", false);
        src.setOnClickListener(v -> open(UpdateChecker.REPO_URL));
        row.addView(check);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.leftMargin = Ui.dp(this, 8);
        row.addView(src, lp);
        card.addView(row, Ui.lp(-2, -2, Ui.dp(this, 10)));
        box.addView(card, Ui.lp(-1, -2, Ui.dp(this, 10)));
    }

    private void enableCard() {
        LinearLayout card = Ui.card(this);
        card.setPadding(Ui.dp(this, 20), Ui.dp(this, 10), Ui.dp(this, 20), Ui.dp(this, 10));
        Switch enable = Ui.switchRow(this, card, "Show on lock", Prefs.enabled(this));
        enable.setTextSize(18);
        enable.setOnCheckedChangeListener((v, on) -> {
            Prefs.p(this).edit().putBoolean(Prefs.ENABLED, on).apply();
            if (on) startForegroundService(new Intent(this, ClockService.class));
            else startService(new Intent(this, ClockService.class).setAction(ClockService.ACTION_STOP));
        });
        box.addView(card, Ui.lp(-1, -2, Ui.dp(this, 20)));
    }

    private void permissionsCard() {
        LinearLayout card = Ui.card(this);
        card.addView(pad(Ui.label(this, "PERMISSIONS"), 16, 16, 4));
        PowerManager pm = getSystemService(PowerManager.class);
        boolean listener = getSystemService(NotificationManager.class)
                .isNotificationListenerAccessGranted(new ComponentName(this, MediaNotificationListener.class));

        permRow(card, "Display over other apps", Settings.canDrawOverlays(this), "Allow",
                v -> startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:" + getPackageName()))));
        permRow(card, "Unrestricted battery", pm.isIgnoringBatteryOptimizations(getPackageName()), "Allow",
                v -> startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                        Uri.parse("package:" + getPackageName()))));
        permRow(card, "Notification access (music card)", listener, "Allow",
                v -> startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)));
        permRow(card, "Phone state (call effect)",
                checkSelfPermission(Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED, "Allow",
                v -> requestPermissions(new String[]{Manifest.permission.READ_PHONE_STATE}, 2));
        permRow(card, "Extra Dim control (needs adb)", ExtraDim.canWrite(this), "Copy command",
                v -> copyCommand(ExtraDim.ADB_GRANT));
        box.addView(card, Ui.lp(-1, -2, Ui.dp(this, 20)));
    }

    /** An option that needs adb: what to do, the command itself (selectable) and a button that copies it. */
    private View adbCommand(String why, String command) {
        LinearLayout b = new LinearLayout(this);
        b.setOrientation(LinearLayout.VERTICAL);
        b.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 10));
        b.addView(Ui.text(this, why, 13, Ui.MUTED, false));
        TextView cmd = Ui.text(this, command, 12, Ui.TEXT, false);
        cmd.setTypeface(android.graphics.Typeface.MONOSPACE);
        cmd.setTextIsSelectable(true);
        cmd.setBackground(Ui.shape(this, Ui.SURFACE, 10, Ui.LINE));
        cmd.setPadding(Ui.dp(this, 12), Ui.dp(this, 10), Ui.dp(this, 12), Ui.dp(this, 10));
        b.addView(cmd, Ui.lp(-1, -2, Ui.dp(this, 8)));
        Button copy = Ui.pill(this, "Copy command", false);
        copy.setMinHeight(Ui.dp(this, 36));
        copy.setTextSize(13);
        copy.setOnClickListener(v -> copyCommand(command));
        b.addView(copy, Ui.lp(-2, -2, Ui.dp(this, 8)));
        return b;
    }

    private void copyCommand(String command) {
        getSystemService(android.content.ClipboardManager.class)
                .setPrimaryClip(android.content.ClipData.newPlainText("adb command", command));
        android.widget.Toast.makeText(this, "Command copied. Run it on a computer with the phone connected over adb.",
                android.widget.Toast.LENGTH_LONG).show();
    }

    private void permRow(LinearLayout card, String name, boolean ok, String action, View.OnClickListener click) {
        LinearLayout r = Ui.row(this);
        r.setPadding(Ui.dp(this, 20), Ui.dp(this, 12), Ui.dp(this, 16), Ui.dp(this, 12));
        TextView mark = Ui.text(this, ok ? "✓" : "!", 16, ok ? Ui.ACCENT : 0xFFF2B8A0, true);
        r.addView(mark, new LinearLayout.LayoutParams(Ui.dp(this, 28), -2));
        r.addView(Ui.text(this, name, 15, Ui.TEXT, false), new LinearLayout.LayoutParams(0, -2, 1f));
        if (ok) {
            r.addView(Ui.text(this, "On", 13, Ui.MUTED, false));
        } else if (action != null) {
            Button b = Ui.pill(this, action, true);
            b.setMinHeight(Ui.dp(this, 36));
            b.setTextSize(13);
            b.setPadding(Ui.dp(this, 14), 0, Ui.dp(this, 14), 0);
            b.setOnClickListener(click);
            r.addView(b);
        } else {
            r.addView(Ui.text(this, "Off", 13, Ui.MUTED, false));
        }
        View line = new View(this);
        line.setBackgroundColor(0xFF1B1E22);
        card.addView(line, new LinearLayout.LayoutParams(-1, 1));
        card.addView(r);
    }

    private void layoutCard() {
        LinearLayout card = Ui.card(this);
        card.setPadding(Ui.dp(this, 20), Ui.dp(this, 18), Ui.dp(this, 20), Ui.dp(this, 18));
        int n = WidgetStore.valid(this).size();
        card.addView(Ui.text(this, "Lock layout", 18, Ui.TEXT, true));
        card.addView(Ui.text(this, n + (n == 1 ? " widget" : " widgets") + (Prefs.music(this) ? " and the music card." : ".")
                + " Add or remove them, then preview.", 13, Ui.MUTED, false), Ui.lp(-1, -2, Ui.dp(this, 4)));
        Button edit = Ui.pill(this, "Edit layout", true);
        edit.setOnClickListener(v -> startActivity(new Intent(this, LayoutEditorActivity.class)));
        Button musicBtn = Ui.pill(this, "Music card", false);
        musicBtn.setOnClickListener(v -> startActivity(new Intent(this, MusicSettingsActivity.class)));
        LinearLayout btns = Ui.row(this);
        btns.addView(edit);
        LinearLayout.LayoutParams ml = new LinearLayout.LayoutParams(-2, -2);
        ml.leftMargin = Ui.dp(this, 8);
        btns.addView(musicBtn, ml);
        card.addView(btns, Ui.lp(-2, -2, Ui.dp(this, 12)));
        box.addView(card, Ui.lp(-1, -2, Ui.dp(this, 20)));
    }

    private void styleSection() {
        box.addView(Ui.label(this, "CLOCK STYLE"), Ui.lp(-1, -2, Ui.dp(this, 22)));
        LinearLayout card = Ui.card(this);
        card.setPadding(Ui.dp(this, 20), Ui.dp(this, 16), Ui.dp(this, 20), Ui.dp(this, 16));
        LinearLayout row = Ui.row(this);
        row.setGravity(android.view.Gravity.CENTER_VERTICAL);
        LinearLayout names = new LinearLayout(this);
        names.setOrientation(LinearLayout.VERTICAL);
        names.addView(Ui.text(this, ClockView.STYLES[Prefs.style(this)], 18, Ui.TEXT, true));
        names.addView(Ui.text(this, ClockView.STYLES.length + " styles", 13, Ui.MUTED, false));
        row.addView(names, new LinearLayout.LayoutParams(0, -2, 1f));
        TextView btn = Ui.text(this, "Lock style", 15, Ui.INK, true);
        btn.setBackground(Ui.shape(this, Ui.ACCENT, 20, 0));
        btn.setPadding(Ui.dp(this, 20), Ui.dp(this, 10), Ui.dp(this, 20), Ui.dp(this, 10));
        row.addView(btn);
        card.addView(row);
        card.setOnClickListener(v -> startActivity(new android.content.Intent(this, StyleActivity.class)));
        box.addView(card, Ui.lp(-1, -2, Ui.dp(this, 10)));
    }

    private void tuningCard() {
        LinearLayout card = Ui.card(this);
        card.setPadding(Ui.dp(this, 20), Ui.dp(this, 14), Ui.dp(this, 20), Ui.dp(this, 14));
        awakeChips(card);
        seek(card, "Screen brightness", 0, 30, Prefs.BRIGHTNESS, Prefs.brightness(this), "%");
        Switch dim = Ui.switchRow(this, card, "Extra Dim while showing", Prefs.extraDim(this));
        // Extra Dim only works once adb has granted the permission: show the command to run until then.
        final View dimAdb = adbCommand("Extra Dim needs a one-time permission. Connect the phone to a computer"
                + " with adb and run:", ExtraDim.ADB_GRANT);
        card.addView(dimAdb, Ui.lp(-1, -2, Ui.dp(this, 2)));
        final boolean canDim = ExtraDim.canWrite(this);
        dimAdb.setVisibility(Prefs.extraDim(this) && !canDim ? View.VISIBLE : View.GONE);
        dim.setOnCheckedChangeListener((v, on) -> {
            Prefs.p(this).edit().putBoolean(Prefs.EXTRA_DIM, on).apply();
            dimAdb.setVisibility(on && !canDim ? View.VISIBLE : View.GONE);
        });
        seek(card, "Extra Dim strength", 0, 100, Prefs.DIM_LEVEL, Prefs.dimLevel(this), "%");
        Switch h24 = Ui.switchRow(this, card, "24-hour clock", Prefs.h24(this));
        h24.setOnCheckedChangeListener((v, on) -> Prefs.p(this).edit().putBoolean(Prefs.H24, on).apply());
        Switch secs = Ui.switchRow(this, card, "Show seconds", Prefs.seconds(this));
        secs.setOnCheckedChangeListener((v, on) -> Prefs.p(this).edit().putBoolean(Prefs.SECONDS, on).apply());
        box.addView(card, Ui.lp(-1, -2, Ui.dp(this, 20)));
    }

    private void awakeChips(LinearLayout card) {
        card.addView(Ui.text(this, "Stay awake", 15, Ui.TEXT, false), Ui.lp(-2, -2, Ui.dp(this, 8)));
        int[] secs = {15, 30, 60, 120, 300, 600, 0};
        String[] names = {"15 s", "30 s", "1 min", "2 min", "5 min", "10 min", "Always"};
        FlowLayout flow = new FlowLayout(this, Ui.dp(this, 8), false);
        int cur = Prefs.timeout(this);
        for (int i = 0; i < secs.length; i++) {
            final int v = secs[i];
            TextView chip = Ui.chip(this, names[i], cur == v);
            chip.setOnClickListener(x -> { Prefs.p(this).edit().putInt(Prefs.TIMEOUT, v).apply(); build(); });
            flow.addView(chip);
        }
        card.addView(flow, Ui.lp(-1, -2, Ui.dp(this, 10)));
        if (cur == 0 || cur >= 300) {
            card.addView(Ui.text(this, cur == 0
                    ? "Always keeps the screen on until you lock the phone. It uses noticeably more battery; Pocket mode below helps."
                    : "Long times use more battery.", 12, Ui.MUTED, false), Ui.lp(-1, -2, Ui.dp(this, 8)));
        }
    }

    private void behaviorCard() {
        box.addView(Ui.label(this, "SMART BEHAVIOR"), Ui.lp(-1, -2, Ui.dp(this, 22)));
        LinearLayout card = Ui.card(this);
        card.setPadding(Ui.dp(this, 20), Ui.dp(this, 10), Ui.dp(this, 20), Ui.dp(this, 14));
        Switch pocket = Ui.switchRow(this, card, "Turn off in a pocket, show when taken out", Prefs.pocket(this));
        pocket.setOnCheckedChangeListener((v, on) -> Prefs.p(this).edit().putBoolean(Prefs.POCKET, on).apply());
        card.addView(Ui.text(this, "Uses the proximity sensor. When the phone is covered the clock stays dark; when you take it out, the clock comes back.",
                12, Ui.MUTED, false));
        Switch hold = Ui.switchRow(this, card, "Brighten a little while held or moved", Prefs.hold(this));
        hold.setOnCheckedChangeListener((v, on) -> Prefs.p(this).edit().putBoolean(Prefs.HOLD, on).apply());
        card.addView(Ui.text(this, "Uses the motion sensor, so it reacts to the phone being picked up or moved, not to eyes.",
                12, Ui.MUTED, false));
        seek(card, "Brighten by", 5, 40, Prefs.HOLD_AMOUNT, Prefs.holdAmount(this), "%");
        Switch lift = Ui.switchRow(this, card, "Lift to peek", Prefs.lift(this));
        lift.setOnCheckedChangeListener((v, on) -> Prefs.p(this).edit().putBoolean(Prefs.LIFT, on).apply());
        card.addView(Ui.text(this, "When the screen is off and you pick the phone up, the clock shows for a moment. It stays off in a pocket or face down. Uses the motion sensor while the screen is off.",
                12, Ui.MUTED, false));
        Switch auto = Ui.switchRow(this, card, "Dim automatically in a dark room", Prefs.autoDim(this));
        auto.setOnCheckedChangeListener((v, on) -> Prefs.p(this).edit().putBoolean(Prefs.AUTO_DIM, on).apply());
        card.addView(Ui.text(this, "Uses the light sensor: in a dark room the clock gets dimmer, then returns when the light does. Phones without a light sensor dim at night instead (23:00 to 06:00).",
                12, Ui.MUTED, false));
        seek(card, "Dimming strength", 10, 100, Prefs.AUTO_DIM_AMOUNT, Prefs.autoDimAmount(this), "%");
        Switch touch = Ui.switchRow(this, card, "Brighten when I touch the player or widgets", Prefs.touchBright(this));
        touch.setOnCheckedChangeListener((v, on) -> Prefs.p(this).edit().putBoolean(Prefs.TOUCH_BRIGHT, on).apply());
        card.addView(Ui.text(this, "Off: touching the clock screen keeps it awake but does not make it brighter.",
                12, Ui.MUTED, false));
        box.addView(card, Ui.lp(-1, -2, Ui.dp(this, 10)));
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] results) {
        if (code == 4) { // approximate location, asked for by the weather switch
            boolean ok = results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED;
            Prefs.p(this).edit().putBoolean(Prefs.WEATHER_LOC, ok).apply();
            build();
        }
        if (code == 3) { // calendar, asked for by the "Next calendar event" switch
            boolean ok = results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED;
            Prefs.p(this).edit().putBoolean(Prefs.CAL_EVENT, ok).apply();
            build();
        }
    }

    /** Lets the user switch individual apps off for the live card; lists apps with an ongoing notification now, plus ones already hidden. */
    private void chooseHiddenLiveApps() {
        final java.util.List<String[]> apps = MediaNotificationListener.ongoingApps(this);
        java.util.Set<String> have = new java.util.HashSet<>();
        for (String[] a : apps) have.add(a[0]);
        for (String p : Prefs.liveHiddenList(this)) if (have.add(p)) apps.add(new String[]{p, p});
        if (apps.isEmpty()) {
            android.widget.Toast.makeText(this, "No ongoing notifications right now, or notification access is off", android.widget.Toast.LENGTH_LONG).show();
            return;
        }
        String[] names = new String[apps.size()];
        boolean[] checked = new boolean[apps.size()];
        for (int i = 0; i < names.length; i++) {
            names[i] = apps.get(i)[1];
            checked[i] = Prefs.liveHidden(this, apps.get(i)[0]);
        }
        new android.app.AlertDialog.Builder(this)
                .setTitle("Hide from live notifications")
                .setMultiChoiceItems(names, checked, (d, which, on) -> Prefs.setLiveHidden(this, apps.get(which)[0], on))
                .setPositiveButton("Done", null)
                .show();
    }

    private static final int REQ_EXPORT = 10, REQ_IMPORT = 11;

    private void backupCard() {
        box.addView(Ui.label(this, "BACKUP"), Ui.lp(-1, -2, Ui.dp(this, 22)));
        LinearLayout card = Ui.card(this);
        card.setPadding(Ui.dp(this, 20), Ui.dp(this, 14), Ui.dp(this, 20), Ui.dp(this, 16));
        card.addView(Ui.text(this, "Save every setting (style, colours, size, effects, cities and so on) to a file, and load it again on a fresh install. "
                + "Not included: the Show on lock switch, and your home-screen widgets, which are tied to this install.", 12, Ui.MUTED, false));
        LinearLayout row = Ui.row(this);
        Button exp = Ui.pill(this, "Export", true);
        exp.setOnClickListener(v -> startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE).setType("application/json")
                .putExtra(Intent.EXTRA_TITLE, "lock-clock-settings.json"), REQ_EXPORT));
        Button imp = Ui.pill(this, "Import", false);
        imp.setOnClickListener(v -> startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), REQ_IMPORT));
        row.addView(exp);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.leftMargin = Ui.dp(this, 8);
        row.addView(imp, lp);
        card.addView(row, Ui.lp(-2, -2, Ui.dp(this, 12)));
        box.addView(card, Ui.lp(-1, -2, Ui.dp(this, 10)));
    }

    @Override
    protected void onActivityResult(int code, int result, Intent data) {
        super.onActivityResult(code, result, data);
        if (result != RESULT_OK || data == null || data.getData() == null) return;
        android.net.Uri uri = data.getData();
        try {
            if (code == REQ_EXPORT) {
                int n;
                try (java.io.OutputStream out = getContentResolver().openOutputStream(uri, "wt")) {
                    n = SettingsBackup.export(this, out);
                }
                android.widget.Toast.makeText(this, "Saved " + n + " settings", android.widget.Toast.LENGTH_SHORT).show();
            } else if (code == REQ_IMPORT) {
                int n;
                try (java.io.InputStream in = getContentResolver().openInputStream(uri)) {
                    n = SettingsBackup.importFrom(this, in);
                }
                android.widget.Toast.makeText(this, "Loaded " + n + " settings", android.widget.Toast.LENGTH_SHORT).show();
                build();
            }
        } catch (Exception e) {
            android.widget.Toast.makeText(this, code == REQ_IMPORT ? "That is not a Lock Clock settings file" : "Could not save the file",
                    android.widget.Toast.LENGTH_LONG).show();
        }
    }

    /** What else appears under the clock, and double-tap to wake. */
    private void infoCard() {
        box.addView(Ui.label(this, "UNDER THE CLOCK"), Ui.lp(-1, -2, Ui.dp(this, 22)));
        LinearLayout card = Ui.card(this);
        card.setPadding(Ui.dp(this, 20), Ui.dp(this, 10), Ui.dp(this, 20), Ui.dp(this, 14));
        Switch icons = Ui.switchRow(this, card, "Notification icons", Prefs.notifIcons(this));
        icons.setOnCheckedChangeListener((v, on) -> Prefs.p(this).edit().putBoolean(Prefs.NOTIF_ICONS, on).apply());
        card.addView(Ui.text(this, "One small icon per app with a notification waiting. Needs notification access, the same permission the music card uses.",
                12, Ui.MUTED, false));

        Switch liveSw = Ui.switchRow(this, card, "Live notifications at the bottom", Prefs.liveNotifs(this));
        liveSw.setOnCheckedChangeListener((v, on) -> Prefs.p(this).edit().putBoolean(Prefs.LIVE_NOTIFS, on).apply());
        card.addView(Ui.text(this, "Ongoing notifications such as navigation, a ride you ordered, a timer or a running chat appear in a card above the player. Music stays in the player.",
                12, Ui.MUTED, false));

        Button hide = Ui.pill(this, "Hide apps from live notifications", false);
        hide.setOnClickListener(v -> chooseHiddenLiveApps());
        card.addView(hide, Ui.lp(-2, -2, Ui.dp(this, 8)));
        card.addView(Ui.text(this, "Only notifications that keep changing count as live: a running timer, a progress bar, navigation, a call. A fixed one that just sits there stays out. "
                + "Swipe sideways, or tap, to move between several.", 12, Ui.MUTED, false), Ui.lp(-1, -2, Ui.dp(this, 6)));

        Switch lock = Ui.switchRow(this, card, "Protect the player and live area from stray touches", Prefs.touchLock(this));
        lock.setOnCheckedChangeListener((v, on) -> Prefs.p(this).edit().putBoolean(Prefs.TOUCH_LOCK, on).apply());
        card.addView(Ui.text(this, "Touches on, and a little way around, the player and live cards stay there: a light accidental tap no longer closes the clock or wakes the screen.",
                12, Ui.MUTED, false));

        Switch cal = Ui.switchRow(this, card, "Next calendar event", Prefs.calEvent(this));
        cal.setOnCheckedChangeListener((v, on) -> {
            if (on && checkSelfPermission(Manifest.permission.READ_CALENDAR) != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[]{Manifest.permission.READ_CALENDAR}, 3);
            } else {
                Prefs.p(this).edit().putBoolean(Prefs.CAL_EVENT, on).apply();
            }
        });
        card.addView(Ui.text(this, "For example \"Meeting at 14:00\", for the next event in the coming 24 hours. Read on the phone only.",
                12, Ui.MUTED, false));

        Switch alarmSw = Ui.switchRow(this, card, "Next alarm", Prefs.alarm(this));
        alarmSw.setOnCheckedChangeListener((v, on) -> Prefs.p(this).edit().putBoolean(Prefs.ALARM, on).apply());
        card.addView(Ui.text(this, "Shows the time of the next alarm you have set, with a small alarm icon.",
                12, Ui.MUTED, false));

        Switch weather = Ui.switchRow(this, card, "Weather", Prefs.weather(this));
        weather.setOnCheckedChangeListener((v, on) -> {
            Prefs.p(this).edit().putBoolean(Prefs.WEATHER, on).apply();
            build();
        });
        if (Prefs.weather(this)) {
            Switch loc = Ui.switchRow(this, card, "Use my approximate location", Prefs.weatherLoc(this) && WeatherInfo.canLocate(this));
            loc.setOnCheckedChangeListener((v, on) -> {
                if (on && !WeatherInfo.canLocate(this)) {
                    requestPermissions(new String[]{Manifest.permission.ACCESS_COARSE_LOCATION}, 4);
                } else {
                    Prefs.p(this).edit().putBoolean(Prefs.WEATHER_LOC, on).apply();
                }
            });
            final android.widget.EditText city = new android.widget.EditText(this);
            city.setHint("City, for example Berlin (used if location is off)");
            city.setHintTextColor(Ui.MUTED);
            city.setTextColor(Ui.TEXT);
            city.setTextSize(15);
            city.setSingleLine(true);
            city.setText(Prefs.weatherCity(this));
            city.setBackground(Ui.shape(this, Ui.BG, 14, Ui.LINE));
            city.setPadding(Ui.dp(this, 14), Ui.dp(this, 10), Ui.dp(this, 14), Ui.dp(this, 10));
            city.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE);
            city.setOnFocusChangeListener((v, focus) -> {
                if (!focus) Prefs.p(this).edit().putString(Prefs.WEATHER_CITY, city.getText().toString().trim()).apply();
            });
            city.setOnEditorActionListener((v, a, e) -> {
                Prefs.p(this).edit().putString(Prefs.WEATHER_CITY, city.getText().toString().trim()).apply();
                city.clearFocus();
                return false;
            });
            card.addView(city, Ui.lp(-1, -2, Ui.dp(this, 6)));
            FlowLayout units = new FlowLayout(this, Ui.dp(this, 8), false);
            for (int i = 0; i < 2; i++) {
                final boolean f = i == 1;
                TextView chip = Ui.chip(this, f ? "\u00b0F" : "\u00b0C", Prefs.weatherF(this) == f);
                chip.setOnClickListener(x -> { Prefs.p(this).edit().putBoolean(Prefs.WEATHER_F, f).apply(); build(); });
                units.addView(chip);
            }
            card.addView(units, Ui.lp(-1, -2, Ui.dp(this, 8)));
        }
        card.addView(Ui.text(this, "Temperature and an icon from Open-Meteo. With location on, only your rough position (rounded to about 1 km, from cell and Wi-Fi) is sent; otherwise only the city name you type. Nothing else leaves the phone.",
                12, Ui.MUTED, false), Ui.lp(-1, -2, Ui.dp(this, 4)));

        Switch dbl = Ui.switchRow(this, card, "Double-tap to wake", Prefs.doubleTap(this));
        dbl.setOnCheckedChangeListener((v, on) -> Prefs.p(this).edit().putBoolean(Prefs.DOUBLE_TAP, on).apply());
        card.addView(Ui.text(this, "Tap the clock twice to go to the lock screen at normal brightness. A single tap then only brightens the clock instead of closing it.",
                12, Ui.MUTED, false));
        box.addView(card, Ui.lp(-1, -2, Ui.dp(this, 10)));
    }

    private void effectsCard() {
        box.addView(Ui.label(this, "EFFECTS"), Ui.lp(-1, -2, Ui.dp(this, 22)));
        LinearLayout card = Ui.card(this);
        card.setPadding(Ui.dp(this, 20), Ui.dp(this, 10), Ui.dp(this, 20), Ui.dp(this, 14));
        Switch ch = Ui.switchRow(this, card, "Charging animation", Prefs.fxCharge(this));
        ch.setOnCheckedChangeListener((v, on) -> Prefs.p(this).edit().putBoolean(Prefs.FX_CHARGE, on).apply());
        Switch call = Ui.switchRow(this, card, "Incoming call (blue edge light)", Prefs.fxCall(this));
        call.setOnCheckedChangeListener((v, on) -> Prefs.p(this).edit().putBoolean(Prefs.FX_CALL, on).apply());
        Switch notif = Ui.switchRow(this, card, "New notification (white edge light)", Prefs.fxNotif(this));
        notif.setOnCheckedChangeListener((v, on) -> Prefs.p(this).edit().putBoolean(Prefs.FX_NOTIF, on).apply());
        Switch swap = Ui.switchRow(this, card, "Swipe up between player and charging capsule", Prefs.capsuleSwap(this));
        swap.setOnCheckedChangeListener((v, on) -> Prefs.p(this).edit().putBoolean(Prefs.CAPSULE, on).apply());
        card.addView(Ui.text(this, "Charging capsule", 15, Ui.TEXT, false), Ui.lp(-2, -2, Ui.dp(this, 10)));
        FlowLayout caps = new FlowLayout(this, Ui.dp(this, 8), false);
        String[] capNames = {"Small, tap to expand", "Always big"};
        for (int i = 0; i < 2; i++) {
            final boolean big = i == 1;
            TextView chip = Ui.chip(this, capNames[i], Prefs.capsuleBig(this) == big);
            chip.setOnClickListener(x -> { Prefs.p(this).edit().putBoolean(Prefs.CAPSULE_BIG, big).apply(); build(); });
            caps.addView(chip);
        }
        card.addView(caps, Ui.lp(-1, -2, Ui.dp(this, 8)));
        card.addView(Ui.text(this, "Turn an effect off and the phone's own charging screen, call screen and notification lighting show as normal.",
                12, Ui.MUTED, false), Ui.lp(-1, -2, Ui.dp(this, 4)));
        card.addView(Ui.text(this, "While charging, show", 15, Ui.TEXT, false), Ui.lp(-2, -2, Ui.dp(this, 14)));
        FlowLayout info = new FlowLayout(this, Ui.dp(this, 8), false);
        String[] infoNames = {"Always", "Just after plugging in", "Nothing"};
        int[] infoVals = {2, 1, 0};
        for (int i = 0; i < infoVals.length; i++) {
            final int v = infoVals[i];
            TextView chip = Ui.chip(this, infoNames[i], Prefs.chargeInfo(this) == v);
            chip.setOnClickListener(x -> { Prefs.p(this).edit().putInt(Prefs.CHARGE_INFO, v).apply(); build(); });
            info.addView(chip);
        }
        card.addView(info, Ui.lp(-1, -2, Ui.dp(this, 8)));
        card.addView(Ui.text(this, "The battery percentage, time to full and charging speed under the clock.",
                12, Ui.MUTED, false), Ui.lp(-1, -2, Ui.dp(this, 6)));
        card.addView(Ui.text(this, "Test them", 12, Ui.MUTED, true), Ui.lp(-2, -2, Ui.dp(this, 12)));
        FlowLayout tests = new FlowLayout(this, Ui.dp(this, 8), false);
        for (final String t : new String[]{"charging", "call", "notification"}) {
            TextView chip = Ui.chip(this, t.substring(0, 1).toUpperCase() + t.substring(1), false);
            chip.setOnClickListener(v -> {
                if ("call".equals(t)) {
                    sendBroadcast(new Intent(ClockService.ACTION_TEST)
                            .setPackage(getPackageName()).putExtra(ClockService.EXTRA_TYPE, t));
                } else { // start the clock directly, so the test works even with Show on lock off
                    startActivity(new Intent(this, ClockActivity.class)
                            .putExtra(ClockActivity.EXTRA_EVENT, t).putExtra(ClockActivity.EXTRA_EVENT_MS, 6500L)
                            .putExtra(ClockActivity.EXTRA_TEST, true).putExtra(ClockActivity.EXTRA_KEEP, true));
                }
            });
            tests.addView(chip);
        }
        TextView alarmTest = Ui.chip(this, "Next alarm", false); // shows a sample alarm, so no real one is needed
        alarmTest.setOnClickListener(v -> startActivity(new Intent(this, ClockActivity.class)
                .putExtra(ClockActivity.EXTRA_ALARM_PREVIEW, true).putExtra(ClockActivity.EXTRA_KEEP, true)));
        tests.addView(alarmTest);
        card.addView(tests, Ui.lp(-1, -2, Ui.dp(this, 8)));
        box.addView(card, Ui.lp(-1, -2, Ui.dp(this, 10)));
    }

    private String hhmm(int minutes) {
        return String.format(java.util.Locale.US, "%02d:%02d", minutes / 60, minutes % 60);
    }

    private void whenCard() {
        box.addView(Ui.label(this, "WHEN TO SHOW THE CLOCK"), Ui.lp(-1, -2, Ui.dp(this, 22)));
        LinearLayout card = Ui.card(this);
        card.setPadding(Ui.dp(this, 20), Ui.dp(this, 14), Ui.dp(this, 20), Ui.dp(this, 14));
        FlowLayout modes = new FlowLayout(this, Ui.dp(this, 8), false);
        String[] names = {"Always", "On a schedule", "Only while charging"};
        int cur = Prefs.showMode(this);
        for (int i = 0; i < names.length; i++) {
            final int v = i;
            TextView chip = Ui.chip(this, names[i], cur == i);
            chip.setOnClickListener(x -> { Prefs.p(this).edit().putInt(Prefs.SHOW_MODE, v).apply(); build(); });
            modes.addView(chip);
        }
        card.addView(modes, Ui.lp(-1, -2, 0));
        String why = cur == 0 ? "The clock appears every time you lock the phone."
                : cur == 1 ? "The clock appears only between these times. Outside them your normal lock screen is left alone."
                : "The clock appears when you lock the phone while it is charging.";
        card.addView(Ui.text(this, why, 12, Ui.MUTED, false), Ui.lp(-1, -2, Ui.dp(this, 10)));
        if (cur == 1) {
            LinearLayout times = Ui.row(this);
            Button from = Ui.pill(this, "From " + hhmm(Prefs.schedStart(this)), false);
            Button to = Ui.pill(this, "To " + hhmm(Prefs.schedEnd(this)), false);
            from.setOnClickListener(v -> pickTime(Prefs.SCHED_START, Prefs.schedStart(this)));
            to.setOnClickListener(v -> pickTime(Prefs.SCHED_END, Prefs.schedEnd(this)));
            times.addView(from);
            LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(-2, -2);
            tl.leftMargin = Ui.dp(this, 8);
            times.addView(to, tl);
            card.addView(times, Ui.lp(-2, -2, Ui.dp(this, 12)));
            Switch also = Ui.switchRow(this, card, "Also show while charging", Prefs.schedCharging(this));
            also.setOnCheckedChangeListener((v, on) -> Prefs.p(this).edit().putBoolean(Prefs.SCHED_CHARGING, on).apply());
        }
        box.addView(card, Ui.lp(-1, -2, Ui.dp(this, 10)));
    }

    private void pickTime(final String key, int current) {
        new android.app.TimePickerDialog(this, (view, h, m) -> {
            Prefs.p(this).edit().putInt(key, h * 60 + m).apply();
            build();
        }, current / 60, current % 60, true).show();
    }

    private void seek(LinearLayout parent, String label, int min, int max, String key, int value, String unit) {
        LinearLayout head = Ui.row(this);
        head.addView(Ui.text(this, label, 15, Ui.TEXT, false), new LinearLayout.LayoutParams(0, -2, 1f));
        final TextView val = Ui.text(this, value + unit, 15, Ui.ACCENT, false);
        head.addView(val);
        parent.addView(head, Ui.lp(-1, -2, Ui.dp(this, 8)));
        SeekBar s = new SeekBar(this);
        s.setMax(max - min);
        s.setProgress(value - min);
        Ui.tint(s);
        s.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar sb, int p, boolean user) {
                val.setText((p + min) + unit);
                if (user) Prefs.p(MainActivity.this).edit().putInt(key, p + min).apply();
            }
            @Override public void onStartTrackingTouch(SeekBar sb) {}
            @Override public void onStopTrackingTouch(SeekBar sb) {}
        });
        parent.addView(s, Ui.lp(-1, -2, Ui.dp(this, 2)));
    }

    private View pad(View v, int l, int t, int b) {
        v.setPadding(Ui.dp(this, l + 4), Ui.dp(this, t), 0, Ui.dp(this, b));
        return v;
    }
}
