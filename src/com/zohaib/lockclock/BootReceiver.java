/*
 * Lock Clock - an always-on-display style clock for Android.
 * Copyright (C) 2026 Zohaib Baig
 *
 * Released under the MIT No-AI License (MIT terms, no AI training or AI input). See the LICENSE file.
 */

package com.zohaib.lockclock;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        ExtraDim.restore(context); // undo a dim left behind by a crash or reboot mid-clock
        if (Prefs.enabled(context)) {
            context.startForegroundService(new Intent(context, ClockService.class));
        }
    }
}
