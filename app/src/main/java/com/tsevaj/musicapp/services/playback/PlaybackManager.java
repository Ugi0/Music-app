package com.tsevaj.musicapp.services.playback;

import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.support.v4.media.MediaMetadataCompat;
import android.support.v4.media.session.MediaSessionCompat;
import android.support.v4.media.session.PlaybackStateCompat;
import android.util.Log;

import com.tsevaj.musicapp.MainActivity;
import com.tsevaj.musicapp.utils.MusicList;
import com.tsevaj.musicapp.utils.SharedPreferencesHandler;
import com.tsevaj.musicapp.utils.data.MusicItem;
import com.tsevaj.musicapp.utils.data.SortValue;
import com.tsevaj.musicapp.utils.enums.MusicListType;
import com.tsevaj.musicapp.utils.enums.ReplayValues;
import com.tsevaj.musicapp.utils.files.MusicLibrary;

import java.util.List;
import java.util.Random;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Owns the media player, the play queue and the media session. There is one instance per process
 * (see {@link com.tsevaj.musicapp.MusicApplication}), so playback state survives the activity being
 * recreated or closed. {@link PlaybackService} keeps the process alive and shows the notification
 * while music is playing.
 * <p>
 * The media session is what Bluetooth devices (car radios, headsets) and the notification control.
 * It is a {@link MediaSessionCompat} because only compat sessions support repeat and shuffle commands
 * over Bluetooth.
 */
public class PlaybackManager implements PlaybackController, MusicPlayer.Callback {
    private static final String TAG = "PlaybackManager";
    private static final int PREVIOUS_RESTARTS_SONG_AFTER_MS = 3000;
    private static final int MAX_CONSECUTIVE_ERRORS = 5;
    private static final float DUCK_VOLUME = 0.2f;

    private static final long SUPPORTED_ACTIONS = PlaybackStateCompat.ACTION_PLAY
            | PlaybackStateCompat.ACTION_PAUSE
            | PlaybackStateCompat.ACTION_PLAY_PAUSE
            | PlaybackStateCompat.ACTION_STOP
            | PlaybackStateCompat.ACTION_SKIP_TO_NEXT
            | PlaybackStateCompat.ACTION_SKIP_TO_PREVIOUS
            | PlaybackStateCompat.ACTION_SEEK_TO
            | PlaybackStateCompat.ACTION_SET_REPEAT_MODE
            | PlaybackStateCompat.ACTION_SET_SHUFFLE_MODE;

    private final Context context;
    private final SharedPreferencesHandler preferences;
    private final MusicLibrary library;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final List<PlaybackListener> listeners = new CopyOnWriteArrayList<>();
    private final MusicList queue = new MusicList(new Random());
    private final MusicPlayer player;
    private final MediaSessionCompat session;
    private final AudioManager audioManager;
    private AudioFocusRequest focusRequest;

    private boolean shuffle;
    private ReplayValues replayMode;
    private boolean pausedByFocusLoss;
    private boolean noisyReceiverRegistered;
    private int consecutiveErrors;
    /** Whether the song being loaded was supposed to start playing */
    private boolean lastLoadStartsPlaying;

