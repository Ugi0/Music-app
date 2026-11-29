package com.tsevaj.musicapp.adapters;

import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;
import androidx.viewpager2.adapter.FragmentStateAdapter;

import com.tsevaj.musicapp.fragments.DetailedLyricsFragment;
import com.tsevaj.musicapp.fragments.DetailedsongFragment;

/**
 * Pages of the detailed view. Each page listens to playback changes itself.
 */
public class PagerAdapter extends FragmentStateAdapter {

    public PagerAdapter(@NonNull Fragment parent) {
        // Using the parent fragment (not the activity) keeps the pages in its child fragment manager
        super(parent);
    }

    @NonNull
    @Override
    public Fragment createFragment(int position) {
        return position == 0 ? new DetailedsongFragment() : new DetailedLyricsFragment();
    }

    @Override
    public int getItemCount() {
        return 2;
    }
}
