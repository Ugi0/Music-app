package com.tsevaj.musicapp;

import android.app.Application;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;

import com.tsevaj.musicapp.services.playback.PlaybackManager;
import com.tsevaj.musicapp.utils.ApplicationConfig;
import com.tsevaj.musicapp.utils.SharedPreferencesHandler;
import com.tsevaj.musicapp.utils.files.MusicLibrary;

/**
 * Holds the app wide objects. They live as long as the process, so unlike the activity they
 * survive configuration changes and the activity being closed.
 */
public class MusicApplication extends Application {
    public static final String PLAYBACK_CHANNEL_ID = "playback";
    private static final String OLD_CHANNEL_ID = "Control Notification";

    private SharedPreferencesHandler preferences;
    private ApplicationConfig config;
    private MusicLibrary library;
    private PlaybackManager playback;

    public static MusicApplication get(Context context) {
        return (MusicApplication) context.getApplicationContext();
    }

    @Override
    public void onCreate() {
        super.onCreate();
        preferences = new SharedPreferencesHandler(this);
        config = new ApplicationConfig(this, preferences);
        library = new MusicLibrary(this, preferences);
        config.applyDarkMode();
        createNotificationChannel();
    }

    private void createNotificationChannel() {
        NotificationManager manager = getSystemService(NotificationManager.class);
        NotificationChannel channel = new NotificationChannel(PLAYBACK_CHANNEL_ID,
                getString(R.string.notification_channel_name), NotificationManager.IMPORTANCE_LOW);
        channel.setDescription(getString(R.string.notification_channel_description));
        channel.enableVibration(false);
        channel.setShowBadge(false);
        manager.createNotificationChannel(channel);
        // The old channel made a sound on every song change and can't be changed afterwards
        manager.deleteNotificationChannel(OLD_CHANNEL_ID);
    }

    public SharedPreferencesHandler getPreferences() {
        return preferences;
    }

    public ApplicationConfig getConfig() {
        return config;
    }

    public MusicLibrary getLibrary() {
        return library;
    }

    /** Created on first use, must be called from the main thread */
    public PlaybackManager getPlayback() {
        if (playback == null) {
            playback = new PlaybackManager(this, preferences, library);
        }
        return playback;
    }
}