    /** Pauses when headphones are unplugged or a Bluetooth device (e.g. the car) disconnects */
    private final BroadcastReceiver noisyReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context c, Intent intent) {
            if (AudioManager.ACTION_AUDIO_BECOMING_NOISY.equals(intent.getAction())) {
                pause();
            }
        }
    };

    private final AudioManager.OnAudioFocusChangeListener focusListener = this::onAudioFocusChange;

    public PlaybackManager(Context context, SharedPreferencesHandler preferences, MusicLibrary library) {
        this.context = context.getApplicationContext();
        this.preferences = preferences;
        this.library = library;
        this.player = new MusicPlayer(this.context, this);
        this.audioManager = (AudioManager) this.context.getSystemService(Context.AUDIO_SERVICE);
        this.shuffle = preferences.isShuffle();
        this.replayMode = preferences.getReplayMode();

        session = new MediaSessionCompat(this.context, "MusicPlayer");
        session.setCallback(new SessionCallback(), handler);
        Intent openApp = new Intent(this.context, MainActivity.class)
                .setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        session.setSessionActivity(PendingIntent.getActivity(this.context, 0, openApp,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
        session.setShuffleMode(toSessionShuffleMode(shuffle));
        session.setRepeatMode(toSessionRepeatMode(replayMode));
        updatePlaybackState();

        library.addListener(() -> {
            queue.setWholeList(wholeLibrary());
            // Artist information may have been filled in
            updateMetadata();
        });
    }

    public MediaSessionCompat.Token getSessionToken() {
        return session.getSessionToken();
    }

    // ---- PlaybackController ----

    @Override
    public void addListener(PlaybackListener listener) {
        if (!listeners.contains(listener)) listeners.add(listener);
    }

    @Override
    public void removeListener(PlaybackListener listener) {
        listeners.remove(listener);
    }

    @Override
    public void play(MusicItem song, List<MusicItem> fromList) {
        queue.setContextList(fromList);
        queue.setWholeList(wholeLibrary());
        queue.setCurrent(song);
        startSong(song, true, 0);
    }

    @Override
    public void updatePlayingList(List<MusicItem> list) {
        queue.setContextList(list);
    }

    @Override
    public void addToQueue(MusicItem song) {
        queue.addToQueue(song);
    }

    @Override
    public void togglePlayPause() {
        if (isPlaying()) pause();
        else resume();
    }

    @Override
    public void resume() {
        MusicItem current = queue.getCurrent();
        if (current == null) {
            // e.g. the car radio sent "play" before anything was chosen
            if (!restoreSavedState(true)) {
                List<MusicItem> songs = wholeLibrary();
                if (!songs.isEmpty()) play(songs.get(0), songs);
            }
            return;
        }
        pausedByFocusLoss = false;
        if (!requestAudioFocus()) return;
        player.play(); // Reloads the song if the player was released after an error
        onPlayStateMaybeChanged();
    }

    @Override
    public void pause() {
        pausedByFocusLoss = false;
        player.pause();
        onPlayStateMaybeChanged();
        saveState();
    }

    @Override
    public void next() {
        MusicItem next = queue.next(true, shuffle, replayMode);
        if (next != null) startSong(next, true, 0);
    }

    @Override
    public void previous() {
        MusicItem current = queue.getCurrent();
        if (current == null) return;
        if (player.getPosition() > PREVIOUS_RESTARTS_SONG_AFTER_MS) {
            seekTo(0);
            return;
        }
        MusicItem previous = queue.previous();
        if (previous == null || previous.equals(current)) {
            seekTo(0);
        } else {
            startSong(previous, true, 0);
        }
    }

    @Override
    public void seekTo(int positionMs) {
        player.seekTo(positionMs);
        updatePlaybackState();
    }

    @Override
    public MusicItem getCurrentSong() {
        return queue.getCurrent();
    }

    @Override
    public boolean isPlaying() {
        return player.isPlayingOrLoading();
    }

    /** Paused only temporarily because another app (e.g. a phone call) took the audio focus */
    public boolean isPausedTransiently() {
        return pausedByFocusLoss;
    }

    @Override
    public int getPosition() {
        return player.getPosition();
    }

    @Override
    public int getDuration() {
        return player.getDuration();
    }

    @Override
    public boolean isShuffle() {
        return shuffle;
    }

    @Override
    public void setShuffle(boolean shuffle) {
        this.shuffle = shuffle;
        preferences.setShuffle(shuffle);
        session.setShuffleMode(toSessionShuffleMode(shuffle));
        notifyModesChanged();
    }

    @Override
    public ReplayValues getReplayMode() {
        return replayMode;
    }

    @Override
    public void setReplayMode(ReplayValues mode) {
        this.replayMode = mode;
        preferences.setReplayMode(mode);
        session.setRepeatMode(toSessionRepeatMode(mode));
        notifyModesChanged();
    }

    @Override
    public boolean isUsingWholeList() {
        return queue.isUsingWholeList();
    }

    @Override
    public void setUseWholeList(boolean value) {
        queue.setUseWholeList(value);
    }

    @Override
    public void onSongDeleted(MusicItem song) {
        if (song.equals(queue.getCurrent())) {
            boolean wasPlaying = isPlaying();
            MusicItem next = queue.next(true, shuffle, replayMode);
            queue.remove(song);
            if (next != null && !next.equals(song)) {
                startSong(next, wasPlaying, 0);
            } else {
                stop();
            }
        } else {
            queue.remove(song);
        }
    }

    // ---- State saving ----

    /** Remembers the current song and position so it can be restored on the next start */
    public void saveState() {
        MusicItem current = queue.getCurrent();
        if (current != null) {
            preferences.saveSongState(current, player.getPosition());
        }
    }

    /**
     * Loads the song that was playing when the app was closed.
     *
     * @param startPlaying start playback right away
     * @return true if a song was restored
     */
    public boolean restoreSavedState(boolean startPlaying) {
        if (queue.getCurrent() != null) return false;
        MusicItem song = library.findByHash(preferences.getSavedSongHash());
        if (song == null) return false;
        List<MusicItem> songs = wholeLibrary();
        queue.setContextList(songs);
        queue.setWholeList(songs);
        queue.setCurrent(song);
        startSong(song, startPlaying, preferences.getSavedSongTime());
        return true;
    }

    // ---- Internals ----

    private List<MusicItem> wholeLibrary() {
        return library.getSongs(new SortValue(MusicListType.ALL), "");
    }

    private void startSong(MusicItem song, boolean startPlaying, int positionMs) {
        // Don't play over e.g. a phone call
        if (startPlaying && !requestAudioFocus()) startPlaying = false;
        lastLoadStartsPlaying = startPlaying;
        pausedByFocusLoss = false;
        session.setActive(true);
        player.load(song, startPlaying, positionMs);
        updateMetadata();
        for (PlaybackListener listener : listeners) {
            listener.onSongChanged(song);
        }
        onPlayStateMaybeChanged();
    }

    private void stop() {
        player.release();
        queue.clearCurrent();
        abandonAudioFocus();
        updateMetadata();
        for (PlaybackListener listener : listeners) {
            listener.onSongChanged(null);
        }
        onPlayStateMaybeChanged();
    }

    @Override
    public void onCompletion() {
        MusicItem next = queue.next(false, shuffle, replayMode);
        if (next != null) {
            startSong(next, true, 0);
        } else {
            // Reached the end of the list with repeat off
            player.seekTo(0);
            onPlayStateMaybeChanged();
            saveState();
        }
    }

    @Override
    public void onError(MusicItem song) {
        consecutiveErrors++;
        // Post so a broken song can't cause deep recursion through load() -> onError()
        handler.post(() -> {
            if (consecutiveErrors >= MAX_CONSECUTIVE_ERRORS) {
                Log.w(TAG, "Too many songs failed to play, stopping");
                consecutiveErrors = 0;
                onPlayStateMaybeChanged();
                return;
            }
            // Skip like the song had ended, keeping a paused song paused
            boolean startPlaying = lastLoadStartsPlaying;
            MusicItem next = queue.next(false, shuffle, replayMode);
            if (next != null && !next.equals(song)) {
                startSong(next, startPlaying, 0);
            } else {
                onPlayStateMaybeChanged();
            }
        });
    }

    @Override
    public void onPrepared() {
        consecutiveErrors = 0;
        updateMetadata();
        onPlayStateMaybeChanged();
    }

    private void onPlayStateMaybeChanged() {
        boolean playing = isPlaying();
        updatePlaybackState();
        if (playing) {
            registerNoisyReceiver();
            PlaybackService.start(context);
        } else {
            unregisterNoisyReceiver();
        }
        // Always notify: the service also uses this to refresh the notification after song changes
        for (PlaybackListener listener : listeners) {
            listener.onPlayStateChanged(playing);
        }
    }

    private void notifyModesChanged() {
        for (PlaybackListener listener : listeners) {
            listener.onModesChanged(shuffle, replayMode);
        }
    }

    private void updateMetadata() {
        MusicItem song = queue.getCurrent();
        if (song == null) {
            session.setMetadata(null);
            return;
        }
        session.setMetadata(new MediaMetadataCompat.Builder()
                .putString(MediaMetadataCompat.METADATA_KEY_MEDIA_ID, song.getHash())
                .putString(MediaMetadataCompat.METADATA_KEY_TITLE, song.getTitle())
                .putString(MediaMetadataCompat.METADATA_KEY_DISPLAY_TITLE, song.getTitle())
                .putString(MediaMetadataCompat.METADATA_KEY_ARTIST, song.getArtist())
                .putString(MediaMetadataCompat.METADATA_KEY_DISPLAY_SUBTITLE, song.getArtist())
                .putLong(MediaMetadataCompat.METADATA_KEY_DURATION, player.getDuration())
                .build());
    }

    private void updatePlaybackState() {
        int state;
        if (queue.getCurrent() == null) state = PlaybackStateCompat.STATE_NONE;
        else if (isPlaying()) state = PlaybackStateCompat.STATE_PLAYING;
        else state = PlaybackStateCompat.STATE_PAUSED;
        session.setPlaybackState(new PlaybackStateCompat.Builder()
                .setActions(SUPPORTED_ACTIONS)
                .setState(state, player.getPosition(), state == PlaybackStateCompat.STATE_PLAYING ? 1f : 0f,
                        SystemClock.elapsedRealtime())
                .build());
    }

    /** @return false if the focus was denied, e.g. during a phone call */
    private boolean requestAudioFocus() {
        if (focusRequest == null) {
            focusRequest = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                    .setAudioAttributes(new AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build())
                    .setOnAudioFocusChangeListener(focusListener, handler)
                    .build();
        }
        int result = audioManager.requestAudioFocus(focusRequest);
        player.setVolume(1f);
        if (result == AudioManager.AUDIOFOCUS_REQUEST_FAILED) {
            Log.w(TAG, "Audio focus denied");
            return false;
        }
        return true;
    }

    private void abandonAudioFocus() {
        if (focusRequest != null) audioManager.abandonAudioFocusRequest(focusRequest);
    }

    private void registerNoisyReceiver() {
        if (!noisyReceiverRegistered) {
            context.registerReceiver(noisyReceiver, new IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY));
            noisyReceiverRegistered = true;
        }
    }

    private void unregisterNoisyReceiver() {
        if (noisyReceiverRegistered) {
            context.unregisterReceiver(noisyReceiver);
            noisyReceiverRegistered = false;
        }
    }

    private void onAudioFocusChange(int change) {
        switch (change) {
            case AudioManager.AUDIOFOCUS_GAIN:
                player.setVolume(1f);
                if (pausedByFocusLoss) {
                    pausedByFocusLoss = false;
                    player.play();
                    onPlayStateMaybeChanged();
                }
                break;
            case AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK:
                player.setVolume(DUCK_VOLUME);
                break;
            case AudioManager.AUDIOFOCUS_LOSS_TRANSIENT:
                if (player.isPlayingOrLoading()) {
                    player.pause();
                    pausedByFocusLoss = true;
                    onPlayStateMaybeChanged();
                }
                break;
            case AudioManager.AUDIOFOCUS_LOSS:
                pause();
                break;
            default:
                break;
        }
    }

    // ---- Session mode mapping ----

    private static int toSessionShuffleMode(boolean shuffle) {
        return shuffle ? PlaybackStateCompat.SHUFFLE_MODE_ALL : PlaybackStateCompat.SHUFFLE_MODE_NONE;
    }

    private static int toSessionRepeatMode(ReplayValues mode) {
        switch (mode) {
            case OFF: return PlaybackStateCompat.REPEAT_MODE_NONE;
            case ONE: return PlaybackStateCompat.REPEAT_MODE_ONE;
            default: return PlaybackStateCompat.REPEAT_MODE_ALL;
        }
    }

    private static ReplayValues fromSessionRepeatMode(int mode) {
        switch (mode) {
            case PlaybackStateCompat.REPEAT_MODE_NONE: return ReplayValues.OFF;
            case PlaybackStateCompat.REPEAT_MODE_ONE: return ReplayValues.ONE;
            default: return ReplayValues.ALL; // ALL, GROUP
        }
    }

    /** Commands from Bluetooth devices, the notification, the lock screen etc. */
    private class SessionCallback extends MediaSessionCompat.Callback {
        @Override
        public void onPlay() {
            resume();
        }

        @Override
        public void onPause() {
            pause();
        }

        @Override
        public void onStop() {
            pause();
        }

        @Override
        public void onSkipToNext() {
            next();
        }

        @Override
        public void onSkipToPrevious() {
            previous();
        }

        @Override
        public void onSeekTo(long pos) {
            seekTo((int) pos);
        }

        @Override
        public void onSetRepeatMode(int repeatMode) {
            setReplayMode(fromSessionRepeatMode(repeatMode));
        }

        @Override
        public void onSetShuffleMode(int shuffleMode) {
            setShuffle(shuffleMode != PlaybackStateCompat.SHUFFLE_MODE_NONE);
        }
    }
}
