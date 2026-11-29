package com.tsevaj.musicapp.utils.data;

import java.text.CharacterIterator;
import java.text.SimpleDateFormat;
import java.text.StringCharacterIterator;
import java.util.Date;
import java.util.Locale;
import java.util.Objects;

/**
 * A single playable song. {@link #getLocation()} is handed directly to the media player, so it can
 * be a local file path or a streaming URL (for a future online source).
 * <p>
 * This class intentionally has no Android dependencies so it can be unit tested on the JVM.
 */
public class MusicItem {
    private static final String UNKNOWN = "<unknown>";

    private final String title;
    private final String location;
    private final int duration;
    private final String currentSize;
    private final String type;
    private final String hash;
    private final long dateModified;
    private final String dateModifiedString;
    private final String locationFolder;
    // Artist tags may be filled in later by a background thread
    private volatile String artist;

    /**
     * @param title        song title
     * @param artist       artist, may be empty if not known yet
     * @param sizeBytes    file size in bytes
     * @param type         mime type
     * @param dateModified modification time in seconds since epoch
     * @param location     file path or URL
     * @param duration     duration in milliseconds
     */
    public MusicItem(String title, String artist, long sizeBytes, String type, long dateModified, String location, int duration) {
        this.title = title == null ? "" : title;
        this.location = location == null ? "" : location;
        this.duration = duration;
        this.artist = artist == null ? "" : artist;
        this.currentSize = humanReadableByteCountSI(sizeBytes);
        this.type = type == null ? "" : type;
        // Kept identical to the old formula (where the artist was always empty at construction time)
        // so that saved "resume state" hashes stay valid.
        this.hash = String.valueOf(this.title.hashCode() + duration + this.location.hashCode());
        this.dateModified = dateModified;
        this.dateModifiedString = new SimpleDateFormat("MM/dd/yyyy", Locale.US).format(new Date(dateModified * 1000));
        String[] parts = this.location.split("/");
        this.locationFolder = parts.length >= 2 ? parts[parts.length - 2] : UNKNOWN;
    }

    public String getTitle() { return title; }
    public String getLocation() { return location; }
    public int getDuration() { return duration; }
    public String getCurrentSize() { return currentSize; }
    public String getType() { return type; }
    public String getHash() { return hash; }
    public long getDateModified() { return dateModified; }
    public String getDateModifiedString() { return dateModifiedString; }
    public String getLocationFolder() { return locationFolder; }

    /** @return artist name, or "&lt;unknown&gt;" if not known */
    public String getArtist() {
        String a = artist;
        return a.isEmpty() ? UNKNOWN : a;
    }

    public boolean hasArtist() {
        return !artist.isEmpty();
    }

    public void setArtist(String artist) {
        this.artist = artist == null ? "" : artist;
    }

    public String getDesc() {
        return String.format("%s %s", formatTime(duration), getArtist());
    }

    public static String formatTime(long millis) {
        long totalSeconds = Math.max(0, millis) / 1000;
        long minutes = totalSeconds / 60;
        long seconds = totalSeconds % 60;
        if (minutes >= 60) {
            return String.format(Locale.US, "%d:%02d:%02d", minutes / 60, minutes % 60, seconds);
        }
        return String.format(Locale.US, "%02d:%02d", minutes, seconds);
    }

    public static String humanReadableByteCountSI(long bytes) {
        if (-1000 < bytes && bytes < 1000) {
            return bytes + " B";
        }
        CharacterIterator ci = new StringCharacterIterator("kMGTPE");
        while (bytes <= -999_950 || bytes >= 999_950) {
            bytes /= 1000;
            ci.next();
        }
        return String.format(Locale.US, "%.1f %cB", bytes / 1000.0, ci.current());
    }

    @Override
    public String toString() {
        return title;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof MusicItem)) return false;
        return Objects.equals(hash, ((MusicItem) o).hash);
    }

    @Override
    public int hashCode() {
        return hash.hashCode();
    }
}
