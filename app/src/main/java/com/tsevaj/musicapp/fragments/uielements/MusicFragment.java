package com.tsevaj.musicapp.fragments.uielements;

import android.view.LayoutInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.LayoutRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.ActionBar;
import androidx.appcompat.app.ActionBarDrawerToggle;
import androidx.appcompat.widget.Toolbar;
import androidx.core.view.GravityCompat;
import androidx.drawerlayout.widget.DrawerLayout;
import androidx.fragment.app.Fragment;

import com.google.android.material.navigation.NavigationView;
import com.tsevaj.musicapp.MainActivity;
import com.tsevaj.musicapp.MusicApplication;
import com.tsevaj.musicapp.R;
import com.tsevaj.musicapp.fragments.LibraryFragment;
import com.tsevaj.musicapp.fragments.PlaylistsFragment;
import com.tsevaj.musicapp.fragments.SettingsFragment;
import com.tsevaj.musicapp.services.playback.PlaybackController;
import com.tsevaj.musicapp.utils.data.SortValue;
import com.tsevaj.musicapp.utils.enums.MusicListType;

/**
 * Base for the app's screens: provides the toolbar with the navigation drawer, and the bottom
 * control bar if the content layout contains one ({@code R.id.music_bar}).
 */
public abstract class MusicFragment extends Fragment implements NavigationView.OnNavigationItemSelectedListener {

    protected MainActivity main;
    /** The screen specific content view */
    protected View view;
    protected ViewGroup contentContainer;
    protected VisibleMenuBarImpl menuBar;

    private DrawerLayout drawer;

    /**
     * Inflates the shared frame (toolbar and drawer) and the given content layout into it.
     *
     * @return the root view to return from onCreateView
     */
    protected View createFrame(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @LayoutRes int contentLayout) {
        View parentView = inflater.inflate(R.layout.music_fragment, container, false);
        main = (MainActivity) requireActivity();
        contentContainer = parentView.findViewById(R.id.content_container);
        view = inflater.inflate(contentLayout, contentContainer, false);
        contentContainer.addView(view);
        setDrawer(parentView);

        View bar = view.findViewById(R.id.music_bar);
        if (bar != null) {
            menuBar = new VisibleMenuBarImpl(bar, main);
        }
        return parentView;
    }

    /** Screens that are not top level show a back arrow instead of the drawer */
    protected boolean isTopLevel() {
        return true;
    }

    protected PlaybackController getPlayback() {
        return MusicApplication.get(requireContext()).getPlayback();
    }

    protected MusicApplication getApp() {
        return MusicApplication.get(requireContext());
    }

    @Override
    public void onStart() {
        super.onStart();
        if (menuBar != null) menuBar.start();
    }

    @Override
    public void onResume() {
        super.onResume();
        // Search and sort are only shown on song lists
        main.invalidateOptionsMenu();
    }

    @Override
    public void onStop() {
        if (menuBar != null) menuBar.stop();
        super.onStop();
    }

    @Override
    public void onDestroyView() {
        menuBar = null;
        drawer = null;
        super.onDestroyView();
    }

    /** @return true if the drawer was open and got closed */
    public boolean closeDrawerIfOpen() {
        if (drawer != null && drawer.isDrawerOpen(GravityCompat.START)) {
            drawer.closeDrawer(GravityCompat.START);
            return true;
        }
        return false;
    }

    @Override
    public boolean onNavigationItemSelected(@NonNull MenuItem item) {
        int itemId = item.getItemId();
        if (itemId == R.id.menu_library) {
            main.navigateTo(LibraryFragment.newInstance(new SortValue(MusicListType.ALL)));
        } else if (itemId == R.id.menu_favorites) {
            main.navigateTo(LibraryFragment.newInstance(new SortValue(MusicListType.FAVORITES)));
        } else if (itemId == R.id.menu_settings) {
            main.navigateTo(new SettingsFragment());
        } else if (itemId == R.id.menu_playlists) {
            main.navigateTo(new PlaylistsFragment());
        }
        if (drawer != null) drawer.closeDrawer(GravityCompat.START);
        return true;
    }

    private void setDrawer(View parentView) {
        Toolbar toolbar = parentView.findViewById(R.id.toolbar);
        main.setSupportActionBar(toolbar);
        main.setTitle("");

        drawer = parentView.findViewById(R.id.drawer_layout);
        NavigationView navigationView = parentView.findViewById(R.id.nav_view);
        navigationView.setNavigationItemSelectedListener(this);

        ActionBarDrawerToggle toggle = new ActionBarDrawerToggle(main, drawer, toolbar,
                R.string.navigation_drawer_open, R.string.navigation_drawer_close);
        drawer.addDrawerListener(toggle);

        ActionBar actionBar = main.getSupportActionBar();
        if (isTopLevel()) {
            toggle.setDrawerIndicatorEnabled(true);
            if (actionBar != null) actionBar.setDisplayHomeAsUpEnabled(false);
            drawer.setDrawerLockMode(DrawerLayout.LOCK_MODE_UNLOCKED);
        } else {
            toggle.setDrawerIndicatorEnabled(false);
            if (actionBar != null) actionBar.setDisplayHomeAsUpEnabled(true);
            toggle.setToolbarNavigationClickListener(v -> main.getOnBackPressedDispatcher().onBackPressed());
            drawer.setDrawerLockMode(DrawerLayout.LOCK_MODE_LOCKED_CLOSED);
        }
        toggle.syncState();
    }
}
