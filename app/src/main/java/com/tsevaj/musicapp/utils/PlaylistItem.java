package com.tsevaj.musicapp.utils;

public class PlaylistItem {
    private final String title;

    public PlaylistItem(String title) {
        this.title = title;
    }

    /** The "create a new playlist" row */
    public PlaylistItem() {
        this(null);
    }

    public boolean isCreateItem() {
        return title == null;
    }

    public String getTitle() {
        return title;
    }
}
