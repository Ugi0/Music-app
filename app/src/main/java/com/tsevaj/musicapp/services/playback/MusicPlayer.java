package com.tsevaj.musicapp.services.playback;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.os.PowerManager;
import android.util.Log;

import com.tsevaj.musicapp.utils.data.MusicItem;

import java.io.IOException;

/**
 * Wraps {@link MediaPlayer} and keeps track of its state so that methods are never called in a
 * state where MediaPlayer would throw. Must be created and used on the main thread.
 */
class MusicPlayer {
    private static final String TAG = "MusicPlayer";

    interface Callback {
        /** Song finished playing */
        void onCompletion();

        /** Song could not be played */
        void onError(MusicItem song);

        /** Song was prepared, playback started if requested */
        void onPrepared();
    }

    private final Context context;
    private final Callback callback;
    private MediaPlayer player;
    private MusicItem song;
    private boolean prepared;
    private boolean playWhenPrepared;
    private int seekWhenPrepared;

    MusicPlayer(Context context, Callback callback) {
        this.context = context.getApplicationContext();
        this.callback = callback;
    }

    private MediaPlayer createPlayer() {
        MediaPlayer mediaPlayer = new MediaPlayer();
        mediaPlayer.setWakeMode(context, PowerManager.PARTIAL_WAKE_LOCK);
        mediaPlayer.setOnPreparedListener(mp -> {
            prepared = true;
            if (seekWhenPrepared > 0) {
                mp.seekTo(seekWhenPrepared);
                seekWhenPrepared = 0;
            }
            if (playWhenPrepared) {
                mp.start();
            }
            callback.onPrepared();
        });
        mediaPlayer.setOnCompletionListener(mp -> {
            if (prepared) callback.onCompletion();
        });
        mediaPlayer.setOnErrorListener((mp, what, extra) -> {
            Log.e(TAG, "Playback error " + what + "/" + extra + " for " + (song == null ? "?" : song.getLocation()));
            MusicItem failed = song;
            resetPlayer();
            callback.onError(failed);
            return true;
        });
        return mediaPlayer;
    }

    /**
     * Starts loading a song.
     *
     * @param startPlaying start playback when loaded
     * @param positionMs   position to start from
     */
    void load(MusicItem song, boolean startPlaying, int positionMs) {
        if (player == null) player = createPlayer();
        this.song = song;
        this.prepared = false;
        this.playWhenPrepared = startPlaying;
        this.seekWhenPrepared = Math.max(0, positionMs);
        player.reset();
        try {
            player.setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build());
            player.setDataSource(song.getLocation());
            player.prepareAsync();
        } catch (IOException | IllegalArgumentException | IllegalStateException | SecurityException e) {
            Log.e(TAG, "Could not open " + song.getLocation(), e);
            resetPlayer();
            callback.onError(song);
        }
    }

    MusicItem getSong() {
        return song;
    }

    boolean isPlaying() {
        return prepared && player != null && player.isPlaying();
    }

    /** @return true if playing or about to start playing once loaded */
    boolean isPlayingOrLoading() {
        if (player == null) return false;
        return prepared ? player.isPlaying() : (song != null && playWhenPrepared);
    }

    void play() {
        if (player == null) {
            // Released after an error: load the song again
            if (song != null) load(song, true, 0);
            return;
        }
        if (prepared) {
            try {
                player.start();
            } catch (IllegalStateException e) {
                handleIllegalState(e);
            }
        } else if (song != null) {
            playWhenPrepared = true;
        }
    }

    void pause() {
        if (prepared) {
            try {
                if (player.isPlaying()) player.pause();
            } catch (IllegalStateException e) {
                handleIllegalState(e);
            }
        } else {
            playWhenPrepared = false;
        }
    }

    void seekTo(int positionMs) {
        if (prepared) {
            try {
                player.seekTo(Math.max(0, positionMs));
            } catch (IllegalStateException e) {
                handleIllegalState(e);
            }
        } else {
            seekWhenPrepared = Math.max(0, positionMs);
        }
    }

    /** The player hit an internal error before its error listener was called */
    private void handleIllegalState(IllegalStateException e) {
        Log.e(TAG, "Player in an invalid state", e);
        MusicItem failed = song;
        resetPlayer();
        callback.onError(failed);
    }

    int getPosition() {
        if (!prepared) return seekWhenPrepared;
        try {
            return player.getCurrentPosition();
        } catch (IllegalStateException e) {
            return 0;
        }
    }

    int getDuration() {
        if (prepared) {
            try {
                int duration = player.getDuration();
                if (duration > 0) return duration;
            } catch (IllegalStateException ignored) {
            }
        }
        return song == null ? 0 : song.getDuration();
    }

    void setVolume(float volume) {
        if (player != null) player.setVolume(volume, volume);
    }

    private void resetPlayer() {
        prepared = false;
        playWhenPrepared = false;
        seekWhenPrepared = 0;
        if (player != null) {
            // A player in the error state can't be reused reliably
            player.release();
            player = null;
        }
    }

    void release() {
        resetPlayer();
        song = null;
    }
}
