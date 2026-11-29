package com.tsevaj.musicapp.fragments.uielements;

import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.PopupMenu;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.LayoutRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.tsevaj.musicapp.MusicApplication;
import com.tsevaj.musicapp.R;
import com.tsevaj.musicapp.fragments.interfaces.HasProgressBar;
import com.tsevaj.musicapp.services.playback.PlaybackController;
import com.tsevaj.musicapp.services.playback.PlaybackListener;
import com.tsevaj.musicapp.utils.ApplicationConfig;
import com.tsevaj.musicapp.utils.ProgressUpdater;
import com.tsevaj.musicapp.utils.SharedPreferencesHandler;
import com.tsevaj.musicapp.utils.data.MusicItem;
import com.tsevaj.musicapp.utils.enums.ReplayValues;
import com.tsevaj.musicapp.utils.files.MusicLibrary;

import java.util.List;

import me.tankery.lib.circularseekbar.CircularSeekBar;

/**
 * A page of the detailed song view, with the full set of playback controls.
 */
public abstract class DetailedFragment extends Fragment implements PlaybackListener, HasProgressBar {
    private static final float PROGRESS_MAX = 1000f;

    protected View view;
    protected PlaybackController playback;
    protected ApplicationConfig config;
    private SharedPreferencesHandler preferences;
    private MusicLibrary library;
    private final ProgressUpdater progressUpdater = new ProgressUpdater(this);

    private TextView songNameView;
    private TextView songDescView;
    private TextView songLocView;
    /** Not every page has a progress bar */
    @Nullable
    private CircularSeekBar progressBar;
    private ImageButton btnPause;
    private ImageButton shuffle;
    private ImageButton replay;
    private ImageButton favoriteButton;
    private boolean userSeeking;

