package com.tsevaj.musicapp.adapters;

import android.annotation.SuppressLint;
import android.app.AlertDialog;
import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.PopupMenu;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.tsevaj.musicapp.MainActivity;
import com.tsevaj.musicapp.MusicApplication;
import com.tsevaj.musicapp.R;
import com.tsevaj.musicapp.fragments.uielements.ConfirmPopup;
import com.tsevaj.musicapp.fragments.uielements.RefreshableFragment;
import com.tsevaj.musicapp.services.playback.PlaybackController;
import com.tsevaj.musicapp.utils.ApplicationConfig;
import com.tsevaj.musicapp.utils.SharedPreferencesHandler;
import com.tsevaj.musicapp.utils.data.MusicItem;
import com.tsevaj.musicapp.utils.data.SortValue;
import com.tsevaj.musicapp.utils.enums.MusicListType;
import com.tsevaj.musicapp.utils.files.MusicLibrary;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class CustomAdapter extends RecyclerView.Adapter<CustomAdapter.ViewHolder> {
    /** Color of the playing song when following songs are chosen from the whole library */
    private static final int WHOLE_LIST_COLOR = Color.parseColor("#2A0B35");
    /** Color of the playing song when following songs are chosen from the visible list */
    private static final int VISIBLE_LIST_COLOR = Color.parseColor("#DC143C");

    private final MainActivity main;
    private final RefreshableFragment fragment;
    private final PlaybackController playback;
    private final SharedPreferencesHandler preferences;
    private final ApplicationConfig config;
    private final MusicLibrary library;
    private List<MusicItem> songs = new ArrayList<>();

    public CustomAdapter(MainActivity main, RefreshableFragment fragment) {
        this.main = main;
        this.fragment = fragment;
        MusicApplication app = MusicApplication.get(main);
        this.playback = app.getPlayback();
        this.preferences = app.getPreferences();
        this.config = app.getConfig();
        this.library = app.getLibrary();
    }

    @SuppressLint("NotifyDataSetChanged")
    public void setSongs(List<MusicItem> songs) {
        this.songs = new ArrayList<>(songs);
        notifyDataSetChanged();
    }

    public List<MusicItem> getSongs() {
        return Collections.unmodifiableList(songs);
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.songlist_item, parent, false);
        return new ViewHolder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        MusicItem song = songs.get(position);
        holder.textViewHead.setText(song.getTitle());
        holder.textViewDesc.setText(song.getDesc());
        if (song.equals(playback.getCurrentSong())) {
            holder.setColor(playback.isUsingWholeList() ? WHOLE_LIST_COLOR : VISIBLE_LIST_COLOR);
        } else {
            holder.setColor(config.getTextColorInt());
        }

        holder.itemView.setOnClickListener(v -> {
            if (song.equals(playback.getCurrentSong())) {
                // Clicking the playing song switches between choosing the next songs from this list or the whole library
                playback.setUseWholeList(!playback.isUsingWholeList());
                int adapterPosition = holder.getBindingAdapterPosition();
                if (adapterPosition != RecyclerView.NO_POSITION) notifyItemChanged(adapterPosition);
            } else {
                playback.play(song, songs);
            }
        });
        holder.buttonViewOption.setOnClickListener(v -> showOptions(song, holder.buttonViewOption));
    }

    private void showOptions(MusicItem song, View anchor) {
        SortValue listType = fragment.getListType();
        boolean inPlaylistView = listType.getSortOption() == MusicListType.PLAYLIST;
        boolean favorite = preferences.isFavorite(song);

        PopupMenu popup = new PopupMenu(main, anchor);
        popup.inflate(R.menu.popup_menu);
        Menu menu = popup.getMenu();
        if (favorite) menu.findItem(R.id.addtofavorites).setTitle(R.string.remove_from_favorites);
        if (inPlaylistView) menu.findItem(R.id.addtoplaylist).setTitle(R.string.remove_from_playlist);

        popup.setOnMenuItemClickListener(item -> {
            int itemId = item.getItemId();
            if (itemId == R.id.addtofavorites) {
                preferences.setFavorite(song, !favorite);
                if (favorite && listType.getSortOption() == MusicListType.FAVORITES) {
                    removeSong(song);
                }
            } else if (itemId == R.id.addtoqueue) {
                playback.addToQueue(song);
                Toast.makeText(main, R.string.added_to_queue, Toast.LENGTH_SHORT).show();
            } else if (itemId == R.id.addtoplaylist) {
                if (inPlaylistView) {
                    preferences.setInPlaylist(listType.getData(), song, false);
                    removeSong(song);
                } else {
                    showPlaylistMenu(song, anchor);
                }
            } else if (itemId == R.id.song_delete) {
                new ConfirmPopup(main, main.getString(R.string.delete), main.getString(R.string.delete_confirm_message),
                        () -> deleteSong(song)).show();
            } else if (itemId == R.id.song_properties) {
                showProperties(song);
            }
            return true;
        });
        popup.show();
    }

    /** Lists the playlists with a check mark on the ones the song is in; tapping toggles membership */
    private void showPlaylistMenu(MusicItem song, View anchor) {
        List<String> playlists = preferences.getPlaylists();
        if (playlists.isEmpty()) {
            Toast.makeText(main, R.string.no_playlists, Toast.LENGTH_SHORT).show();
            return;
        }
        PopupMenu menu = new PopupMenu(main, anchor);
        for (int i = 0; i < playlists.size(); i++) {
            String playlist = playlists.get(i);
            MenuItem menuItem = menu.getMenu().add(Menu.NONE, i, i, playlist);
            menuItem.setCheckable(true);
            menuItem.setChecked(preferences.isInPlaylist(playlist, song));
        }
        menu.setOnMenuItemClickListener(item -> {
            String playlist = playlists.get(item.getItemId());
            preferences.setInPlaylist(playlist, song, !item.isChecked());
            return true;
        });
        menu.show();
    }

    private void deleteSong(MusicItem song) {
        // Skip the song first, while its position in the playing list is still known
        playback.onSongDeleted(song);
        if (!library.delete(song)) {
            Toast.makeText(main, R.string.delete_failed, Toast.LENGTH_SHORT).show();
            return;
        }
        removeSong(song);
    }

    private void removeSong(MusicItem song) {
        int index = songs.indexOf(song);
        if (index >= 0) {
            songs.remove(index);
            notifyItemRemoved(index);
        }
    }

    private void showProperties(MusicItem song) {
        new AlertDialog.Builder(main)
                .setTitle(R.string.song_properties)
                .setMessage(main.getString(R.string.song_properties_message,
                        song.getTitle(), song.getArtist(), MusicItem.formatTime(song.getDuration()),
                        song.getLocation(), song.getCurrentSize(), song.getType(), song.getDateModifiedString()))
                .setNegativeButton(R.string.back, null)
                .show();
    }

    @Override
    public int getItemCount() {
        return songs.size();
    }

    public static class ViewHolder extends RecyclerView.ViewHolder {
        private final TextView textViewHead;
        private final TextView textViewDesc;
        private final TextView buttonViewOption;

        public ViewHolder(View itemView) {
            super(itemView);
            textViewHead = itemView.findViewById(R.id.textViewHead);
            textViewDesc = itemView.findViewById(R.id.textViewDesc);
            buttonViewOption = itemView.findViewById(R.id.textViewOptions);
        }

        public void setColor(int color) {
            textViewHead.setTextColor(color);
            textViewDesc.setTextColor(color);
        }
    }
}
