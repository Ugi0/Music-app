package com.tsevaj.musicapp.utils.enums;

/**
 * Repeat mode of the player.
 * The stored integer values are kept compatible with the old "REPLAY_MODE" preference
 * (-1 = repeat all, 1 = repeat one).
 */
public enum ReplayValues {
    /** Play through the list once and stop after the last song */
    OFF(0),
    /** Loop the whole list */
    ALL(-1),
    /** Repeat the current song */
    ONE(1);

    private final int storedValue;

    ReplayValues(int storedValue) {
        this.storedValue = storedValue;
    }

    public int getStoredValue() {
        return storedValue;
    }

    /** The mode the in-app repeat button switches to: OFF -> ALL -> ONE -> OFF */
    public ReplayValues next() {
        switch (this) {
            case OFF: return ALL;
            case ALL: return ONE;
            default: return OFF;
        }
    }

    public static ReplayValues fromStoredValue(int value) {
        for (ReplayValues v : values()) {
            if (v.storedValue == value) return v;
        }
        return ALL;
    }
}
