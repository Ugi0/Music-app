package com.tsevaj.musicapp.services.playback;

import android.Manifest;
import android.app.Notification;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Build;
import android.os.IBinder;
import android.util.Log;

import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.app.ServiceCompat;
import androidx.core.content.ContextCompat;

import com.tsevaj.musicapp.MainActivity;
import com.tsevaj.musicapp.MusicApplication;
import com.tsevaj.musicapp.R;
import com.tsevaj.musicapp.utils.data.MusicItem;

/**
 * Keeps the app alive while music is playing and shows the media notification.
 * The actual playback lives in {@link PlaybackManager}.
 */
public class PlaybackService extends Service implements PlaybackListener {
    private static final String TAG = "PlaybackService";
    private static final int NOTIFICATION_ID = 1;

    private static final String ACTION_PLAY_PAUSE = "com.tsevaj.musicapp.PLAY_PAUSE";
    private static final String ACTION_NEXT = "com.tsevaj.musicapp.NEXT";
    private static final String ACTION_PREVIOUS = "com.tsevaj.musicapp.PREVIOUS";
    private static final String ACTION_DISMISS = "com.tsevaj.musicapp.DISMISS";

    private static boolean running;

    private PlaybackManager playback;
    private Bitmap largeIcon;
    private boolean foreground;

    /** Starts the service if it isn't running. Safe to call repeatedly. */
    static void start(Context context) {
        if (running) return;
        try {
            ContextCompat.startForegroundService(context, new Intent(context, PlaybackService.class));
        } catch (IllegalStateException e) {
            // Android 12+ may refuse starting from the background; playback still works without the notification
            Log.w(TAG, "Could not start playback service", e);
        }
    }

    @Override
    public void onCreate() {
        super.onCreate();
        running = true;
        playback = MusicApplication.get(this).getPlayback();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent == null ? null : intent.getAction();
        if (ACTION_DISMISS.equals(action)) {
            // The notification was swiped away (only possible while paused). This intent comes
            // from startService(), not startForegroundService(), so there's no need to go to the
            // foreground first; doing so would just re-post the notification the user dismissed.
            playback.pause();
            stopSelfIfIdle(true);
            return START_NOT_STICKY;
        }

        // The service may have been started with startForegroundService(), so startForeground()
        // must always be called, even if playback is paused by now.
        goForeground();
        // Registered only after startForeground() so a stop event can't stop the service before it
        playback.addListener(this);

        if (ACTION_PLAY_PAUSE.equals(action)) {
            playback.togglePlayPause();
        } else if (ACTION_NEXT.equals(action)) {
            playback.next();
        } else if (ACTION_PREVIOUS.equals(action)) {
            playback.previous();
        }
        updateNotification();
        return START_NOT_STICKY;
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public void onSongChanged(MusicItem song) {
        updateNotification();
    }

    @Override
    public void onPlayStateChanged(boolean playing) {
        updateNotification();
    }

    @Override
    public void onTaskRemoved(Intent rootIntent) {
        // App swiped away from recents: keep playing music, but don't linger if paused
        stopSelfIfIdle(false);
        super.onTaskRemoved(rootIntent);
    }

    @Override
    public void onDestroy() {
        running = false;
        playback.removeListener(this);
        playback.saveState();
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE);
        // A detached (paused) notification is no longer removed by stopForeground
        NotificationManagerCompat.from(this).cancel(NOTIFICATION_ID);
        super.onDestroy();
    }

    private void stopSelfIfIdle(boolean force) {
        if (force || !playback.isPlaying()) {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE);
            NotificationManagerCompat.from(this).cancel(NOTIFICATION_ID);
            foreground = false;
            stopSelf();
        }
    }

    private void goForeground() {
        try {
            startForeground(NOTIFICATION_ID, buildNotification());
            foreground = true;
        } catch (RuntimeException e) {
            // ForegroundServiceStartNotAllowedException (Android 12+) when started from the background
            Log.w(TAG, "Could not go to the foreground", e);
            postNotification();
        }
    }

    private void updateNotification() {
        if (playback.getCurrentSong() == null) {
            stopSelfIfIdle(true);
            return;
        }
        // Stay in the foreground during a temporary pause (e.g. a phone call): going back to the
        // foreground from the background is not allowed on Android 12+ when playback resumes
        if (playback.isPlaying() || playback.isPausedTransiently()) {
            if (foreground) postNotification();
            else goForeground();
        } else {
            if (foreground) {
                // Keep the notification so playback can be resumed, but allow it to be swiped away
                ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_DETACH);
                foreground = false;
            }
            postNotification();
        }
    }

    private void postNotification() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU
                || ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) {
            NotificationManagerCompat.from(this).notify(NOTIFICATION_ID, buildNotification());
        }
    }

    private PendingIntent serviceIntent(String action, int requestCode) {
        Intent intent = new Intent(this, PlaybackService.class).setAction(action);
        return PendingIntent.getService(this, requestCode, intent,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    private Notification buildNotification() {
        MusicItem song = playback.getCurrentSong();
        boolean playing = playback.isPlaying();

        Intent openApp = new Intent(this, MainActivity.class)
                .setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent contentIntent = PendingIntent.getActivity(this, 0, openApp,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);

        if (largeIcon == null) {
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inSampleSize = 4;
            largeIcon = BitmapFactory.decodeResource(getResources(), R.drawable.background, options);
        }

        return new NotificationCompat.Builder(this, MusicApplication.PLAYBACK_CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_baseline_play_arrow_24)
                .setLargeIcon(largeIcon)
                .setContentTitle(song == null ? getString(R.string.app_name) : song.getTitle())
                .setContentText(song == null ? "" : song.getArtist())
                .setContentIntent(contentIntent)
                .setDeleteIntent(serviceIntent(ACTION_DISMISS, 3))
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setOnlyAlertOnce(true)
                .setSilent(true)
                .setShowWhen(false)
                .setOngoing(playing)
                .addAction(R.drawable.ic_baseline_skip_previous_24, getString(R.string.skip_to_previous_song),
                        serviceIntent(ACTION_PREVIOUS, 0))
                .addAction(playing ? R.drawable.ic_baseline_pause_24 : R.drawable.ic_baseline_play_arrow_24,
                        getString(playing ? R.string.pause : R.string.play),
                        serviceIntent(ACTION_PLAY_PAUSE, 1))
                .addAction(R.drawable.ic_baseline_skip_next_24, getString(R.string.skip_to_next_song),
                        serviceIntent(ACTION_NEXT, 2))
                .setStyle(new androidx.media.app.NotificationCompat.MediaStyle()
                        .setMediaSession(playback.getSessionToken())
                        .setShowActionsInCompactView(0, 1, 2))
                .build();
    }
}
