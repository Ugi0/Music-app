package com.tsevaj.musicapp;

import android.Manifest;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.PopupMenu;
import android.widget.SearchView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;

import com.tsevaj.musicapp.fragments.LibraryFragment;
import com.tsevaj.musicapp.fragments.PagerFragment;
import com.tsevaj.musicapp.fragments.uielements.MusicFragment;
import com.tsevaj.musicapp.fragments.uielements.RefreshableFragment;
import com.tsevaj.musicapp.utils.SharedPreferencesHandler;
import com.tsevaj.musicapp.utils.data.SortValue;
import com.tsevaj.musicapp.utils.enums.MusicListType;
import com.tsevaj.musicapp.utils.enums.SortOption;
import com.tsevaj.musicapp.utils.files.MusicLibrary;

/**
 * Hosts the screens. Playback does not depend on this activity: it lives in
 * {@link com.tsevaj.musicapp.services.playback.PlaybackManager}, so the activity can be recreated
 * or closed at any time.
 */
public class MainActivity extends AppCompatActivity {
    private static final long SEARCH_DELAY_MS = 300;

    private MusicApplication app;
    private final Handler searchHandler = new Handler(Looper.getMainLooper());
    private boolean askedForStoragePermission;
    private boolean askedForNotificationPermission;

    private final ActivityResultLauncher<String> permissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> onPermissionsMaybeChanged());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        app = MusicApplication.get(this);

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                Fragment current = getCurrentFragment();
                if (current instanceof MusicFragment && ((MusicFragment) current).closeDrawerIfOpen()) return;
                // Let the fragment manager / activity handle it
                setEnabled(false);
                getOnBackPressedDispatcher().onBackPressed();
                setEnabled(true);
            }
        });

        if (savedInstanceState == null) {
            getSupportFragmentManager().beginTransaction()
                    .replace(R.id.fragment_container, LibraryFragment.newInstance(new SortValue(MusicListType.ALL)))
                    .commit();
        }
        if (MusicLibrary.hasStoragePermission(this)) {
            loadLibrary();
        }
    }

    @Override
    protected void onDestroy() {
        searchHandler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!MusicLibrary.hasStoragePermission(this)) {
            requestStoragePermission();
        } else {
            onPermissionsMaybeChanged();
        }
    }

    @Override
    protected void onStop() {
        // The process may be killed while in the background
        app.getPlayback().saveState();
        super.onStop();
    }

    private void onPermissionsMaybeChanged() {
        if (MusicLibrary.hasStoragePermission(this) && !app.getLibrary().isLoaded()) {
            loadLibrary();
        }
        requestNotificationPermission();
    }

    private void loadLibrary() {
        app.getLibrary().ensureLoaded();
        // Resume the song that was playing when the app was last closed (or killed in the background).
        // Does nothing if a song is already loaded.
        if (app.getPreferences().isSaveState()) {
            app.getPlayback().restoreSavedState(false);
        }
    }

    private void requestStoragePermission() {
        if (askedForStoragePermission) return;
        askedForStoragePermission = true;
        Toast.makeText(this, R.string.storage_permission_needed, Toast.LENGTH_LONG).show();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Intent intent = new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                    Uri.fromParts("package", getPackageName(), null));
            try {
                startActivity(intent);
            } catch (ActivityNotFoundException e) {
                try {
                    startActivity(new Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION));
                } catch (ActivityNotFoundException e2) {
                    // Some devices have no such settings screen; the user has to allow it manually
                }
            }
        } else {
            permissionLauncher.launch(Manifest.permission.READ_EXTERNAL_STORAGE);
        }
    }

    private void requestNotificationPermission() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU || askedForNotificationPermission) return;
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            askedForNotificationPermission = true;
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS);
        }
    }

    // ---- Navigation ----

    private Fragment getCurrentFragment() {
        return getSupportFragmentManager().findFragmentById(R.id.fragment_container);
    }

    /** Opens a top level screen from the drawer. Back returns to the library. */
    public void navigateTo(Fragment fragment) {
        FragmentManager manager = getSupportFragmentManager();
        if (manager.isStateSaved()) return;
        manager.popBackStackImmediate(null, FragmentManager.POP_BACK_STACK_INCLUSIVE);
        boolean isRoot = fragment instanceof LibraryFragment && ((LibraryFragment) fragment).isWholeLibrary();
        if (isRoot && getCurrentFragment() instanceof LibraryFragment
                && ((LibraryFragment) getCurrentFragment()).isWholeLibrary()) {
            return; // Already there
        }
        androidx.fragment.app.FragmentTransaction transaction = manager.beginTransaction()
                .replace(R.id.fragment_container, fragment);
        if (!isRoot) transaction.addToBackStack(null);
        transaction.commit();
    }

    /** Opens a screen on top of the current one */
    public void openFragment(Fragment fragment) {
        FragmentManager manager = getSupportFragmentManager();
        if (manager.isStateSaved()) return;
        manager.beginTransaction()
                .replace(R.id.fragment_container, fragment)
                .addToBackStack(null)
                .commit();
    }

    public void openSongDetails() {
        if (app.getPlayback().getCurrentSong() == null || getCurrentFragment() instanceof PagerFragment) return;
        openFragment(new PagerFragment());
    }

    // ---- Search and sort ----

    @Override
    public boolean onCreateOptionsMenu(@NonNull Menu menu) {
        getMenuInflater().inflate(R.menu.options_menu, menu);
        // A rebuilt menu has an empty search box, so clear any search to match
        searchHandler.removeCallbacksAndMessages(null);
        applySearch("");
        boolean songList = getCurrentFragment() instanceof RefreshableFragment;
        menu.findItem(R.id.action_sort).setVisible(songList);
        MenuItem searchItem = menu.findItem(R.id.action_search);
        searchItem.setVisible(songList);

        SearchView searchView = (SearchView) searchItem.getActionView();
        if (searchView != null) {
            searchView.setOnQueryTextListener(new SearchView.OnQueryTextListener() {
                @Override
                public boolean onQueryTextSubmit(String query) {
                    searchView.clearFocus();
                    return true;
                }

                @Override
                public boolean onQueryTextChange(String query) {
                    searchHandler.removeCallbacksAndMessages(null);
                    searchHandler.postDelayed(() -> applySearch(query), SEARCH_DELAY_MS);
                    return true;
                }
            });
        }
        searchItem.setOnActionExpandListener(new MenuItem.OnActionExpandListener() {
            @Override
            public boolean onMenuItemActionExpand(@NonNull MenuItem item) {
                if (searchView != null) searchView.setIconified(false);
                return true;
            }

            @Override
            public boolean onMenuItemActionCollapse(@NonNull MenuItem item) {
                // Closing the search clears it
                searchHandler.removeCallbacksAndMessages(null);
                applySearch("");
                return true;
            }
        });
        return true;
    }

    private void applySearch(String query) {
        Fragment current = getCurrentFragment();
        if (current instanceof RefreshableFragment) {
            ((RefreshableFragment) current).setNameFilter(query);
        }
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        if (item.getItemId() == R.id.action_sort) {
            View anchor = findViewById(R.id.action_sort);
            showSortPopup(anchor != null ? anchor : findViewById(R.id.toolbar));
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private void showSortPopup(View anchor) {
        SharedPreferencesHandler preferences = app.getPreferences();
        PopupMenu popup = new PopupMenu(this, anchor);
        popup.inflate(R.menu.sort_menu);
        popup.getMenu().findItem(R.id.sort_reverse).setChecked(preferences.isSortReversed());
        popup.setOnMenuItemClickListener(item -> {
            int id = item.getItemId();
            if (id == R.id.sort_date) {
                preferences.setSortOption(SortOption.DATE);
            } else if (id == R.id.sort_length) {
                preferences.setSortOption(SortOption.LENGTH);
            } else if (id == R.id.sort_title) {
                preferences.setSortOption(SortOption.TITLE);
            } else if (id == R.id.sort_random) {
                preferences.setSortOption(SortOption.RANDOM);
            } else if (id == R.id.sort_reverse) {
                preferences.setSortReversed(!preferences.isSortReversed());
            }
            Fragment current = getCurrentFragment();
            if (current instanceof RefreshableFragment) {
                ((RefreshableFragment) current).onSortChanged();
            }
            return true;
        });
        popup.show();
    }
}
