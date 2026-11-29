package com.tsevaj.musicapp.services.playback;

import com.tsevaj.musicapp.utils.data.MusicItem;
import com.tsevaj.musicapp.utils.enums.ReplayValues;

/**
 * Receives playback changes. All methods are called on the main thread.
 */
public interface PlaybackListener {
    /** @param song the new song, null if nothing is loaded */
    default void onSongChanged(MusicItem song) {}

    default void onPlayStateChanged(boolean playing) {}

    default void onModesChanged(boolean shuffle, ReplayValues replay) {}
}
