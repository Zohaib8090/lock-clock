package stand;
import android.app.*;
import android.content.Intent;
import android.media.MediaMetadata;
import android.media.session.*;
import android.os.*;
import android.util.Log;
import android.view.KeyEvent;
/** Test player. mode: transport | keys | notif = the only thing it obeys from Lock Clock; slow = transport, skips take 3 s. */
public class Player extends Service {
    MediaSession s; String mode = "transport"; int track = 1; boolean playing = true; long pos = 20000, at;
    final Handler h = new Handler(Looper.getMainLooper());
    void log(String m) { Log.i("STAND", m); }
    long now() { return playing ? pos + SystemClock.elapsedRealtime() - at : pos; }
    boolean late;
    boolean pending() { return late; }
    long shown, shownAt, real = -1, realAt;
    void apply(String how, String cmd) {
        shown = pos; shownAt = at;
        if (mode.equals("keyslate") && pending()) { pos = real; at = realAt; }
        log("OBEY " + how + " " + cmd);
        pos = now(); at = SystemClock.elapsedRealtime();
        if (cmd.equals("play")) playing = true; if (cmd.equals("pause")) playing = false;
        if (cmd.equals("next")) { track++; pos = 0; } if (cmd.equals("previous")) { track--; pos = 0; }
        if (cmd.equals("ff")) pos = Math.min(200000, pos + 15000); if (cmd.equals("rew")) pos = Math.max(0, pos - 5000);
        if (cmd.startsWith("seek")) pos = Long.parseLong(cmd.substring(4));
        if (mode.equals("keyslate") && (cmd.equals("ff") || cmd.equals("rew"))) { final long q = pos, qa = at; pos = shown; at = shownAt; h.removeCallbacksAndMessages("late"); real = q; realAt = qa; late = true; h.postDelayed(() -> { pos = real; at = realAt; late = false; publish(); }, "late", 4000); return; }
        publish();
    }
    static final String[] X = {"Favorite", "Shuffle", "Repeat", "Autoplay", "Create Station"};
    static final int[] XI = {android.R.drawable.btn_star, android.R.drawable.ic_menu_sort_by_size, android.R.drawable.ic_menu_rotate, android.R.drawable.ic_menu_slideshow, android.R.drawable.ic_menu_add};
    void in(String how, String cmd) {
        String who = s.getCurrentControllerInfo().getPackageName();
        boolean ok = mode.equals(how) || (mode.equals("slow") && how.equals("transport")) || (mode.startsWith("keys") && how.equals("keys") && !(mode.equals("keysnoff") && (cmd.equals("ff") || cmd.equals("rew"))));
        log((ok ? "HEARD " : "IGNORED ") + how + " " + cmd + " from " + who);
        if (!ok) return;
        boolean skip = cmd.equals("next") || cmd.equals("previous");
        if (mode.equals("slow") && skip) h.postDelayed(() -> apply(how, cmd), 3000); else apply(how, cmd);
    }
    void publish() {
        s.setMetadata(new MediaMetadata.Builder().putString(MediaMetadata.METADATA_KEY_TITLE, "Track " + track)
            .putString(MediaMetadata.METADATA_KEY_ARTIST, "Stand-in").putLong(MediaMetadata.METADATA_KEY_DURATION, 200000).build());
        PlaybackState.Builder pb = new PlaybackState.Builder();
        for (int i = 0; i < 5; i++) pb.addCustomAction(X[i], X[i], XI[i]);
        s.setPlaybackState(pb.setActions((mode.equals("keysnolist") ? 0 : PlaybackState.ACTION_SEEK_TO) | PlaybackState.ACTION_PLAY | PlaybackState.ACTION_PAUSE
            | PlaybackState.ACTION_PLAY_PAUSE | PlaybackState.ACTION_SKIP_TO_NEXT | PlaybackState.ACTION_SKIP_TO_PREVIOUS)
            .setState(playing ? PlaybackState.STATE_PLAYING : PlaybackState.STATE_PAUSED, pos, playing ? 1f : 0f, at).build());
        Notification n = new Notification.Builder(this, "p").setSmallIcon(android.R.drawable.ic_media_play).setContentTitle("Track " + track)
            .addAction(act("previous", "Previous")).addAction(playing ? act("pause", "Pause") : act("play", "Play")).addAction(act("next", "Next"))
            .addAction(act("Shuffle", "Shuffle")).addAction(act("Repeat", "Repeat"))
            .setStyle(new Notification.MediaStyle().setMediaSession(s.getSessionToken()).setShowActionsInCompactView(0, 1, 2)).build();
        startForeground(1, n);
        log("STATE track=" + track + " playing=" + playing);
    }
    Notification.Action act(String cmd, String name) {
        return new Notification.Action.Builder(null, name, PendingIntent.getService(this, cmd.hashCode(),
            new Intent(this, Player.class).setAction(cmd), PendingIntent.FLAG_IMMUTABLE)).build();
    }
    @Override public void onCreate() {
        getSystemService(NotificationManager.class).createNotificationChannel(new NotificationChannel("p", "p", NotificationManager.IMPORTANCE_LOW));
        at = SystemClock.elapsedRealtime();
        s = new MediaSession(this, "stand");
        s.setCallback(new MediaSession.Callback() {
            @Override public void onPlay() { in("transport", "play"); }
            @Override public void onSeekTo(long t) { in("transport", "seek" + t); }
            @Override public void onCustomAction(String a, Bundle x) { in("transport", a); }
            @Override public void onPause() { in("transport", "pause"); }
            @Override public void onSkipToNext() { in("transport", "next"); }
            @Override public void onSkipToPrevious() { in("transport", "previous"); }
            @Override public boolean onMediaButtonEvent(Intent i) {
                KeyEvent k = i.getParcelableExtra(Intent.EXTRA_KEY_EVENT);
                if (k.getAction() != KeyEvent.ACTION_DOWN) return true;
                int c = k.getKeyCode();
                in("keys", c == KeyEvent.KEYCODE_MEDIA_PLAY ? "play" : c == KeyEvent.KEYCODE_MEDIA_PAUSE ? "pause"
                    : c == KeyEvent.KEYCODE_MEDIA_FAST_FORWARD ? "ff" : c == KeyEvent.KEYCODE_MEDIA_REWIND ? "rew" : c == KeyEvent.KEYCODE_MEDIA_NEXT ? "next" : c == KeyEvent.KEYCODE_MEDIA_PREVIOUS ? "previous" : "key" + c);
                return true;
            }
        }, h);
        s.setActive(true);
    }
    @Override public int onStartCommand(Intent i, int f, int id) {
        if (i != null && i.hasExtra("mode")) { mode = i.getStringExtra("mode"); publish(); }
        else if (i != null && i.getAction() != null) {
            if (mode.equals("notif") || i.getAction().equals("Shuffle") || i.getAction().equals("Repeat")) apply("notif", i.getAction()); else log("IGNORED notif " + i.getAction());
        }
        return START_NOT_STICKY;
    }
    @Override public IBinder onBind(Intent i) { return null; }
}
