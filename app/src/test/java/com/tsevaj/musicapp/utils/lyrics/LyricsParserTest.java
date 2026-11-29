package com.tsevaj.musicapp.utils.lyrics;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;
import java.util.List;

public class LyricsParserTest {
    @Test
    public void parsesVariousTimestampFormats() {
        List<LyricsParser.LyricLine> lines = LyricsParser.parse(Arrays.asList(
                "[ar:Someone]",
                "[00:01.50]first",
                "[00:03]second",
                "[00:05.123][01:00.00]chorus",
                "no timestamp",
                "[00:02.5]between"
        ));
        assertEquals(5, lines.size());
        assertEquals(1500, lines.get(0).timeMs);
        assertEquals("first", lines.get(0).text);
        assertEquals(2500, lines.get(1).timeMs);
        assertEquals(3000, lines.get(2).timeMs);
        assertEquals(5123, lines.get(3).timeMs);
        assertEquals("chorus", lines.get(3).text);
        assertEquals(60_000, lines.get(4).timeMs);
    }

    @Test
    public void windowHandlesShortLyricsAndEdges() {
        List<LyricsParser.LyricLine> lines = LyricsParser.parse(Arrays.asList("[00:01]a", "[00:02]b", "[00:03]c"));
        LyricsParser.Window before = LyricsParser.window(lines, 0, 7);
        assertEquals(3, before.lines.size());
        assertEquals(-1, before.currentIndex);
        LyricsParser.Window after = LyricsParser.window(lines, 10_000, 7);
        assertEquals(2, after.currentIndex);
        assertTrue(LyricsParser.window(Arrays.<LyricsParser.LyricLine>asList(), 0, 7).lines.isEmpty());
    }

    @Test
    public void windowKeepsCurrentLineCentered() {
        String[] raw = new String[20];
        for (int i = 0; i < 20; i++) raw[i] = String.format("[00:%02d]line%d", i, i);
        List<LyricsParser.LyricLine> lines = LyricsParser.parse(Arrays.asList(raw));
        LyricsParser.Window w = LyricsParser.window(lines, 10_500, 7);
        assertEquals(7, w.lines.size());
        assertEquals(3, w.currentIndex);
        assertEquals("line10", w.lines.get(w.currentIndex).text);
        LyricsParser.Window end = LyricsParser.window(lines, 19_000, 7);
        assertEquals("line19", end.lines.get(end.currentIndex).text);
        assertEquals(6, end.currentIndex);
    }
}
