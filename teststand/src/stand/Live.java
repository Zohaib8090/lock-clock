package stand;
import android.app.*;
import android.content.Intent;
import android.os.*;
/** Posts one ongoing notification of the asked kind; "step" kinds go up by 8 % a second. */
public class Live extends Service {
    final Handler h = new Handler(Looper.getMainLooper()); int p = 10; String kind; long start;
    final Runnable tick = () -> { p = Math.min(100, p + 8); post(); };
    void post() {
        Notification.Builder b = new Notification.Builder(this, "l").setSmallIcon(android.R.drawable.ic_popup_sync)
            .setContentTitle(kind).setContentText("Stand-in").setOngoing(true).setOnlyAlertOnce(true);
        Bundle x = new Bundle(); boolean step = false;
        PendingIntent pi = PendingIntent.getService(this, 1, new Intent(this, Live.class), PendingIntent.FLAG_IMMUTABLE);
        switch (kind) {
            case "percent": b.setProgress(100, p, false); step = true; break;
            case "busy100": b.setProgress(100, 0, true); break;
            case "busy0": b.setProgress(0, 0, true); break;
            case "busy_updates": b.setProgress(100, 0, true).setContentText("Update " + p); step = true; break;
            case "style": b.setStyle(new Notification.ProgressStyle().setProgress(p)); step = true; break;
            case "style_segments": b.setStyle(new Notification.ProgressStyle().addProgressSegment(new Notification.ProgressStyle.Segment(40))
                .addProgressSegment(new Notification.ProgressStyle.Segment(60)).setProgress(p)); step = true; break;
            case "style_busy": b.setStyle(new Notification.ProgressStyle().setProgressIndeterminate(true)); break;
            case "navigation": b.setCategory(Notification.CATEGORY_NAVIGATION); break;
            case "call": b.setCategory(Notification.CATEGORY_CALL).setUsesChronometer(true).setWhen(start).setShowWhen(true); break;
            case "timer": case "timer_paused": {
                java.util.Calendar c = java.util.Calendar.getInstance(); c.setTimeInMillis(start + 60000);
                x.putBoolean("android.ongoingActivityNoti.chronometer", true);
                x.putString("android.ongoingActivityNoti.secondaryInfo", String.format(java.util.Locale.US, "1 m / %02d:%02d", c.get(java.util.Calendar.HOUR_OF_DAY), c.get(java.util.Calendar.MINUTE)));
                boolean pause = kind.equals("timer_paused") && SystemClock.elapsedRealtime() - began > 3000;
                b.addAction(new Notification.Action.Builder(null, pause ? "Resume" : "Pause", pi).build());
                if (kind.equals("timer_paused") && !pause) h.postDelayed(this::post, 3200);
            }
        }
        b.addExtras(x);
        Notification n = b.build();
        android.util.Log.i("LIVE", kind + " max=" + n.extras.get("android.progressMax") + " progress=" + n.extras.get("android.progress") + " busy=" + n.extras.get("android.progressIndeterminate"));
        startForeground(2, n);
        if (step && p < 100) h.postDelayed(tick, 1000);
    }
    long began;
    @Override public int onStartCommand(Intent i, int f, int id) {
        if (i != null && i.hasExtra("kind")) {
            getSystemService(NotificationManager.class).createNotificationChannel(new NotificationChannel("l", "l", NotificationManager.IMPORTANCE_LOW));
            kind = i.getStringExtra("kind"); start = System.currentTimeMillis(); began = SystemClock.elapsedRealtime(); post();
        }
        return START_NOT_STICKY;
    }
    @Override public IBinder onBind(Intent i) { return null; }
}
