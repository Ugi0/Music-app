package com.tsevaj.musicapp.fragments;

import android.graphics.Color;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.tsevaj.musicapp.R;
import com.tsevaj.musicapp.fragments.uielements.DetailedFragment;
import com.tsevaj.musicapp.utils.data.MusicItem;
import com.tsevaj.musicapp.utils.lyrics.LyricsParser;
import com.tsevaj.musicapp.utils.lyrics.LyricsParser.LyricLine;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Second page of the detailed view: synchronized lyrics read from
 * {@code Music/Musiclrc/<artist> - <title>.lrc}.
 */
public class DetailedLyricsFragment extends DetailedFragment {
    private static final String TAG = "DetailedLyricsFragment";
    private static final String LYRICS_FOLDER = Environment.DIRECTORY_MUSIC + "/Musiclrc";
    private static final int VISIBLE_LINES = 7;
    private static final int CURRENT_LINE_COLOR = Color.parseColor("#FF0000");
    private static final ExecutorService LOADER = Executors.newSingleThreadExecutor();

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private LinearLayout lyricsContainer;
    private TextView[] lineViews;
    private List<LyricLine> lyrics = Collections.emptyList();
    private MusicItem lyricsSong;
    private int loadGeneration;

    @Override
    protected int getLayout() {
        return R.layout.song_detailed_view_lyrics;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View root = super.onCreateView(inflater, container, savedInstanceState);
        lyricsContainer = root.findViewById(R.id.lyrics_container);
        lyricsSong = null;
        return root;
    }

    @Override
    public void onDestroyView() {
        loadGeneration++; // Ignore lyrics still loading
        lyricsContainer = null;
        lineViews = null;
        super.onDestroyView();
    }

    @Override
    public void onSongChanged(MusicItem song) {
        super.onSongChanged(song);
        if (view == null) return;
        if (song == null) {
            lyricsSong = null;
            lyrics = Collections.emptyList();
            showNoLyrics();
        } else if (!song.equals(lyricsSong)) {
            loadLyrics(song);
        }
    }

    @Override
    public void updateProgress() {
        super.updateProgress();
        updateLyrics();
    }

    private void loadLyrics(MusicItem song) {
        lyricsSong = song;
        lyrics = Collections.emptyList();
        lyricsContainer.removeAllViews();
        lineViews = null;
        int generation = ++loadGeneration;
        LOADER.execute(() -> {
            List<LyricLine> loaded = readLyrics(song);
            mainHandler.post(() -> {
                if (generation != loadGeneration || view == null) return;
                lyrics = loaded;
                if (loaded.isEmpty()) {
                    showNoLyrics();
                } else {
                    showLyricLines();
                    updateLyrics();
                }
            });
        });
    }

    /** Runs on a background thread */
    private static List<LyricLine> readLyrics(MusicItem song) {
        File dir = Environment.getExternalStoragePublicDirectory(LYRICS_FOLDER);
        String fileName = String.format("%s - %s.lrc", song.getArtist(), song.getTitle());
        File file = new File(dir, fileName);
        if (!file.isFile()) {
            file = null;
            File[] files = dir.listFiles();
            if (files != null) {
                for (File candidate : files) {
                    if (candidate.getName().contains(fileName)) {
                        file = candidate;
                        break;
                    }
                }
            }
        }
        if (file == null) return Collections.emptyList();
        try {
            return LyricsParser.parse(Files.readAllLines(file.toPath(), StandardCharsets.UTF_8));
        } catch (IOException | RuntimeException e) {
            Log.w(TAG, "Could not read lyrics " + file, e);
            return Collections.emptyList();
        }
    }

    private TextView createLine() {
        TextView textView = new TextView(requireContext());
        textView.setGravity(Gravity.CENTER);
        textView.setMaxLines(2);
        textView.setTextSize(23);
        textView.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        return textView;
    }

    private void showNoLyrics() {
        if (lyricsContainer == null) return;
        lyricsContainer.removeAllViews();
        lineViews = null;
        TextView textView = createLine();
        textView.setText(R.string.no_lyrics_found);
        textView.setTextColor(config.getTextColorInt());
        lyricsContainer.addView(textView);
    }

    private void showLyricLines() {
        if (lyricsContainer == null) return;
        lyricsContainer.removeAllViews();
        lineViews = new TextView[VISIBLE_LINES];
        for (int i = 0; i < VISIBLE_LINES; i++) {
            lineViews[i] = createLine();
            lyricsContainer.addView(lineViews[i]);
        }
    }

    private void updateLyrics() {
        if (lineViews == null || lyrics.isEmpty()) return;
        LyricsParser.Window window = LyricsParser.window(lyrics, playback.getPosition(), VISIBLE_LINES);
        int textColor = config.getTextColorInt();
        for (int i = 0; i < lineViews.length; i++) {
            lineViews[i].setText(i < window.lines.size() ? window.lines.get(i).text : "");
            lineViews[i].setTextColor(i == window.currentIndex ? CURRENT_LINE_COLOR : textColor);
        }
    }
}
