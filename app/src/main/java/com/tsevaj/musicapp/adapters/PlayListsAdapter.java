package com.tsevaj.musicapp.adapters;

import android.annotation.SuppressLint;
import android.app.AlertDialog;
import android.text.InputType;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.PopupMenu;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.textfield.TextInputLayout;
import com.tsevaj.musicapp.MainActivity;
import com.tsevaj.musicapp.MusicApplication;
import com.tsevaj.musicapp.R;
import com.tsevaj.musicapp.fragments.LibraryFragment;
import com.tsevaj.musicapp.fragments.uielements.ConfirmPopup;
import com.tsevaj.musicapp.utils.PlaylistItem;
import com.tsevaj.musicapp.utils.SharedPreferencesHandler;
import com.tsevaj.musicapp.utils.data.SortValue;
import com.tsevaj.musicapp.utils.enums.MusicListType;

import java.util.ArrayList;
import java.util.List;

/**
 * The first row creates a new playlist, the rest are the saved playlists.
 */
public class PlayListsAdapter extends RecyclerView.Adapter<PlayListsAdapter.ViewHolder> {
    private static final int VIEW_TYPE_CREATE = 0;
    private static final int VIEW_TYPE_ITEM = 1;

    private final MainActivity main;
    private final SharedPreferencesHandler preferences;
    private final List<PlaylistItem> list = new ArrayList<>();

    public PlayListsAdapter(MainActivity main) {
        this.main = main;
        this.preferences = MusicApplication.get(main).getPreferences();
        reload();
    }

    @SuppressLint("NotifyDataSetChanged")
    public void reload() {
        list.clear();
        list.add(new PlaylistItem());
        for (String playlist : preferences.getPlaylists()) {
            list.add(new PlaylistItem(playlist));
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        int layout = viewType == VIEW_TYPE_ITEM ? R.layout.playlists_item : R.layout.playlist_defaultitem;
        View v = LayoutInflater.from(parent.getContext()).inflate(layout, parent, false);
        return new ViewHolder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        PlaylistItem item = list.get(position);
        if (item.isCreateItem()) {
            holder.itemView.setOnClickListener(view -> showCreateDialog());
            return;
        }
        String name = item.getTitle();
        holder.textViewHead.setText(name);
        holder.buttonViewOption.setOnClickListener(view -> {
            PopupMenu popupMenu = new PopupMenu(main, holder.buttonViewOption);
            popupMenu.inflate(R.menu.playlists_menu);
            popupMenu.setOnMenuItemClickListener(menuItem -> {
                if (menuItem.getItemId() == R.id.song_delete) {
                    new ConfirmPopup(main, main.getString(R.string.delete),
                            main.getString(R.string.delete_playlist_message, name), () -> {
                        preferences.removePlaylist(name);
                        reload();
                    }).show();
                }
                return true;
            });
            popupMenu.show();
        });
        holder.itemView.setOnClickListener(view ->
                main.openFragment(LibraryFragment.newInstance(new SortValue(MusicListType.PLAYLIST, name))));
    }

    private void showCreateDialog() {
        TextInputLayout textInputLayout = new TextInputLayout(main);
        textInputLayout.setPadding(10, 0, 10, 0);
        textInputLayout.setBoxStrokeWidth(0);
        textInputLayout.setBoxStrokeWidthFocused(0);
        EditText input = new EditText(main);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        input.setHint(R.string.playlist_name);
        textInputLayout.addView(input);

        AlertDialog dialog = new AlertDialog.Builder(main)
                .setTitle(R.string.create_playlist)
                .setView(textInputLayout)
                .setPositiveButton(R.string.create, (d, which) -> {
                    String name = input.getText().toString().trim();
                    if (name.isEmpty()) return;
                    if (preferences.addPlaylist(name)) {
                        reload();
                    } else {
                        Toast.makeText(main, R.string.playlist_exists, Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton(R.string.cancel, null)
                .create();
        // Show the keyboard right away
        if (dialog.getWindow() != null) {
            dialog.getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE);
        }
        dialog.show();
        input.requestFocus();
    }

    @Override
    public int getItemCount() {
        return list.size();
    }

    @Override
    public int getItemViewType(int position) {
        return list.get(position).isCreateItem() ? VIEW_TYPE_CREATE : VIEW_TYPE_ITEM;
    }

    public static class ViewHolder extends RecyclerView.ViewHolder {
        final TextView textViewHead;
        final TextView buttonViewOption;

        public ViewHolder(View itemView) {
            super(itemView);
            textViewHead = itemView.findViewById(R.id.textViewHead);
            buttonViewOption = itemView.findViewById(R.id.textViewOptions);
        }
    }
}
