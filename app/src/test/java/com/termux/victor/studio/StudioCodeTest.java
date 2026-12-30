package com.termux.victor.studio;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;

import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

/**
 * JVM checks for the IDE's lexical hints (no Android, no language server): which spans are coloured as keywords,
 * comments and strings, and which completions are offered at the cursor. These pin today's behaviour; nothing here
 * claims the editor looks or feels right on a device.
 */
public class StudioCodeTest {
    /** Every painted span as "kind:text". */
    private static List<String> spans(String text) {
        List<String> out = new ArrayList<>();
        StudioCode.scan(text, (from, to, color) -> {
            String kind = color == StudioCode.KEYWORD ? "kw" : color == StudioCode.COMMENT ? "comment" : "str";
            out.add(kind + ":" + text.substring(from, to));
        }, null);
        return out;
    }

    private static String[] suggest(String text) {
        return StudioCode.suggest(text, text.length());
    }

    @Test
    public void keywordsAreColouredButIdentifiersAreNot() {
        assertEquals(List.of("kw:fun", "kw:val", "kw:return"), spans("fun main() { val total = 1; return }"));
    }

    @Test
    public void aKeywordInsideALongerIdentifierIsNotColoured() {
        assertEquals(List.of(), spans("value classify iffy"));
    }

    @Test
    public void lineCommentRunsToTheEndOfTheLineOnly() {
        assertEquals(List.of("comment:// val x", "kw:val"), spans("// val x\nval"));
    }

    @Test
    public void blockCommentAndUnterminatedBlockCommentAreBoundedByTheText() {
        assertEquals(List.of("comment:/* a */", "kw:fun"), spans("/* a */ fun"));
        assertEquals(List.of("comment:/* never closed fun"), spans("/* never closed fun"));
    }

    @Test
    public void stringsHonourEscapesAndStopAtNewline() {
        assertEquals(List.of("str:\"a\\\"b\""), spans("\"a\\\"b\""));
        assertEquals(List.of("str:\"open\n", "kw:val"), spans("\"open\nval"));
        assertEquals(List.of("str:'c'"), spans("'c'"));
    }

    @Test
    public void tripleQuotedStringSpansLinesAndKeywordsInsideAreNotColoured() {
        assertEquals(List.of("str:\"\"\"fun\nval\"\"\"", "kw:val"), spans("\"\"\"fun\nval\"\"\" val"));
    }

    @Test
    public void slashAloneIsNotAComment() {
        assertEquals(List.of("kw:val"), spans("a / b val"));
    }

    @Test
    public void paintIsCappedAt1200Spans() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 1500; i++) sb.append("val ");
        assertEquals(1200, spans(sb.toString()).size());
    }

    @Test
    public void startFindsTheBeginningOfTheWordBeforeTheCursor() {
        assertEquals(4, StudioCode.start("val abc", 7));
        assertEquals(0, StudioCode.start("abc", 3));
        assertEquals(4, StudioCode.start("val  ", 4));
        assertEquals(0, StudioCode.start("", 0));
    }

    @Test
    public void suggestionsMixKeywordsAndNamesFromTheTextSorted() {
        assertArrayEquals(new String[] {"inline", "inputStream", "instanceof", "int", "interface", "internal"},
                suggest("val inputStream = 1\nin"));
    }

    @Test
    public void theWordBeingTypedAndTheExactWordAreNotOffered() {
        assertArrayEquals(new String[0], suggest("zzq"));
        assertArrayEquals(new String[] {"zzqDone"}, suggest("val zzqDone = 1\nzzq"));
        assertArrayEquals(new String[0], suggest("val zzqDone = 1\nzzqDone"));
    }

    @Test
    public void noSuggestionsForEmptyDigitOrNonIdentifierPrefix() {
        assertArrayEquals(new String[0], suggest(""));
        assertArrayEquals(new String[0], suggest("val x = "));
        assertArrayEquals(new String[0], suggest("1"));
        assertArrayEquals(new String[0], suggest("("));
    }

    @Test
    public void suggestionsAreCappedAt24() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 40; i++) sb.append("qq").append(i).append(' ');
        sb.append("qq");
        assertEquals(24, suggest(sb.toString()).length);
    }

    @Test
    public void veryLongIdentifiersAreNeverOffered() {
        String longName = "w" + "x".repeat(100);
        assertArrayEquals(new String[] {"when", "while"}, suggest(longName + " w"));
    }

    @Test
    public void suggestionsComeFromTheWholeTextEvenWhenTheCursorIsInTheMiddle() {
        String text = "pro\nval progress = 1";
        assertArrayEquals(new String[] {"progress", "protected"}, StudioCode.suggest(text, 3));
    }
}
