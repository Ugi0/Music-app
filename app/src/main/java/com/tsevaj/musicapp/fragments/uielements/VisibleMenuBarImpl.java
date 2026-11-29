package com.tsevaj.musicapp.fragments.uielements;

import android.view.View;
import android.widget.ImageButton;
import android.widget.SeekBar;
import android.widget.TextView;

import com.tsevaj.musicapp.MainActivity;
import com.tsevaj.musicapp.MusicApplication;
import com.tsevaj.musicapp.R;
import com.tsevaj.musicapp.fragments.interfaces.HasProgressBar;
import com.tsevaj.musicapp.services.playback.PlaybackController;
import com.tsevaj.musicapp.services.playback.PlaybackListener;
import com.tsevaj.musicapp.utils.ProgressUpdater;
import com.tsevaj.musicapp.utils.data.MusicItem;

/**
 * The control bar shown at the bottom of song lists. Opens the detailed view when tapped.
 */
public class VisibleMenuBarImpl implements HasProgressBar, PlaybackListener {
    private static final int PROGRESS_MAX = 1000;

    private final View layout;
    private final MainActivity main;
    private final PlaybackController playback;
    private final ProgressUpdater progressUpdater = new ProgressUpdater(this);

    private final TextView songNameView;
    private final TextView songDescView;
    private final ImageButton btnPause;
    private final SeekBar progressBar;
    private boolean userSeeking;

    public VisibleMenuBarImpl(View barLayout, MainActivity main) {
        this.layout = barLayout;
        this.main = main;
        this.playback = MusicApplication.get(main).getPlayback();

        songNameView = layout.findViewById(R.id.Song_name);
        songDescView = layout.findViewById(R.id.Song_desc);
        btnPause = layout.findViewById(R.id.BtnPause);
        ImageButton btnPrev = layout.findViewById(R.id.BtnPrev);
        ImageButton btnNext = layout.findViewById(R.id.BtnNext);
        progressBar = layout.findViewById(R.id.progress_bar);
        progressBar.setMax(PROGRESS_MAX);

        btnNext.setOnClickListener(v -> playback.next());
        btnPrev.setOnClickListener(v -> playback.previous());
        btnPause.setOnClickListener(v -> playback.togglePlayPause());
        layout.setOnClickListener(v -> main.openSongDetails());

        progressBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
                userSeeking = true;
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
                userSeeking = false;
                playback.seekTo((int) ((long) playback.getDuration() * seekBar.getProgress() / PROGRESS_MAX));
            }
        });
    }

    /** Call when the screen becomes visible */
    public void start() {
        playback.addListener(this);
        onSongChanged(playback.getCurrentSong());
        onPlayStateChanged(playback.isPlaying());
    }

    /** Call when the screen is hidden */
    public void stop() {
        playback.removeListener(this);
        progressUpdater.stop();
    }

    @Override
    public void updateProgress() {
        if (userSeeking) return;
        int duration = playback.getDuration();
        progressBar.setProgress(duration <= 0 ? 0 : (int) ((long) playback.getPosition() * PROGRESS_MAX / duration));
    }

    @Override
    public void onSongChanged(MusicItem song) {
        if (song == null) {
            layout.setVisibility(View.GONE);
            progressUpdater.stop();
            return;
        }
        layout.setVisibility(View.VISIBLE);
        songNameView.setText(song.getTitle());
        songDescView.setText(song.getDesc());
        updateProgress();
    }

    @Override
    public void onPlayStateChanged(boolean playing) {
        btnPause.setBackgroundResource(playing ? R.drawable.ic_baseline_pause_24 : R.drawable.ic_baseline_play_arrow_24);
        if (playing) progressUpdater.start();
        else {
            progressUpdater.stop();
            updateProgress();
        }
    }
}
