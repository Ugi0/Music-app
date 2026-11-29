package com.tsevaj.musicapp.utils.data;

import com.tsevaj.musicapp.utils.enums.MusicListType;

import java.util.Objects;

/**
 * Describes which list of songs is shown: the whole library, favorites or a named playlist.
 */
public class SortValue {
    private final MusicListType sortOption;
    private final String data;

    public SortValue(MusicListType sortOption) {
        this(sortOption, "");
    }

    public SortValue(MusicListType sortOption, String data) {
        this.sortOption = sortOption;
        this.data = data == null ? "" : data;
    }

    public MusicListType getSortOption() {
        return sortOption;
    }

    /** Playlist name when the type is {@link MusicListType#PLAYLIST} */
    public String getData() {
        return data;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof SortValue)) return false;
        SortValue other = (SortValue) o;
        return sortOption == other.sortOption && data.equals(other.data);
    }

    @Override
    public int hashCode() {
        return Objects.hash(sortOption, data);
    }
}
