package com.termux.victor.studio;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import java.util.TreeSet;

/** Bounded lexical hints, independent of any installed language server. */
final class StudioCode {
    private static final Set<String> WORDS = new HashSet<>(Arrays.asList((
            "abstract actual as boolean break byte by case catch char class const constructor continue " +
            "data default do double else enum expect extends false final finally float for fun if " +
            "implements import in inline instanceof int interface internal is long native new null " +
            "object open operator override package private protected public record return sealed short " +
            "static String super suspend switch synchronized this throw throws true try typealias val " +
            "var void volatile when while Unit Int Boolean lateinit companion").split(" ")));

    static final int KEYWORD = 0xff00e5ff, COMMENT = 0xff91a4b9, STRING = 0xfff9cc83;
    interface Paint { void mark(int from, int to, int color); }

    static int start(String text, int cursor) {
        while (cursor > 0 && Character.isJavaIdentifierPart(text.charAt(cursor - 1))) cursor--;
        return cursor;
    }

    static String[] suggest(String text, int cursor) {
        int from = start(text, cursor);
        String prefix = text.substring(from, cursor);
        if (prefix.isEmpty() || !Character.isJavaIdentifierStart(prefix.charAt(0))) return new String[0];
        TreeSet<String> matches = new TreeSet<>();
        for (String word : WORDS) if (word.startsWith(prefix) && !word.equals(prefix)) matches.add(word);
        scan(text, null, (word, offset) -> {
            if (offset != from && word.startsWith(prefix) && !word.equals(prefix)) matches.add(word);
        });
        return Arrays.copyOf(matches.toArray(new String[0]), Math.min(24, matches.size()));
    }

    interface Name { void accept(String word, int offset); }
    static void scan(String s, Paint paint, Name names) {
        int count = 0;
        for (int i = 0; i < s.length();) {
            int begin = i;
            char c = s.charAt(i++);
            int color;
            if (s.startsWith("//", begin)) {
                int newline = s.indexOf('\n', i);
                i = newline < 0 ? s.length() : newline;
                color = COMMENT;
            } else if (s.startsWith("/*", begin) || s.startsWith("\"\"\"", begin)) {
                String end = c == '/' ? "*/" : "\"\"\"";
                int at = s.indexOf(end, begin + end.length());
                i = at < 0 ? s.length() : at + end.length();
                color = c == '/' ? COMMENT : STRING;
            } else if (c == '"' || c == '\'') {
                while (i < s.length()) {
                    char next = s.charAt(i++);
                    if (next == '\\' && i < s.length()) i++;
                    else if (next == c || next == '\n') break;
                }
                color = STRING;
            } else if (Character.isJavaIdentifierStart(c)) {
                while (i < s.length() && Character.isJavaIdentifierPart(s.charAt(i))) i++;
                String word = s.substring(begin, i);
                if (names != null && word.length() <= 100) names.accept(word, begin);
                if (!WORDS.contains(word)) continue;
                color = KEYWORD;
            } else continue;
            if (paint != null) {
                paint.mark(begin, i, color);
                if (++count == 1200) break;
            }
        }
    }
}
