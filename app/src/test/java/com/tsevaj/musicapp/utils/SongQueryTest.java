package com.tsevaj.musicapp.utils;

import static org.junit.Assert.assertEquals;

import com.tsevaj.musicapp.utils.data.MusicItem;
import com.tsevaj.musicapp.utils.enums.SortOption;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;

public class SongQueryTest {
    private final MusicItem old = new MusicItem("Beta", "Artist One", 0, "", 100, "/sdcard/Music/Beta.mp3", 200_000);
    private final MusicItem mid = new MusicItem("alpha", "", 0, "", 200, "/sdcard/Download/alpha.mp3", 90_000);
    private final MusicItem recent = new MusicItem("Gamma", "Other", 0, "", 300, "/sdcard/Music/Gamma.mp3", 30_000);
    private final List<MusicItem> all = Arrays.asList(old, mid, recent);

    @Test
    public void filtersByNameArtistLengthFolderAndTitles() {
        assertEquals(Arrays.asList(old), SongQuery.filter(all, null, "one", 0, ""));
        assertEquals(Arrays.asList(mid), SongQuery.filter(all, null, "ALP", 0, ""));
        assertEquals(Arrays.asList(old, mid), SongQuery.filter(all, null, "", 60_000, ""));
        assertEquals(Arrays.asList(old, recent), SongQuery.filter(all, null, "", 0, "Music"));
        assertEquals(Arrays.asList(recent), SongQuery.filter(all, Collections.singleton("Gamma"), "", 0, ""));
    }

    @Test
    public void sortsInBothDirections() {
        assertEquals(Arrays.asList(recent, mid, old), SongQuery.sort(new ArrayList<>(all), SortOption.DATE, false, new Random()));
        assertEquals(Arrays.asList(old, mid, recent), SongQuery.sort(new ArrayList<>(all), SortOption.DATE, true, new Random()));
        assertEquals(Arrays.asList(mid, old, recent), SongQuery.sort(new ArrayList<>(all), SortOption.TITLE, false, new Random()));
        assertEquals(Arrays.asList(recent, mid, old), SongQuery.sort(new ArrayList<>(all), SortOption.LENGTH, false, new Random()));
        assertEquals(3, SongQuery.sort(new ArrayList<>(all), SortOption.RANDOM, false, new Random()).size());
    }

    @Test
    public void parsesSortOptionsSafely() {
        assertEquals(SortOption.DATE, SortOption.parse(""));
        assertEquals(SortOption.DATE, SortOption.parse(null));
        assertEquals(SortOption.TITLE, SortOption.parse("TITLE"));
    }

    @Test
    public void musicItemBasics() {
        assertEquals("Music", old.getLocationFolder());
        assertEquals("<unknown>", mid.getArtist());
        assertEquals("03:20", MusicItem.formatTime(200_000));
        assertEquals("1:01:01", MusicItem.formatTime(3_661_000));
        assertEquals(String.valueOf("Beta".hashCode() + 200_000 + "/sdcard/Music/Beta.mp3".hashCode()), old.getHash());
    }
}
