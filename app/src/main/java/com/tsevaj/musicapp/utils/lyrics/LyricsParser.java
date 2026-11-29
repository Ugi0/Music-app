package com.tsevaj.musicapp.utils.lyrics;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Parses synchronized lyrics in the LRC format, e.g. {@code [01:23.45]Some line}.
 * Supports optional fractions of 1-3 digits and several timestamps on one line.
 */
public final class LyricsParser {
    private static final Pattern TIMESTAMP = Pattern.compile("\\[(\\d{1,3}):(\\d{1,2})(?:[.:](\\d{1,3}))?]");

    private LyricsParser() {}

    public static final class LyricLine {
        public final long timeMs;
        public final String text;

        public LyricLine(long timeMs, String text) {
            this.timeMs = timeMs;
            this.text = text;
        }
    }

    /** A window of lines to display, with the index of the currently sung line inside the window (or -1) */
    public static final class Window {
        public final List<LyricLine> lines;
        public final int currentIndex;

        Window(List<LyricLine> lines, int currentIndex) {
            this.lines = lines;
            this.currentIndex = currentIndex;
        }
    }

    /** @return lines sorted by time; metadata tags and lines without timestamps are ignored */
    public static List<LyricLine> parse(List<String> rawLines) {
        List<LyricLine> result = new ArrayList<>();
        for (String raw : rawLines) {
            if (raw == null) continue;
            Matcher matcher = TIMESTAMP.matcher(raw);
            List<Long> times = new ArrayList<>();
            int textStart = 0;
            // Timestamps must be at the start of the line, possibly several in a row
            while (matcher.find() && matcher.start() == textStart) {
                times.add(toMillis(matcher.group(1), matcher.group(2), matcher.group(3)));
                textStart = matcher.end();
            }
            if (times.isEmpty()) continue;
            String text = raw.substring(textStart).trim();
            for (long time : times) {
                result.add(new LyricLine(time, text));
            }
        }
        Collections.sort(result, (a, b) -> Long.compare(a.timeMs, b.timeMs));
        return result;
    }

    private static long toMillis(String minutes, String seconds, String fraction) {
        long ms = Long.parseLong(minutes) * 60_000L + Long.parseLong(seconds) * 1000L;
        if (fraction != null) {
            // "5" -> 500ms, "45" -> 450ms, "456" -> 456ms
            StringBuilder padded = new StringBuilder(fraction);
            while (padded.length() < 3) padded.append('0');
            ms += Long.parseLong(padded.toString());
        }
        return ms;
    }

    /** @return index of the line being sung at the given position, or -1 if before the first line */
    public static int currentLine(List<LyricLine> lines, long positionMs) {
        int current = -1;
        for (int i = 0; i < lines.size(); i++) {
            if (lines.get(i).timeMs <= positionMs) current = i;
            else break;
        }
        return current;
    }

    /**
     * @param size number of lines to show; the current line is kept in the middle where possible
     */
    public static Window window(List<LyricLine> lines, long positionMs, int size) {
        if (lines.isEmpty() || size <= 0) return new Window(Collections.emptyList(), -1);
        int current = currentLine(lines, positionMs);
        int start = Math.max(0, current - size / 2);
        start = Math.min(start, Math.max(0, lines.size() - size));
        int end = Math.min(lines.size(), start + size);
        return new Window(lines.subList(start, end), current < 0 ? -1 : current - start);
    }
}
