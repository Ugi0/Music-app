package com.tsevaj.musicapp.utils;

import com.tsevaj.musicapp.utils.data.MusicItem;
import com.tsevaj.musicapp.utils.enums.SortOption;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/**
 * Pure filtering and sorting of song lists, without side effects on the input.
 */
public final class SongQuery {
    private SongQuery() {}

    /**
     * @param songs          all songs
     * @param allowedTitles  if not null, only songs whose title is in this collection are kept (favorites/playlists)
     * @param nameFilter     case-insensitive search applied to title and artist, may be empty
     * @param minDurationMs  songs shorter than this are dropped
     * @param folder         if not empty, only songs whose location contains this string are kept
     */
    public static List<MusicItem> filter(List<MusicItem> songs, Collection<String> allowedTitles,
                                         String nameFilter, long minDurationMs, String folder) {
        String query = nameFilter == null ? "" : nameFilter.trim().toLowerCase(Locale.ROOT);
        String folderFilter = folder == null ? "" : folder.trim();
        List<MusicItem> result = new ArrayList<>();
        for (MusicItem item : songs) {
            if (allowedTitles != null && !allowedTitles.contains(item.getTitle())) continue;
            if (item.getDuration() < minDurationMs) continue;
            if (!folderFilter.isEmpty() && !item.getLocation().contains(folderFilter)) continue;
            if (!query.isEmpty()
                    && !item.getTitle().toLowerCase(Locale.ROOT).contains(query)
                    && !item.getArtist().toLowerCase(Locale.ROOT).contains(query)) continue;
            result.add(item);
        }
        return result;
    }

    /**
     * Sorts the list in place and returns it.
     *
     * @param reversed reverse the default direction of the sort option
     */
    public static List<MusicItem> sort(List<MusicItem> songs, SortOption option, boolean reversed, Random random) {
        Comparator<MusicItem> comparator = option.comparator();
        if (comparator == null) {
            Collections.shuffle(songs, random);
            return songs;
        }
        songs.sort(reversed ? comparator.reversed() : comparator);
        return songs;
    }
}
