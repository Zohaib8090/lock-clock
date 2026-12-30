package stand;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;
import androidx.annotation.OptIn;
import androidx.media3.common.*;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.session.*;
import com.google.common.collect.ImmutableList;
import com.google.common.util.concurrent.*;
/** A real Media3 player that turns away every other app, as Apple Music seems to. */
@OptIn(markerClass = UnstableApi.class)
public class M3 extends MediaSessionService {
    MediaSession s; ExoPlayer p; static String mode = "";
    static final String[] NAMES = {"Favorite", "Shuffle", "Repeat"};
    static final int[] ICONS = {CommandButton.ICON_HEART_UNFILLED, CommandButton.ICON_SHUFFLE_OFF, CommandButton.ICON_REPEAT_OFF};
    void log(String m) { Log.i("STAND", m); }
    @Override public void onCreate() {
        super.onCreate();
        p = new ExoPlayer.Builder(this).build();
        for (int i = 1; i <= 5; i++) p.addMediaItem(new MediaItem.Builder().setMediaId("" + i).setUri(Uri.parse("android.resource://" + getPackageName() + "/raw/tone"))
            .setMediaMetadata(new MediaMetadata.Builder().setTitle("Track " + i).setArtist("Media3").build()).build());
        p.seekTo(2, 20000);
        p.addListener(new Player.Listener() {
            @Override public void onPlayWhenReadyChanged(boolean w, int r) { log("OBEY m3 " + (w ? "play" : "pause")); }
            @Override public void onMediaItemTransition(MediaItem i, int r) { log("OBEY m3 track" + i.mediaId); }
            @Override public void onPositionDiscontinuity(Player.PositionInfo a, Player.PositionInfo b, int r) { log("MOVED " + a.positionMs + " -> " + b.positionMs); }
        });
        ImmutableList.Builder<CommandButton> l = ImmutableList.builder();
        for (int i = 0; i < 3; i++) l.add(new CommandButton.Builder(ICONS[i]).setDisplayName(NAMES[i]).setSessionCommand(new SessionCommand("x." + NAMES[i], Bundle.EMPTY)).build());
        s = new MediaSession.Builder(this, p).setMediaButtonPreferences(l.build()).setCallback(new MediaSession.Callback() {
            @Override public MediaSession.ConnectionResult onConnect(MediaSession session, MediaSession.ControllerInfo c) {
                if (mode.equals("default")) return MediaSession.Callback.super.onConnect(session, c); // "not overridden", so the one below decides
                boolean ok = session.isMediaNotificationController(c) || c.getPackageName().equals(getPackageName()) || c.getPackageName().equals("com.android.systemui");
                log("CONNECT " + c.getPackageName() + " " + ok);
                if (!ok) return MediaSession.ConnectionResult.reject();
                SessionCommands.Builder b = MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS.buildUpon();
                for (String n : NAMES) b.add(new SessionCommand("x." + n, Bundle.EMPTY));
                return new MediaSession.ConnectionResult.AcceptedResultBuilder(session).setAvailableSessionCommands(b.build()).build();
            }
            @Override public ListenableFuture<MediaSession.ConnectionResult> onConnectAsync(MediaSession session, MediaSession.ControllerInfo c) {
                // exactly what Media3 does when an app adds nothing of its own
                MediaSession.ConnectionResult r = new MediaSession.ConnectionResult.AcceptedResultBuilder(session, c).build();
                log("CONNECT " + c.getPackageName() + " trusted=" + c.isTrusted() + " seek=" + r.availablePlayerCommands.contains(Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM));
                return Futures.immediateFuture(r);
            }
            @Override public ListenableFuture<SessionResult> onCustomCommand(MediaSession session, MediaSession.ControllerInfo c, SessionCommand cmd, Bundle a) {
                log("OBEY m3 " + cmd.customAction.substring(2));
                return Futures.immediateFuture(new SessionResult(SessionResult.RESULT_SUCCESS));
            }
        }).build();
    }
    @Override public MediaSession onGetSession(MediaSession.ControllerInfo c) { return s; }
    @Override public int onStartCommand(Intent i, int f, int id) {
        super.onStartCommand(i, f, id);
        if (i != null && i.hasExtra("mode")) { mode = i.getStringExtra("mode"); addSession(s); p.prepare(); p.play(); }
        return START_NOT_STICKY;
    }
}
