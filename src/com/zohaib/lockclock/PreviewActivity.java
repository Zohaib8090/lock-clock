/*
 * Lock Clock - an always-on-display style clock for Android.
 * Copyright (C) 2026 Zohaib Baig
 *
 * Released under the MIT No-AI License (MIT terms, no AI training or AI input). See the LICENSE file.
 */

package com.zohaib.lockclock;

import android.app.Activity;
import android.graphics.Color;
import android.os.Bundle;
import android.view.View;
import android.view.WindowManager;

/** Shows one clock style full screen so you can look at it; tap to close. */
public class PreviewActivity extends Activity {
    static final String EXTRA_STYLE = "style";

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN
                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
        ClockView clock = new ClockView(this);
        clock.setBackgroundColor(Color.BLACK);
        clock.setStyle(getIntent().getIntExtra(EXTRA_STYLE, Prefs.style(this)));
        clock.setUse24h(getIntent().getBooleanExtra("h24", Prefs.h24(this)));
        clock.setShowSeconds(getIntent().getBooleanExtra("seconds", Prefs.seconds(this)));
        clock.applyPrefs(this);
        clock.setOnClickListener(v -> finish());
        setContentView(clock);
    }
}
