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
import android.content.pm.PackageManager;
import android.graphics.PorterDuff;
import android.os.Bundle;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;

import java.util.List;

/** Choose which parts and which player buttons appear on the music card. */
public class MusicSettingsActivity extends Activity {
    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(Ui.BG);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = Ui.dp(this, 20);
        box.setPadding(pad, Ui.dp(this, 48), pad, Ui.dp(this, 28));
        sv.addView(box);
        setContentView(sv);

        LinearLayout head = Ui.row(this);
        ImageButton close = new ImageButton(this);
        close.setImageResource(R.drawable.ic_close);
        close.setColorFilter(Ui.TEXT, PorterDuff.Mode.SRC_IN);
        close.setBackground(Ui.shape(this, Ui.SURFACE, 22, 0));
        close.setContentDescription("Close");
        close.setOnClickListener(v -> finish());
        head.addView(close, new LinearLayout.LayoutParams(Ui.dp(this, 44), Ui.dp(this, 44)));
        TextView title = Ui.display(this, "Music card", 22);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(-2, -2);
        tp.leftMargin = Ui.dp(this, 12);
        head.addView(title, tp);
        box.addView(head, new LinearLayout.LayoutParams(-1, -2));

        box.addView(Ui.label(this, "LOOK"), Ui.lp(-1, -2, Ui.dp(this, 20)));
        LinearLayout look = Ui.card(this);
        look.setPadding(Ui.dp(this, 20), Ui.dp(this, 8), Ui.dp(this, 20), Ui.dp(this, 8));
        look.addView(Ui.text(this, "Player size", 15, Ui.TEXT, false), Ui.lp(-2, -2, Ui.dp(this, 10)));
        FlowLayout sizes = new FlowLayout(this, Ui.dp(this, 8), false);
        String[] sizeNames = {"Mini, tap to expand", "Always full"};
        for (int i = 0; i < 2; i++) {
            final boolean big = i == 1;
            android.widget.TextView chip = Ui.chip(this, sizeNames[i], Prefs.playerBig(this) == big);
            chip.setOnClickListener(x -> { Prefs.p(this).edit().putBoolean(Prefs.PLAYER_BIG, big).apply(); recreate(); });
            sizes.addView(chip);
        }
        look.addView(sizes, Ui.lp(-1, -2, Ui.dp(this, 8)));
        flag(look, "Match colors to the album art", Prefs.M_COLOR);
        flag(look, "Wavy progress bar (moves while playing)", Prefs.M_WAVE);
        box.addView(look, Ui.lp(-1, -2, Ui.dp(this, 8)));

        box.addView(Ui.label(this, "WHILE MUSIC PLAYS"), Ui.lp(-1, -2, Ui.dp(this, 20)));
        LinearLayout keep = Ui.card(this);
        keep.setPadding(Ui.dp(this, 20), Ui.dp(this, 8), Ui.dp(this, 20), Ui.dp(this, 8));
        Switch ks = Ui.switchRow(this, keep, "Keep the screen on while music plays", Prefs.musicKeep(this));
        ks.setOnCheckedChangeListener((v, on) -> Prefs.p(this).edit().putBoolean(Prefs.MUSIC_KEEP, on).apply());
        keep.addView(Ui.text(this, "The clock and player stay lit for as long as something is playing, then go back to your normal timeout. Uses more battery.",
                12, Ui.MUTED, false));
        box.addView(keep, Ui.lp(-1, -2, Ui.dp(this, 8)));

        box.addView(Ui.label(this, "SHOW ON THE CARD"), Ui.lp(-1, -2, Ui.dp(this, 20)));
        LinearLayout parts = Ui.card(this);
        parts.setPadding(Ui.dp(this, 20), Ui.dp(this, 8), Ui.dp(this, 20), Ui.dp(this, 8));
        flag(parts, "Artwork", Prefs.M_ART);
        flag(parts, "Progress bar (drag the dot to seek)", Prefs.M_BAR);
        flag(parts, "Elapsed and total time", Prefs.M_TIMES);
        flag(parts, "Previous and next buttons", Prefs.M_SKIP);
        box.addView(parts, Ui.lp(-1, -2, Ui.dp(this, 8)));

        box.addView(Ui.label(this, "PLAYER BUTTONS"), Ui.lp(-1, -2, Ui.dp(this, 20)));
        LinearLayout buttons = Ui.card(this);
        buttons.setPadding(Ui.dp(this, 20), Ui.dp(this, 8), Ui.dp(this, 20), Ui.dp(this, 8));
        List<String[]> seen = Prefs.seenActions(this);
        PackageManager pm = getPackageManager();
        if (seen.isEmpty()) {
            TextView hint = Ui.text(this, "Your player's extra buttons (shuffle, repeat, like, DJ and so on) appear here once the card has seen them. "
                    + "Play something, lock the phone, then come back.", 13, Ui.MUTED, false);
            hint.setPadding(0, Ui.dp(this, 12), 0, Ui.dp(this, 12));
            buttons.addView(hint);
        }
        for (final String[] e : seen) {
            String app = e[0];
            try { app = pm.getApplicationLabel(pm.getApplicationInfo(e[0], 0)).toString(); } catch (Exception ignored) {}
            Switch s = Ui.switchRow(this, buttons, e[2] + "  ·  " + app, !Prefs.actionHidden(this, e[0], e[1]));
            s.setOnCheckedChangeListener((v, on) -> Prefs.setActionHidden(this, e[0], e[1], !on));
        }
        box.addView(buttons, Ui.lp(-1, -2, Ui.dp(this, 8)));
    }

    private void flag(LinearLayout parent, String label, final String key) {
        Switch s = Ui.switchRow(this, parent, label, Prefs.flag(this, key));
        s.setOnCheckedChangeListener((v, on) -> Prefs.p(this).edit().putBoolean(key, on).apply());
    }
}
