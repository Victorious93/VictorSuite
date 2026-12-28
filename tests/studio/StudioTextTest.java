package com.termux.victor.studio;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

// Standalone JVM regression checks. Run with java -ea.
public final class StudioTextTest {
    private static void reject(byte[] input) throws IOException {
        try {
            StudioText.read(new ByteArrayInputStream(input));
            throw new AssertionError("accepted invalid document");
        } catch (IOException expected) {}
    }

    public static void main(String[] args) throws IOException {
        String source = "α\r\nhello\n";
        assert StudioText.read(new ByteArrayInputStream(source.getBytes(StandardCharsets.UTF_8))).equals(source);
        assert StudioText.lineStart(source, 1) == 0;
        assert StudioText.lineStart(source, 2) == 3;
        assert StudioText.lineStart(source, 3) == source.length();
        assert StudioText.lineStart(source, 4) == -1;
        assert StudioText.lineStart(source, 0) == -1;
        assert StudioText.find("aa aa", "aa", 2) == 3;
        assert StudioText.find("aa aa", "aa", 5) == 0;
        assert StudioText.find("abc", "", 0) == -1;
        assert StudioText.find("abc", "z", 0) == -1;
        byte[] max = new byte[StudioText.LIMIT];
        Arrays.fill(max, (byte) 65);
        assert StudioText.read(new ByteArrayInputStream(max)).length() == max.length;
        reject(Arrays.copyOf(max, max.length + 1));
        reject(new byte[]{0});
        reject(new byte[]{(byte) 0xc3});
        System.out.println("StudioText checks passed");
    }
}
