package com.tsevaj.musicapp.utils;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.util.DisplayMetrics;
import android.util.Log;
import android.view.View;

import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.content.res.ResourcesCompat;

import com.tsevaj.musicapp.R;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

/**
 * Appearance settings. Values are stored in shared preferences right away, so nothing needs to be
 * saved separately.
 */
public class ApplicationConfig {
    private static final String TAG = "ApplicationConfig";
    private static final String KEY_TEXT_COLOR = "THEME_COLOR";
    private static final String KEY_DARK_MODE = "DARK_MODE";
    private static final String DEFAULT_TEXT_COLOR = "#AE27FF";
    private static final String BACKGROUND_FILE_NAME = "background";

    private final Context context;
    private final SharedPreferences preferences;
    private Bitmap cachedBackground;

    public ApplicationConfig(Context context, SharedPreferencesHandler handler) {
        this.context = context.getApplicationContext();
        this.preferences = handler.getPreferences();
    }

    // ---- Text color ----

    public String getTextColor() {
        String color = preferences.getString(KEY_TEXT_COLOR, DEFAULT_TEXT_COLOR);
        return isValidColor(color) ? color : DEFAULT_TEXT_COLOR;
    }

    public int getTextColorInt() {
        return Color.parseColor(getTextColor());
    }

    public void setTextColor(String color) {
        if (isValidColor(color)) {
            preferences.edit().putString(KEY_TEXT_COLOR, color).apply();
        }
    }

    public static boolean isValidColor(String color) {
        // Color.parseColor throws StringIndexOutOfBoundsException (not IllegalArgumentException)
        // for an empty string, e.g. when the user clears the color text box
        if (color == null || color.isEmpty()) return false;
        try {
            Color.parseColor(color);
            return true;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    // ---- Dark mode ----

    public boolean isDarkMode() {
        return preferences.getBoolean(KEY_DARK_MODE, false);
    }

    public void setDarkMode(boolean darkMode) {
        preferences.edit().putBoolean(KEY_DARK_MODE, darkMode).apply();
        applyDarkMode();
    }

    /** Dark mode forces the night theme, otherwise the system setting is followed */
    public void applyDarkMode() {
        AppCompatDelegate.setDefaultNightMode(isDarkMode()
                ? AppCompatDelegate.MODE_NIGHT_YES
                : AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM);
    }

    // ---- Background ----

    private File getBackgroundFile() {
        File dir = context.getExternalFilesDir(null);
        if (dir == null) dir = context.getFilesDir();
        return new File(dir, BACKGROUND_FILE_NAME);
    }

    /** Sets the user chosen background, or the default one, to the view */
    public void applyBackground(View view) {
        Drawable drawable = null;
        Bitmap bitmap = getBackgroundBitmap();
        if (bitmap != null) {
            drawable = new BitmapDrawable(view.getResources(), bitmap);
        }
        if (drawable == null) {
            drawable = ResourcesCompat.getDrawable(view.getResources(), R.drawable.background, null);
        }
        view.setBackground(drawable);
    }

    private synchronized Bitmap getBackgroundBitmap() {
        if (cachedBackground != null) return cachedBackground;
        File file = getBackgroundFile();
        if (!file.exists()) return null;
        // Downsample to roughly screen size, a full resolution photo could run out of memory
        DisplayMetrics metrics = context.getResources().getDisplayMetrics();
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(file.getPath(), bounds);
        int sample = 1;
        while (bounds.outWidth / (sample * 2) >= metrics.widthPixels
                && bounds.outHeight / (sample * 2) >= metrics.heightPixels) {
            sample *= 2;
        }
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inSampleSize = sample;
        cachedBackground = BitmapFactory.decodeFile(file.getPath(), options);
        return cachedBackground;
    }

    /**
     * Copies the chosen image to app storage.
     *
     * @return true on success
     */
    public boolean setBackground(Uri uri) {
        File target = getBackgroundFile();
        try (InputStream in = context.getContentResolver().openInputStream(uri);
             OutputStream out = new FileOutputStream(target)) {
            if (in == null) return false;
            byte[] buffer = new byte[8192];
            int read;
            while ((read = in.read(buffer)) > 0) {
                out.write(buffer, 0, read);
            }
        } catch (IOException | SecurityException e) {
            Log.e(TAG, "Could not copy background image", e);
            return false;
        }
        synchronized (this) {
            cachedBackground = null;
        }
        return true;
    }
}
