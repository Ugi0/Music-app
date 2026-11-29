package com.tsevaj.musicapp.services.playback;

import com.tsevaj.musicapp.utils.data.MusicItem;
import com.tsevaj.musicapp.utils.enums.ReplayValues;

import java.util.List;

/**
 * Everything a view needs to control playback. Views only talk to this interface, so another main
 * view (for example one that streams songs from an online service, where {@link MusicItem#getLocation()}
 * is a URL) can reuse the same player, notification and Bluetooth controls.
 * <p>
 * Must be used from the main thread.
 */
public interface PlaybackController {
    void addListener(PlaybackListener listener);

    void removeListener(PlaybackListener listener);

    /**
     * Plays a song, choosing the following songs from the given list.
     */
    void play(MusicItem song, List<MusicItem> fromList);

    /** Updates the list following songs are chosen from, e.g. after the user re-sorted it */
    void updatePlayingList(List<MusicItem> list);

    /** Play the song after the current one */
    void addToQueue(MusicItem song);

    void togglePlayPause();

    void resume();

    void pause();

    void next();

    /** Restarts the current song if it has played for a while, otherwise goes to the previous song */
    void previous();

    void seekTo(int positionMs);

    /** @return current song or null */
    MusicItem getCurrentSong();

    boolean isPlaying();

    int getPosition();

    int getDuration();

    boolean isShuffle();

    void setShuffle(boolean shuffle);

    ReplayValues getReplayMode();

    void setReplayMode(ReplayValues mode);

    /** Whether following songs are chosen from the whole library instead of the list the song was started from */
    boolean isUsingWholeList();

    void setUseWholeList(boolean value);

    /** Removes the song from the queue, skipping it if it is playing */
    void onSongDeleted(MusicItem song);
}
