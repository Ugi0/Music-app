package com.tsevaj.musicapp.fragments;

import android.os.Bundle;

import com.tsevaj.musicapp.fragments.uielements.RefreshableFragment;
import com.tsevaj.musicapp.utils.data.SortValue;
import com.tsevaj.musicapp.utils.enums.MusicListType;

/**
 * Shows the whole library, favorites or a playlist.
 */
public class LibraryFragment extends RefreshableFragment {
    private static final String ARG_TYPE = "type";
    private static final String ARG_DATA = "data";

    public static LibraryFragment newInstance(SortValue listType) {
        Bundle args = new Bundle();
        args.putString(ARG_TYPE, listType.getSortOption().name());
        args.putString(ARG_DATA, listType.getData());
        LibraryFragment fragment = new LibraryFragment();
        fragment.setArguments(args);
        return fragment;
    }

    @Override
    public SortValue getListType() {
        Bundle args = getArguments();
        if (args == null) return new SortValue(MusicListType.ALL);
        MusicListType type;
        try {
            type = MusicListType.valueOf(args.getString(ARG_TYPE, MusicListType.ALL.name()));
        } catch (IllegalArgumentException e) {
            type = MusicListType.ALL;
        }
        return new SortValue(type, args.getString(ARG_DATA, ""));
    }

    @Override
    protected boolean isTopLevel() {
        // Playlists are opened from the playlists screen, so show a back arrow
        return getListType().getSortOption() != MusicListType.PLAYLIST;
    }

    /** @return true for the whole library, the root screen */
    public boolean isWholeLibrary() {
        return getListType().getSortOption() == MusicListType.ALL;
    }
}
