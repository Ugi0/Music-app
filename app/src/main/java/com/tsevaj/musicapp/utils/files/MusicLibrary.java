package com.tsevaj.musicapp.utils.files;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.os.Build;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.util.Log;

import androidx.core.content.ContextCompat;

import com.tsevaj.musicapp.R;
import com.tsevaj.musicapp.utils.SharedPreferencesHandler;
import com.tsevaj.musicapp.utils.SongQuery;
import com.tsevaj.musicapp.utils.data.MusicItem;
import com.tsevaj.musicapp.utils.data.SortValue;

import org.jaudiotagger.audio.AudioFileIO;
import org.jaudiotagger.tag.FieldKey;
import org.jaudiotagger.tag.Tag;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Locally stored songs. Loaded once from the MediaStore and reloaded when the user refreshes.
 * Use from the main thread.
 */
public class MusicLibrary {
    private static final String TAG = "MusicLibrary";

    public interface Listener {
        /** Called on the main thread when songs were (re)loaded or artist information was updated */
        void onLibraryChanged();
    }

    private final Context context;
    private final SharedPreferencesHandler preferences;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final ExecutorService tagExecutor = Executors.newSingleThreadExecutor();
    private final List<Listener> listeners = new CopyOnWriteArrayList<>();
    private final Random random = new Random();
    private List<MusicItem> songs = Collections.emptyList();
    private boolean loaded;

    public MusicLibrary(Context context, SharedPreferencesHandler preferences) {
        this.context = context.getApplicationContext();
        this.preferences = preferences;
    }

    public void addListener(Listener listener) {
        listeners.add(listener);
    }

    public void removeListener(Listener listener) {
        listeners.remove(listener);
    }

    public static boolean hasStoragePermission(Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            return Environment.isExternalStorageManager();
        }
        return ContextCompat.checkSelfPermission(context, Manifest.permission.READ_EXTERNAL_STORAGE)
                == PackageManager.PERMISSION_GRANTED;
    }

    public boolean isLoaded() {
        return loaded;
    }

    /** Loads the songs if not loaded yet and the permission has been granted */
    public void ensureLoaded() {
        if (!loaded) reload();
    }

    public void reload() {
        if (!hasStoragePermission(context)) {
            Log.w(TAG, "No storage permission, can't load songs");
            return;
        }
        songs = Collections.unmodifiableList(queryMediaStore());
        loaded = true;
        notifyChanged();
        loadMissingArtists(songs);
    }

    /** All songs, without user filters */
    public List<MusicItem> getAllSongs() {
        ensureLoaded();
        return songs;
    }

    /** Songs longer than the minimum length and in the chosen folder, in the chosen sort order */
    public List<MusicItem> getSongs(SortValue type, String nameFilter) {
        ensureLoaded();
        Collection<String> allowedTitles = null;
        switch (type.getSortOption()) {
            case FAVORITES:
                allowedTitles = preferences.getFavoriteTitles();
                break;
            case PLAYLIST:
                allowedTitles = preferences.getPlaylistTitles(type.getData());
                break;
            default:
                break;
        }
        List<MusicItem> result = SongQuery.filter(songs, allowedTitles, nameFilter,
                preferences.getMinLengthSeconds() * 1000L, preferences.getSongFolder());
        return SongQuery.sort(result, preferences.getSortOption(), preferences.isSortReversed(), random);
    }

    public MusicItem findByHash(String hash) {
        if (hash == null || hash.isEmpty()) return null;
        for (MusicItem song : getAllSongs()) {
            if (song.getHash().equals(hash)) return song;
        }
        return null;
    }

    /**
     * Deletes the song file and forgets it.
     *
     * @return true if the file was deleted
     */
    public boolean delete(MusicItem song) {
        try {
            Files.deleteIfExists(Paths.get(song.getLocation()));
        } catch (IOException | SecurityException e) {
            Log.e(TAG, "Could not delete " + song.getLocation(), e);
            return false;
        }
        List<MusicItem> copy = new ArrayList<>(songs);
        copy.remove(song);
        songs = Collections.unmodifiableList(copy);
        preferences.forgetSong(song);
        notifyChanged();
        return true;
    }

    private List<MusicItem> queryMediaStore() {
        List<MusicItem> list = new ArrayList<>();
        String[] projection = {
                MediaStore.Audio.Media.TITLE,
                MediaStore.Audio.Media.ARTIST,
                MediaStore.Audio.Media.DURATION,
                MediaStore.Audio.Media.DATA,
                MediaStore.Audio.Media.SIZE,
                MediaStore.Audio.Media.MIME_TYPE,
                MediaStore.Audio.Media.DATE_MODIFIED,
        };
        String filenameNumberRegex = context.getString(R.string.Regex_replace_filenameNumber);
        try (Cursor cursor = context.getContentResolver().query(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, projection, null, null, null)) {
            if (cursor == null) return list;
            int titleColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE);
            int artistColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST);
            int durationColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION);
            int locationColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATA);
            int sizeColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE);
            int typeColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.MIME_TYPE);
            int modifiedColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_MODIFIED);
            while (cursor.moveToNext()) {
                String location = cursor.getString(locationColumn);
                if (location == null || !new File(location).exists()) continue;
                String title = cursor.getString(titleColumn);
                if (title == null) title = new File(location).getName();
                String artist = cursor.getString(artistColumn);
                if (artist == null || MediaStore.UNKNOWN_STRING.equals(artist)) artist = "";
                list.add(new MusicItem(
                        title.replaceAll(filenameNumberRegex, ""), // Replace SongName(1) with just SongName
                        artist,
                        cursor.getLong(sizeColumn),
                        cursor.getString(typeColumn),
                        cursor.getLong(modifiedColumn),
                        location,
                        cursor.getInt(durationColumn)
                ));
            }
        } catch (RuntimeException e) {
            Log.e(TAG, "Could not read songs", e);
        }
        return list;
    }

    /** Reads artist tags from files the MediaStore had no artist for */
    private void loadMissingArtists(List<MusicItem> list) {
        List<MusicItem> missing = new ArrayList<>();
        for (MusicItem song : list) {
            if (!song.hasArtist()) missing.add(song);
        }
        if (missing.isEmpty()) return;
        tagExecutor.execute(() -> {
            boolean changed = false;
            for (MusicItem song : missing) {
                try {
                    Tag tag = AudioFileIO.read(new File(song.getLocation())).getTag();
                    if (tag == null) continue;
                    String artist = tag.getFirst(FieldKey.ARTIST);
                    if (artist != null && !artist.isEmpty()) {
                        song.setArtist(artist);
                        changed = true;
                    }
                } catch (Exception e) {
                    // Unsupported or broken file, keep the artist unknown
                    Log.d(TAG, "Could not read tags of " + song.getLocation() + ": " + e);
                }
            }
            if (changed) mainHandler.post(this::notifyChanged);
        });
    }

    private void notifyChanged() {
        for (Listener listener : listeners) {
            listener.onLibraryChanged();
        }
    }
}
