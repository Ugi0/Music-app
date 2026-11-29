package com.tsevaj.musicapp.utils;

import com.tsevaj.musicapp.utils.data.MusicItem;
import com.tsevaj.musicapp.utils.enums.ReplayValues;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.List;
import java.util.Random;

/**
 * The play queue: decides which song is played next/previous.
 * <p>
 * Songs are chosen from the "context" list (the list the user started playback from) or, when
 * whole list mode is on, from the whole library. Songs added with "Add to queue" are played before
 * continuing with the context list.
 * <p>
 * Has no Android dependencies so it can be unit tested on the JVM. Not thread safe, use from the
 * main thread only.
 */
public class MusicList {
    static final int MAX_HISTORY = 40;

    private final Random random;
    private final Deque<MusicItem> history = new ArrayDeque<>();
    private final Deque<MusicItem> upNext = new ArrayDeque<>();
    private List<MusicItem> contextList = new ArrayList<>();
    private List<MusicItem> wholeList = new ArrayList<>();
    private boolean useWholeList;
    private MusicItem current;

    public MusicList(Random random) {
        this.random = random;
    }

    public MusicItem getCurrent() {
        return current;
    }

    public boolean isUsingWholeList() {
        return useWholeList;
    }

    public void setUseWholeList(boolean value) {
        this.useWholeList = value;
    }

    /** Sets the list songs are chosen from, without changing the current song */
    public void setContextList(List<MusicItem> list) {
        this.contextList = new ArrayList<>(list);
    }

    public List<MusicItem> getContextList() {
        return Collections.unmodifiableList(contextList);
    }

    /** Sets the list used when whole list mode is on */
    public void setWholeList(List<MusicItem> list) {
        this.wholeList = new ArrayList<>(list);
    }

    /** Makes the given song the current one, remembering the previous one in the history */
    public void setCurrent(MusicItem song) {
        if (current != null && !current.equals(song)) {
            pushHistory(current);
        }
        current = song;
    }

    /** Forgets the current song without adding it to the history, e.g. when playback stops */
    public void clearCurrent() {
        current = null;
    }

    /** Song will be played after the current one, before continuing with the list */
    public void addToQueue(MusicItem song) {
        upNext.addLast(song);
    }

    public List<MusicItem> getQueue() {
        return new ArrayList<>(upNext);
    }

    /**
     * Moves to the next song.
     *
     * @param userRequested true if the user pressed "next", false if the previous song ended
     * @return the next song or null if playback should stop
     */
    public MusicItem next(boolean userRequested, boolean shuffle, ReplayValues repeat) {
        if (!userRequested && repeat == ReplayValues.ONE && current != null) {
            return current;
        }
        MusicItem next = upNext.pollFirst();
        if (next == null) {
            next = pickFromList(userRequested, shuffle, repeat);
        }
        if (next == null) {
            return null;
        }
        setCurrent(next);
        return next;
    }

    private MusicItem pickFromList(boolean userRequested, boolean shuffle, ReplayValues repeat) {
        List<MusicItem> list = activeList();
        if (list.isEmpty()) return null;
        int currentIndex = current == null ? -1 : list.indexOf(current);

        if (shuffle) {
            if (list.size() == 1) {
                return (userRequested || repeat != ReplayValues.OFF) ? list.get(0) : null;
            }
            int index = random.nextInt(list.size() - (currentIndex >= 0 ? 1 : 0));
            if (currentIndex >= 0 && index >= currentIndex) index++; // skip the current song
            return list.get(index);
        }

        int index = currentIndex + 1;
        if (index >= list.size()) {
            if (!userRequested && repeat == ReplayValues.OFF) return null;
            index = 0;
        }
        return list.get(index);
    }

    /**
     * Moves back to the previously played song.
     *
     * @return the previous song, or the current song if there is no history
     */
    public MusicItem previous() {
        MusicItem previous = history.pollLast();
        if (previous == null) {
            return current;
        }
        current = previous;
        return previous;
    }

    /** Removes all references to a song, e.g. after it was deleted */
    public void remove(MusicItem song) {
        contextList.remove(song);
        wholeList.remove(song);
        history.removeIf(song::equals);
        upNext.removeIf(song::equals);
    }

    private List<MusicItem> activeList() {
        if (useWholeList || contextList.isEmpty()) return wholeList;
        return contextList;
    }

    private void pushHistory(MusicItem song) {
        history.remove(song);
        history.addLast(song);
        while (history.size() > MAX_HISTORY) {
            history.pollFirst();
        }
    }
}