    @LayoutRes
    protected abstract int getLayout();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        view = inflater.inflate(getLayout(), container, false);
        MusicApplication app = MusicApplication.get(requireContext());
        playback = app.getPlayback();
        config = app.getConfig();
        preferences = app.getPreferences();
        library = app.getLibrary();
        config.applyBackground(view);
        bindViews();
        return view;
    }

    @Override
    public void onStart() {
        super.onStart();
        playback.addListener(this);
        onSongChanged(playback.getCurrentSong());
        onPlayStateChanged(playback.isPlaying());
        onModesChanged(playback.isShuffle(), playback.getReplayMode());
    }

    @Override
    public void onStop() {
        playback.removeListener(this);
        progressUpdater.stop();
        super.onStop();
    }

    @Override
    public void onDestroyView() {
        view = null;
        super.onDestroyView();
    }

    private void bindViews() {
        songNameView = view.findViewById(R.id.song_information_name);
        songDescView = view.findViewById(R.id.song_information_author);
        songLocView = view.findViewById(R.id.song_information_location);
        progressBar = view.findViewById(R.id.progress_bar);
        btnPause = view.findViewById(R.id.BtnPause);
        shuffle = view.findViewById(R.id.detailed_shuffle);
        replay = view.findViewById(R.id.detailed_replay);
        favoriteButton = view.findViewById(R.id.detailed_add_to_favorites);
        ImageButton btnPrev = view.findViewById(R.id.BtnPrev);
        ImageButton btnNext = view.findViewById(R.id.BtnNext);
        ImageButton menuButton = view.findViewById(R.id.detailed_menu_button);

        int textColor = config.getTextColorInt();
        songNameView.setTextColor(textColor);
        songDescView.setTextColor(textColor);
        songLocView.setTextColor(textColor);
        songDescView.setCompoundDrawableTintList(ColorStateList.valueOf(textColor));
        songLocView.setCompoundDrawableTintList(ColorStateList.valueOf(textColor));

        btnNext.setOnClickListener(v -> playback.next());
        btnPrev.setOnClickListener(v -> playback.previous());
        btnPause.setOnClickListener(v -> playback.togglePlayPause());
        shuffle.setOnClickListener(v -> playback.setShuffle(!playback.isShuffle()));
        replay.setOnClickListener(v -> playback.setReplayMode(playback.getReplayMode().next()));
        favoriteButton.setOnClickListener(v -> {
            MusicItem song = playback.getCurrentSong();
            if (song == null) return;
            boolean favorite = !preferences.isFavorite(song);
            preferences.setFavorite(song, favorite);
            favoriteButton.setActivated(favorite);
        });
        menuButton.setOnClickListener(this::showMenu);

        if (progressBar != null) {
            progressBar.setMax(PROGRESS_MAX);
            progressBar.setOnSeekBarChangeListener(new CircularSeekBar.OnCircularSeekBarChangeListener() {
                @Override
                public void onProgressChanged(CircularSeekBar circularSeekBar, float progress, boolean fromUser) {
                }

                @Override
                public void onStopTrackingTouch(CircularSeekBar seekBar) {
                    userSeeking = false;
                    playback.seekTo((int) (playback.getDuration() * (seekBar.getProgress() / PROGRESS_MAX)));
                    updateProgress();
                }

                @Override
                public void onStartTrackingTouch(CircularSeekBar seekBar) {
                    userSeeking = true;
                }
            });
        }
    }

    @Override
    public void updateProgress() {
        if (progressBar == null || userSeeking) return;
        int duration = playback.getDuration();
        progressBar.setProgress(duration <= 0 ? 0f : PROGRESS_MAX * playback.getPosition() / duration);
    }

    @Override
    public void onSongChanged(MusicItem song) {
        if (view == null) return;
        if (song == null) {
            songNameView.setText("");
            songDescView.setText("");
            songLocView.setText("");
            favoriteButton.setActivated(false);
            return;
        }
        songNameView.setText(song.getTitle());
        songDescView.setText(song.getDesc());
        songLocView.setText(song.getLocationFolder());
        favoriteButton.setActivated(preferences.isFavorite(song));
        updateProgress();
    }

    @Override
    public void onPlayStateChanged(boolean playing) {
        if (view == null) return;
        btnPause.setBackgroundResource(playing ? R.drawable.ic_baseline_pause_24 : R.drawable.ic_baseline_play_arrow_24);
        if (playing) {
            progressUpdater.start();
        } else {
            progressUpdater.stop();
            updateProgress();
        }
    }

    @Override
    public void onModesChanged(boolean shuffleOn, ReplayValues replayMode) {
        if (view == null) return;
        shuffle.setActivated(shuffleOn);
        // replay_selector: activated = repeat all, selected = repeat one, neither = off
        replay.setActivated(replayMode == ReplayValues.ALL);
        replay.setSelected(replayMode == ReplayValues.ONE);
        int description;
        switch (replayMode) {
            case OFF: description = R.string.repeat_off; break;
            case ONE: description = R.string.repeat_one; break;
            default: description = R.string.repeat_all; break;
        }
        replay.setContentDescription(getString(description));
    }

    private void showMenu(View anchor) {
        MusicItem song = playback.getCurrentSong();
        if (song == null) return;
        PopupMenu popup = new PopupMenu(requireContext(), anchor);
        popup.inflate(R.menu.detailed_menu);
        popup.setOnMenuItemClickListener(item -> {
            int itemId = item.getItemId();
            if (itemId == R.id.addtoplaylist) {
                showPlaylistMenu(song, anchor);
            } else if (itemId == R.id.song_delete) {
                new ConfirmPopup(requireContext(), getString(R.string.delete), getString(R.string.delete_confirm_message), () -> {
                    // Skip the song first, while its position in the playing list is still known
                    playback.onSongDeleted(song);
                    if (!library.delete(song)) {
                        Toast.makeText(requireContext(), R.string.delete_failed, Toast.LENGTH_SHORT).show();
                    }
                }).show();
            }
            return true;
        });
        popup.show();
    }

    private void showPlaylistMenu(MusicItem song, View anchor) {
        List<String> playlists = preferences.getPlaylists();
        if (playlists.isEmpty()) {
            Toast.makeText(requireContext(), R.string.no_playlists, Toast.LENGTH_SHORT).show();
            return;
        }
        PopupMenu menu = new PopupMenu(requireContext(), anchor);
        for (int i = 0; i < playlists.size(); i++) {
            String playlist = playlists.get(i);
            MenuItem menuItem = menu.getMenu().add(Menu.NONE, i, i, playlist);
            menuItem.setCheckable(true);
            menuItem.setChecked(preferences.isInPlaylist(playlist, song));
        }
        menu.setOnMenuItemClickListener(item -> {
            preferences.setInPlaylist(playlists.get(item.getItemId()), song, !item.isChecked());
            return true;
        });
        menu.show();
    }
}
