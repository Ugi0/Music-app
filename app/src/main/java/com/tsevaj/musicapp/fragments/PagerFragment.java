package com.tsevaj.musicapp.fragments;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.viewpager2.widget.ViewPager2;

import com.tsevaj.musicapp.R;
import com.tsevaj.musicapp.adapters.PagerAdapter;
import com.tsevaj.musicapp.fragments.uielements.MusicFragment;
import com.tsevaj.musicapp.services.playback.PlaybackListener;
import com.tsevaj.musicapp.utils.data.MusicItem;

/**
 * The detailed view of the playing song, with song information and lyrics pages.
 */
public class PagerFragment extends MusicFragment implements PlaybackListener {

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View root = createFrame(inflater, container, R.layout.fragment_pager);
        ViewPager2 viewPager = view.findViewById(R.id.view_pager);
        viewPager.setAdapter(new PagerAdapter(this));
        return root;
    }

    @Override
    protected boolean isTopLevel() {
        return false;
    }

    @Override
    public void onStart() {
        super.onStart();
        getPlayback().addListener(this);
    }

    @Override
    public void onResume() {
        super.onResume();
        // e.g. restored after the app was killed: nothing to show
        if (getPlayback().getCurrentSong() == null) close();
    }

    @Override
    public void onStop() {
        getPlayback().removeListener(this);
        super.onStop();
    }

    @Override
    public void onSongChanged(MusicItem song) {
        if (song == null) close();
    }

    private void close() {
        if (isResumed() && !getParentFragmentManager().isStateSaved()) {
            getParentFragmentManager().popBackStack();
        }
    }
}
