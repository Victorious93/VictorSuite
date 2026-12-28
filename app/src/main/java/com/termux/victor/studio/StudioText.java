package com.termux.victor.studio;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;

final class StudioText {
    static final int LIMIT = 65536;

    static String read(InputStream input) throws IOException {
        if (input == null) throw new IOException("Unavailable document");
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        byte[] buffer = new byte[4096];
        int count;
        while ((count = input.read(buffer)) != -1) {
            if (bytes.size() + count > LIMIT) throw new IOException("File too large");
            bytes.write(buffer, 0, count);
        }
        String text = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes.toByteArray())).toString();
        if (text.indexOf(0) >= 0) throw new IOException("Binary file");
        return text;
    }

    static int lineStart(String text, int number) {
        if (number < 1) return -1;
        int offset = 0;
        for (int i = 1; i < number; i++) {
            offset = text.indexOf('\n', offset) + 1;
            if (offset == 0) return -1;
        }
        return offset;
    }

    static int find(String text, String query, int from) {
        if (query.isEmpty()) return -1;
        int at = text.indexOf(query, from);
        return at < 0 ? text.indexOf(query) : at;
    }
}
