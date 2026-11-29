package com.tsevaj.musicapp.utils;

import android.content.Context;
import android.content.SharedPreferences;

import com.tsevaj.musicapp.utils.data.MusicItem;
import com.tsevaj.musicapp.utils.enums.ReplayValues;
import com.tsevaj.musicapp.utils.enums.SortOption;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * All persisted data except appearance settings (see {@link ApplicationConfig}).
 * <p>
 * Favorites and playlists are stored as newline separated song titles, the same format the app has
 * always used, so existing saved data keeps working.
 */
public class SharedPreferencesHandler {
    public static final String PREFERENCES_NAME = "SAVEDATA";

    private static final String KEY_FAVORITES = "FAVORITES";
    private static final String KEY_PLAYLISTS = "PLAYLISTS";
    private static final String PLAYLIST_PREFIX = "PLAYLIST_";
    private static final String KEY_SHUFFLE = "SHUFFLE";
    private static final String KEY_REPLAY_MODE = "REPLAY_MODE";
    private static final String KEY_ASCENDING = "ASCENDING";
    private static final String KEY_MIN_SIZE = "MIN_SIZE";
    private static final String KEY_SONG_FOLDER = "SONG_FOLDER";
    private static final String KEY_SAVE_STATE = "SAVE_STATE";
    private static final String KEY_SAVED_SONG_HASH = "SAVED_SONG_HASH";
    private static final String KEY_SAVED_SONG_TIME = "SAVED_SONG_TIME";

    public static final int DEFAULT_MIN_LENGTH_SECONDS = 60;

    private final SharedPreferences preferences;

    public SharedPreferencesHandler(Context context) {
        preferences = context.getApplicationContext().getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE);
    }

    SharedPreferences getPreferences() {
        return preferences;
    }

    // ---- Favorites ----

    public Set<String> getFavoriteTitles() {
        return readSet(KEY_FAVORITES);
    }

    public boolean isFavorite(MusicItem song) {
        return song != null && getFavoriteTitles().contains(song.getTitle());
    }

    public void setFavorite(MusicItem song, boolean favorite) {
        Set<String> favorites = getFavoriteTitles();
        if (favorite) favorites.add(song.getTitle());
        else favorites.remove(song.getTitle());
        writeSet(KEY_FAVORITES, favorites);
    }

    // ---- Playlists ----

    public List<String> getPlaylists() {
        return new ArrayList<>(readSet(KEY_PLAYLISTS));
    }

    /** @return false if the name is invalid or the playlist already exists */
    public boolean addPlaylist(String name) {
        String cleaned = name == null ? "" : name.replace("\n", " ").trim();
        Set<String> playlists = readSet(KEY_PLAYLISTS);
        if (cleaned.isEmpty() || playlists.contains(cleaned)) return false;
        playlists.add(cleaned);
        writeSet(KEY_PLAYLISTS, playlists);
        return true;
    }

    public void removePlaylist(String name) {
        Set<String> playlists = readSet(KEY_PLAYLISTS);
        playlists.remove(name);
        preferences.edit()
                .putString(KEY_PLAYLISTS, String.join("\n", playlists))
                .remove(PLAYLIST_PREFIX + name)
                .apply();
    }

    public Set<String> getPlaylistTitles(String playlist) {
        return readSet(PLAYLIST_PREFIX + playlist);
    }

    public boolean isInPlaylist(String playlist, MusicItem song) {
        return getPlaylistTitles(playlist).contains(song.getTitle());
    }

    public void setInPlaylist(String playlist, MusicItem song, boolean include) {
        Set<String> titles = getPlaylistTitles(playlist);
        if (include) titles.add(song.getTitle());
        else titles.remove(song.getTitle());
        writeSet(PLAYLIST_PREFIX + playlist, titles);
    }

    /** Removes a song from favorites and all playlists, e.g. after the file was deleted */
    public void forgetSong(MusicItem song) {
        setFavorite(song, false);
        for (String playlist : getPlaylists()) {
            setInPlaylist(playlist, song, false);
        }
    }

    // ---- Playback modes ----

    public boolean isShuffle() {
        return preferences.getBoolean(KEY_SHUFFLE, false);
    }

    public void setShuffle(boolean shuffle) {
        preferences.edit().putBoolean(KEY_SHUFFLE, shuffle).apply();
    }

    public ReplayValues getReplayMode() {
        return ReplayValues.fromStoredValue(preferences.getInt(KEY_REPLAY_MODE, ReplayValues.ALL.getStoredValue()));
    }

    public void setReplayMode(ReplayValues mode) {
        preferences.edit().putInt(KEY_REPLAY_MODE, mode.getStoredValue()).apply();
    }

    // ---- Library ----

    public SortOption getSortOption() {
        return SortOption.parse(preferences.getString(SortOption.NAME, SortOption.DATE.name()));
    }

    public void setSortOption(SortOption option) {
        preferences.edit().putString(SortOption.NAME, option.name()).apply();
    }

    /** The "ASCENDING" key historically meant the default direction, so reversed is its inverse */
    public boolean isSortReversed() {
        return !preferences.getBoolean(KEY_ASCENDING, true);
    }

    public void setSortReversed(boolean reversed) {
        preferences.edit().putBoolean(KEY_ASCENDING, !reversed).apply();
    }

    public int getMinLengthSeconds() {
        return preferences.getInt(KEY_MIN_SIZE, DEFAULT_MIN_LENGTH_SECONDS);
    }

    public void setMinLengthSeconds(int seconds) {
        preferences.edit().putInt(KEY_MIN_SIZE, seconds).apply();
    }

    public String getSongFolder() {
        return preferences.getString(KEY_SONG_FOLDER, "");
    }

    public void setSongFolder(String folder) {
        preferences.edit().putString(KEY_SONG_FOLDER, folder).apply();
    }

    // ---- Saved state ----

    public boolean isSaveState() {
        return preferences.getBoolean(KEY_SAVE_STATE, false);
    }

    public void setSaveState(boolean saveState) {
        preferences.edit().putBoolean(KEY_SAVE_STATE, saveState).apply();
    }

    public void saveSongState(MusicItem song, int positionMs) {
        if (song == null) return;
        preferences.edit()
                .putString(KEY_SAVED_SONG_HASH, song.getHash())
                .putString(KEY_SAVED_SONG_TIME, String.valueOf(positionMs))
                .apply();
    }

    public String getSavedSongHash() {
        return preferences.getString(KEY_SAVED_SONG_HASH, "");
    }

    public int getSavedSongTime() {
        try {
            return Integer.parseInt(preferences.getString(KEY_SAVED_SONG_TIME, "0"));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    // ---- Helpers ----

    private Set<String> readSet(String key) {
        Set<String> result = new LinkedHashSet<>();
        for (String value : Arrays.asList(preferences.getString(key, "").split("\n"))) {
            if (!value.trim().isEmpty()) result.add(value);
        }
        return result;
    }

    private void writeSet(String key, Set<String> values) {
        preferences.edit().putString(key, String.join("\n", values)).apply();
    }
}
