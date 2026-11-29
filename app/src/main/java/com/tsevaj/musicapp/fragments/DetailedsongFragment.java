package com.tsevaj.musicapp.fragments;

import com.tsevaj.musicapp.R;
import com.tsevaj.musicapp.fragments.uielements.DetailedFragment;

/** First page of the detailed view: song information and the circular progress bar */
public class DetailedsongFragment extends DetailedFragment {
    @Override
    protected int getLayout() {
        return R.layout.song_detailed_view;
    }
}
