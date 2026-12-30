package com.termux.victor.studio;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import org.junit.Test;

/**
 * JVM checks for the IDE's text helpers: reading a document with its size, encoding and binary guards, and the
 * line and search lookups the editor uses. These pin today's behaviour; no source changed and nothing here claims
 * the editor works on a device.
 */
public class StudioTextTest {
    private static InputStream stream(byte[] bytes) {
        return new ByteArrayInputStream(bytes);
    }

    private static InputStream stream(String text) {
        return stream(text.getBytes(StandardCharsets.UTF_8));
    }

    @Test
    public void readsPlainAndMultibyteUtf8() throws IOException {
        assertEquals("", StudioText.read(stream("")));
        assertEquals("hello\nworld\n", StudioText.read(stream("hello\nworld\n")));
        assertEquals("caf\u00e9 \u20ac \uD83D\uDE00", StudioText.read(stream("caf\u00e9 \u20ac \uD83D\uDE00")));
    }

    @Test
    public void unavailableDocumentIsRefused() {
        IOException e = assertThrows(IOException.class, () -> StudioText.read(null));
        assertEquals("Unavailable document", e.getMessage());
    }

    @Test
    public void limitIsInclusiveAndOneByteMoreIsRefused() throws IOException {
        byte[] exact = new byte[StudioText.LIMIT];
        java.util.Arrays.fill(exact, (byte) 'a');
        assertEquals(StudioText.LIMIT, StudioText.read(stream(exact)).length());
        IOException e = assertThrows(IOException.class, () -> StudioText.read(stream(new byte[StudioText.LIMIT + 1])));
        assertEquals("File too large", e.getMessage());
    }

    @Test
    public void sizeIsCheckedBeforeBinaryContent() {
        // A large block of NULs is reported as too large, not as binary: the size guard runs while reading.
        IOException e = assertThrows(IOException.class, () -> StudioText.read(stream(new byte[StudioText.LIMIT * 2])));
        assertEquals("File too large", e.getMessage());
    }

    @Test
    public void nulByteMeansBinaryFile() {
        IOException e = assertThrows(IOException.class, () -> StudioText.read(stream("ab\u0000cd")));
        assertEquals("Binary file", e.getMessage());
    }

    @Test
    public void invalidUtf8IsRefusedInsteadOfReplaced() {
        assertThrows(IOException.class, () -> StudioText.read(stream(new byte[]{'o', 'k', (byte) 0xC3, (byte) 0x28})));
        assertThrows(IOException.class, () -> StudioText.read(stream(new byte[]{(byte) 0xFF, (byte) 0xFE})));
    }

    @Test
    public void readsAcrossBufferBoundariesAndShortReads() throws IOException {
        StringBuilder text = new StringBuilder();
        for (int i = 0; i < 3000; i++) text.append("line ").append(i).append('\n');
        String expected = text.toString();
        assertTrue(expected.length() > 4096 * 2);
        assertEquals(expected, StudioText.read(stream(expected)));
        // An input that hands out one byte per call must still be read completely.
        InputStream slow = new InputStream() {
            private final byte[] data = expected.getBytes(StandardCharsets.UTF_8);
            private int at;

            @Override
            public int read() {
                return at < data.length ? (data[at++] & 0xff) : -1;
            }

            @Override
            public int read(byte[] b, int off, int len) {
                int one = read();
                if (one < 0) return -1;
                b[off] = (byte) one;
                return 1;
            }
        };
        assertEquals(expected, StudioText.read(slow));
    }

    @Test
    public void ioFailureWhileReadingPropagates() {
        InputStream broken = new InputStream() {
            @Override
            public int read() throws IOException {
                throw new IOException("disk gone");
            }
        };
        IOException e = assertThrows(IOException.class, () -> StudioText.read(broken));
        assertEquals("disk gone", e.getMessage());
    }

    @Test
    public void lineStartFindsOneBasedLines() {
        String text = "one\ntwo\n\nfour";
        assertEquals(0, StudioText.lineStart(text, 1));
        assertEquals(4, StudioText.lineStart(text, 2));
        assertEquals(8, StudioText.lineStart(text, 3));
        assertEquals(9, StudioText.lineStart(text, 4));
    }

    @Test
    public void lineStartRefusesLinesThatDoNotExist() {
        String text = "one\ntwo";
        assertEquals(-1, StudioText.lineStart(text, 0));
        assertEquals(-1, StudioText.lineStart(text, -3));
        assertEquals(-1, StudioText.lineStart(text, 3));
        assertEquals(-1, StudioText.lineStart(text, Integer.MAX_VALUE));
        assertEquals(0, StudioText.lineStart("", 1));
        assertEquals(-1, StudioText.lineStart("", 2));
    }

    @Test
    public void lineStartAfterTrailingNewlineIsTheEmptyLastLine() {
        assertEquals(4, StudioText.lineStart("one\n", 2));
        assertEquals(-1, StudioText.lineStart("one\n", 3));
    }

    @Test
    public void findSearchesForwardThenWrapsToTheStart() {
        String text = "abc abc abc";
        assertEquals(0, StudioText.find(text, "abc", 0));
        assertEquals(4, StudioText.find(text, "abc", 1));
        assertEquals(8, StudioText.find(text, "abc", 5));
        assertEquals(0, StudioText.find(text, "abc", 9));
        assertEquals(0, StudioText.find(text, "abc", text.length()));
    }

    @Test
    public void findReportsMissAndEmptyQuery() {
        assertEquals(-1, StudioText.find("abc", "xyz", 0));
        assertEquals(-1, StudioText.find("abc", "", 0));
        assertEquals(-1, StudioText.find("", "a", 0));
        // The search is case sensitive.
        assertEquals(-1, StudioText.find("abc", "ABC", 0));
    }
}
