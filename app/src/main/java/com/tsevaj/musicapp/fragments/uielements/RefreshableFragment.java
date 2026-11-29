package com.tsevaj.musicapp.fragments.uielements;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.tsevaj.musicapp.R;
import com.tsevaj.musicapp.adapters.CustomAdapter;
import com.tsevaj.musicapp.services.playback.PlaybackListener;
import com.tsevaj.musicapp.utils.data.MusicItem;
import com.tsevaj.musicapp.utils.data.SortValue;
import com.tsevaj.musicapp.utils.files.MusicLibrary;

import java.util.List;

/**
 * A searchable, sortable list of songs that can be refreshed by swiping down.
 */
public abstract class RefreshableFragment extends MusicFragment implements PlaybackListener, MusicLibrary.Listener {
    protected RecyclerView recyclerView;
    protected CustomAdapter adapter;
    private String nameFilter = "";

    /** Which songs this screen shows */
    public abstract SortValue getListType();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View root = createFrame(inflater, container, R.layout.library_fragment);
        getApp().getConfig().applyBackground(view);

        recyclerView = view.findViewById(R.id.recyclerView);
        recyclerView.setHasFixedSize(true);
        recyclerView.setLayoutManager(new LinearLayoutManager(requireContext()));
        adapter = new CustomAdapter(main, this);
        recyclerView.setAdapter(adapter);

        SwipeRefreshLayout swipeRefreshLayout = view.findViewById(R.id.swipe_refresh);
        swipeRefreshLayout.setOnRefreshListener(() -> {
            getApp().getLibrary().reload();
            swipeRefreshLayout.setRefreshing(false);
        });
        return root;
    }

    @Override
    public void onStart() {
        super.onStart();
        getApp().getLibrary().addListener(this);
        getPlayback().addListener(this);
        // Favorites/playlists may have changed on another screen
        refreshList();
    }

    @Override
    public void onStop() {
        getApp().getLibrary().removeListener(this);
        getPlayback().removeListener(this);
        super.onStop();
    }

    @Override
    public void onDestroyView() {
        recyclerView = null;
        adapter = null;
        super.onDestroyView();
    }

    public void refreshList() {
        if (adapter == null) return;
        adapter.setSongs(getApp().getLibrary().getSongs(getListType(), nameFilter));
    }

    /** Search */
    public void setNameFilter(String filter) {
        String newFilter = filter == null ? "" : filter;
        if (newFilter.equals(nameFilter)) return;
        nameFilter = newFilter;
        refreshList();
    }

    /** The sort order changed: re-sort, and keep playing in the new order if playing from this list */
    public void onSortChanged() {
        refreshList();
        if (adapter == null) return;
        List<MusicItem> songs = adapter.getSongs();
        MusicItem current = getPlayback().getCurrentSong();
        if (current != null && songs.contains(current)) {
            getPlayback().updatePlayingList(songs);
        }
    }

    @Override
    public void onLibraryChanged() {
        refreshList();
    }

    @Override
    public void onSongChanged(MusicItem song) {
        // Highlights the playing song
        if (adapter != null) adapter.notifyDataSetChanged();
    }
}
