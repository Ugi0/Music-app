package com.tsevaj.musicapp.fragments;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.DividerItemDecoration;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.tsevaj.musicapp.R;
import com.tsevaj.musicapp.adapters.PlayListsAdapter;
import com.tsevaj.musicapp.fragments.uielements.MusicFragment;

public class PlaylistsFragment extends MusicFragment {
    private PlayListsAdapter adapter;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View root = createFrame(inflater, container, R.layout.library_fragment);
        getApp().getConfig().applyBackground(view);

        RecyclerView recyclerView = view.findViewById(R.id.recyclerView);
        LinearLayoutManager layoutManager = new LinearLayoutManager(requireContext());
        recyclerView.setLayoutManager(layoutManager);
        recyclerView.addItemDecoration(new DividerItemDecoration(requireContext(), layoutManager.getOrientation()));
        adapter = new PlayListsAdapter(main);
        recyclerView.setAdapter(adapter);

        SwipeRefreshLayout swipeRefreshLayout = view.findViewById(R.id.swipe_refresh);
        swipeRefreshLayout.setOnRefreshListener(() -> {
            adapter.reload();
            swipeRefreshLayout.setRefreshing(false);
        });
        return root;
    }

    @Override
    public void onDestroyView() {
        adapter = null;
        super.onDestroyView();
    }
}
