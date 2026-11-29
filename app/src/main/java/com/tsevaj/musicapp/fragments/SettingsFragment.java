package com.tsevaj.musicapp.fragments;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.NumberPicker;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.tsevaj.musicapp.R;
import com.tsevaj.musicapp.fragments.uielements.MusicFragment;
import com.tsevaj.musicapp.utils.ApplicationConfig;
import com.tsevaj.musicapp.utils.SharedPreferencesHandler;

import java.util.Locale;

import top.defaults.colorpicker.ColorWheelView;

public class SettingsFragment extends MusicFragment {
    private ApplicationConfig config;
    private SharedPreferencesHandler preferences;

    private ColorWheelView colorWheel;
    private EditText colorWheelText;
    private EditText songsFolder;
    private NumberPicker songLengthMin;
    private NumberPicker songLengthSec;
    private CheckBox saveStateButton;
    private CheckBox darkModeButton;
    private TextView[] labels;

    private final ActivityResultLauncher<Intent> backgroundPicker = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                Intent data = result.getData();
                if (result.getResultCode() != Activity.RESULT_OK || data == null || data.getData() == null) return;
                Uri uri = data.getData();
                if (config.setBackground(uri)) {
                    if (view != null) config.applyBackground(view);
                } else {
                    Toast.makeText(requireContext(), R.string.background_failed, Toast.LENGTH_SHORT).show();
                }
            });

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View root = createFrame(inflater, container, R.layout.settings_fragment);
        config = getApp().getConfig();
        preferences = getApp().getPreferences();
        config.applyBackground(view);
        doLayout();
        return root;
    }

    private void doLayout() {
        colorWheel = view.findViewById(R.id.color_wheel);
        colorWheelText = view.findViewById(R.id.settings_color_text);
        songsFolder = view.findViewById(R.id.settings_songs_folder_text);
        songLengthMin = view.findViewById(R.id.numpicker_minutes);
        songLengthSec = view.findViewById(R.id.numpicker_seconds);
        saveStateButton = view.findViewById(R.id.save_state_button);
        darkModeButton = view.findViewById(R.id.dark_mode_button);
        labels = new TextView[]{
                view.findViewById(R.id.Theme_text),
                view.findViewById(R.id.min_length_text),
                view.findViewById(R.id.folder_text),
                view.findViewById(R.id.background_text),
                view.findViewById(R.id.state_text),
                view.findViewById(R.id.dark_mode_text),
        };

        saveStateButton.setChecked(preferences.isSaveState());
        saveStateButton.setOnCheckedChangeListener((button, checked) -> preferences.setSaveState(checked));

        darkModeButton.setChecked(config.isDarkMode());
        // Changing the mode recreates the activity
        darkModeButton.setOnCheckedChangeListener((button, checked) -> config.setDarkMode(checked));

        String textColor = config.getTextColor();
        setTextColors(textColor);
        colorWheel.setColor(Color.parseColor(textColor), false);
        colorWheelText.setText(textColor);
        colorWheel.subscribe((color, fromUser, shouldPropagate) -> {
            if (fromUser) {
                String hex = String.format(Locale.US, "#%06X", (0xFFFFFF & color));
                colorWheelText.setText(hex); // Saved by the text watcher below
            }
        });
        colorWheelText.addTextChangedListener(new SimpleTextWatcher() {
            @Override
            public void afterTextChanged(Editable editable) {
                String color = editable.toString();
                if (!ApplicationConfig.isValidColor(color)) return;
                config.setTextColor(color);
                colorWheel.setColor(Color.parseColor(color), false);
                setTextColors(color);
            }
        });

        int minLength = preferences.getMinLengthSeconds();
        songLengthMin.setMinValue(0);
        songLengthMin.setMaxValue(60);
        songLengthSec.setMinValue(0);
        songLengthSec.setMaxValue(59);
        songLengthMin.setValue(Math.min(60, minLength / 60));
        songLengthSec.setValue(minLength % 60);
        NumberPicker.OnValueChangeListener lengthListener = (picker, oldValue, newValue) ->
                preferences.setMinLengthSeconds(songLengthMin.getValue() * 60 + songLengthSec.getValue());
        songLengthMin.setOnValueChangedListener(lengthListener);
        songLengthSec.setOnValueChangedListener(lengthListener);

        songsFolder.setText(preferences.getSongFolder());
        songsFolder.addTextChangedListener(new SimpleTextWatcher() {
            @Override
            public void afterTextChanged(Editable editable) {
                preferences.setSongFolder(editable.toString());
            }
        });

        view.findViewById(R.id.settings_background).setOnClickListener(v -> showFileChooser());
    }

    private void setTextColors(String color) {
        int textColor = Color.parseColor(color);
        for (TextView label : labels) {
            label.setTextColor(textColor);
        }
        colorWheelText.setTextColor(textColor);
        songsFolder.setTextColor(textColor);
        saveStateButton.setTextColor(textColor);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            songLengthSec.setTextColor(textColor);
            songLengthMin.setTextColor(textColor);
        }
    }

    private void showFileChooser() {
        Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
        intent.setType("image/*");
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        try {
            backgroundPicker.launch(Intent.createChooser(intent, getString(R.string.set_background)));
        } catch (ActivityNotFoundException ex) {
            Toast.makeText(requireContext(), R.string.install_file_manager, Toast.LENGTH_SHORT).show();
        }
    }

    private abstract static class SimpleTextWatcher implements TextWatcher {
        @Override
        public void beforeTextChanged(CharSequence s, int start, int count, int after) {
        }

        @Override
        public void onTextChanged(CharSequence s, int start, int before, int count) {
        }
    }
}
