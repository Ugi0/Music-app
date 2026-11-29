package com.tsevaj.musicapp.utils;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import com.tsevaj.musicapp.utils.data.MusicItem;
import com.tsevaj.musicapp.utils.enums.ReplayValues;

import org.junit.Before;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

public class MusicListTest {
    private MusicItem a, b, c;
    private MusicList list;

    static MusicItem song(String title) {
        return new MusicItem(title, "", 1000, "audio/mpeg", 0, "/music/" + title + ".mp3", 180_000);
    }

    @Before
    public void setUp() {
        a = song("a");
        b = song("b");
        c = song("c");
        list = new MusicList(new Random(1));
        list.setWholeList(Arrays.asList(a, b, c));
        list.setContextList(Arrays.asList(a, b, c));
    }

    @Test
    public void nextFollowsListOrderAndWrapsWithRepeatAll() {
        list.setCurrent(a);
        assertSame(b, list.next(false, false, ReplayValues.ALL));
        assertSame(c, list.next(false, false, ReplayValues.ALL));
        assertSame(a, list.next(false, false, ReplayValues.ALL));
    }

    @Test
    public void repeatOffStopsAtEndButUserCanStillSkip() {
        list.setCurrent(c);
        assertNull(list.next(false, false, ReplayValues.OFF));
        assertSame(c, list.getCurrent());
        assertSame(a, list.next(true, false, ReplayValues.OFF));
    }

    @Test
    public void repeatOneRepeatsOnlyWhenSongEnds() {
        list.setCurrent(a);
        assertSame(a, list.next(false, false, ReplayValues.ONE));
        assertSame(b, list.next(true, false, ReplayValues.ONE));
    }

    @Test
    public void nextWithNoCurrentSongStartsFromBeginning() {
        assertSame(a, list.next(false, false, ReplayValues.ALL));
    }

    @Test
    public void emptyListReturnsNull() {
        MusicList empty = new MusicList(new Random(1));
        assertNull(empty.next(true, false, ReplayValues.ALL));
        assertNull(empty.next(true, true, ReplayValues.ALL));
        assertNull(empty.previous());
    }

    @Test
    public void shuffleNeverRepeatsCurrentSongAndReachesAll() {
        list.setCurrent(a);
        Set<MusicItem> seen = new HashSet<>();
        for (int i = 0; i < 200; i++) {
            MusicItem before = list.getCurrent();
            MusicItem next = list.next(false, true, ReplayValues.ALL);
            assertNotEquals(before, next);
            seen.add(next);
        }
        assertEquals(3, seen.size());
    }

    @Test
    public void shuffleWithSingleSong() {
        MusicList single = new MusicList(new Random(1));
        single.setContextList(Collections.singletonList(a));
        single.setCurrent(a);
        assertSame(a, single.next(true, true, ReplayValues.OFF));
        assertNull(single.next(false, true, ReplayValues.OFF));
    }

    @Test
    public void shuffleWhenCurrentNotInList() {
        list.setCurrent(song("other"));
        for (int i = 0; i < 20; i++) {
            assertTrue(Arrays.asList(a, b, c).contains(list.next(true, true, ReplayValues.ALL)));
        }
    }

    @Test
    public void previousWalksBackThroughHistory() {
        list.setCurrent(a);
        list.next(true, false, ReplayValues.ALL);
        list.next(true, false, ReplayValues.ALL);
        assertSame(c, list.getCurrent());
        assertSame(b, list.previous());
        assertSame(a, list.previous());
        assertSame(a, list.previous()); // no more history
    }

    @Test
    public void queuedSongsArePlayedFirst() {
        list.setCurrent(a);
        list.addToQueue(c);
        assertSame(c, list.next(false, false, ReplayValues.ALL));
        assertSame(a, list.next(false, false, ReplayValues.ALL));
    }

    @Test
    public void wholeListModeUsesWholeList() {
        list.setContextList(Collections.singletonList(a));
        list.setCurrent(a);
        assertSame(a, list.next(true, false, ReplayValues.ALL));
        list.setUseWholeList(true);
        assertSame(b, list.next(true, false, ReplayValues.ALL));
    }

    @Test
    public void removeClearsAllReferences() {
        list.setCurrent(a);
        list.next(true, false, ReplayValues.ALL); // b, history [a]
        list.addToQueue(a);
        list.remove(a);
        assertTrue(list.getQueue().isEmpty());
        assertSame(b, list.previous()); // history no longer contains a
        assertSame(c, list.next(true, false, ReplayValues.ALL));
        assertSame(b, list.next(true, false, ReplayValues.ALL));
    }

    @Test
    public void clearCurrentDoesNotAddToHistory() {
        list.setCurrent(a);
        list.next(true, false, ReplayValues.ALL); // b, history [a]
        list.clearCurrent();
        assertNull(list.getCurrent());
        assertSame(a, list.previous()); // b was not pushed to the history
        assertSame(a, list.previous());
    }

    @Test
    public void historyIsBounded() {
        List<MusicItem> many = new ArrayList<>();
        for (int i = 0; i < 100; i++) many.add(song("s" + i));
        MusicList big = new MusicList(new Random(1));
        big.setContextList(many);
        for (int i = 0; i < 100; i++) big.next(true, false, ReplayValues.ALL);
        int steps = 0;
        MusicItem prev = big.getCurrent();
        while (true) {
            MusicItem p = big.previous();
            if (p == prev) break;
            prev = p;
            steps++;
        }
        assertEquals(MusicList.MAX_HISTORY, steps);
    }
}
