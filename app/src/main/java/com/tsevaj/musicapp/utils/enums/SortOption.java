package com.tsevaj.musicapp.utils.enums;

import com.tsevaj.musicapp.utils.data.MusicItem;

import java.util.Comparator;

public enum SortOption {
    /** Newest first */
    DATE,
    /** Shortest first */
    LENGTH,
    /** A to Z */
    TITLE,
    RANDOM;

    /** Preference key the sort option is stored under (legacy name kept for saved settings) */
    public static final String NAME = "REPLAY";

    /** @return comparator for the default direction, or null for {@link #RANDOM} */
    public Comparator<MusicItem> comparator() {
        switch (this) {
            case DATE:
                return (a, b) -> Long.compare(b.getDateModified(), a.getDateModified());
            case LENGTH:
                return (a, b) -> Integer.compare(a.getDuration(), b.getDuration());
            case TITLE:
                return (a, b) -> a.getTitle().compareToIgnoreCase(b.getTitle());
            default:
                return null;
        }
    }

    /** Parses a stored value, falling back to {@link #DATE} for missing/unknown values */
    public static SortOption parse(String value) {
        if (value != null) {
            for (SortOption option : values()) {
                if (option.name().equals(value)) return option;
            }
        }
        return DATE;
    }
}
