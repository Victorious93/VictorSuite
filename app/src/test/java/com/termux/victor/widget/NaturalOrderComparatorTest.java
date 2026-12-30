package com.termux.victor.widget;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.Test;

/**
 * JVM checks for the natural-order string comparison used to sort shortcut names. These pin today's behaviour;
 * no source changed and nothing here claims the widget works on a device.
 */
public class NaturalOrderComparatorTest {
    private static int sign(int n) {
        return Integer.signum(n);
    }

    private static List<String> sorted(String... items) {
        List<String> list = new ArrayList<>(Arrays.asList(items));
        Collections.sort(list, NaturalOrderComparator::compare);
        return list;
    }

    @Test
    public void numbersCompareByValueNotByDigitText() {
        assertEquals(Arrays.asList("file2", "file10", "file100"), sorted("file100", "file2", "file10"));
        assertTrue(NaturalOrderComparator.compare("a9", "a10") < 0);
        assertTrue(NaturalOrderComparator.compare("a10", "a9") > 0);
    }

    @Test
    public void lettersCompareIgnoringCase() {
        assertEquals(Arrays.asList("apple", "Banana", "cherry"), sorted("cherry", "Banana", "apple"));
        assertTrue(NaturalOrderComparator.compare("ABC", "abd") < 0);
    }

    @Test
    public void identicalStringsCompareEqual() {
        assertEquals(0, NaturalOrderComparator.compare("same", "same"));
        assertEquals(0, NaturalOrderComparator.compare("", ""));
    }

    @Test
    public void textThatDiffersOnlyByCaseCompareEqual() {
        assertEquals(0, NaturalOrderComparator.compare("Name", "name"));
    }

    @Test
    public void emptyStringSortsBeforeNonEmpty() {
        assertTrue(NaturalOrderComparator.compare("", "a") < 0);
        assertTrue(NaturalOrderComparator.compare("a", "") > 0);
    }

    @Test
    public void shorterPrefixSortsFirst() {
        assertTrue(NaturalOrderComparator.compare("app", "apple") < 0);
        assertTrue(NaturalOrderComparator.compare("apple", "app") > 0);
    }

    @Test
    public void leadingZerosTieBreakWithFewerZerosFirst() {
        // Same value: the one with fewer leading zeros sorts first.
        assertTrue(NaturalOrderComparator.compare("a1", "a01") < 0);
        assertTrue(NaturalOrderComparator.compare("a01", "a001") < 0);
        assertTrue(NaturalOrderComparator.compare("a001", "a1") > 0);
    }

    @Test
    public void leadingZerosDoNotChangeNumericOrder() {
        assertTrue(NaturalOrderComparator.compare("a002", "a10") < 0);
        assertTrue(NaturalOrderComparator.compare("a010", "a9") > 0);
    }

    @Test
    public void spacesAreSkippedBeforeComparing() {
        assertTrue(NaturalOrderComparator.compare("a 2", "a 10") < 0);
        assertEquals(sign(NaturalOrderComparator.compare("a  b", "a b")),
                -sign(NaturalOrderComparator.compare("a b", "a  b")));
    }

    @Test
    public void dotAndCommaCountAsDigitCharacters() {
        // '.' and ',' extend a digit run, so "1.5" is compared as one run, not as 1 then 5.
        assertTrue(NaturalOrderComparator.compare("v1.5", "v1.20") < 0);
        assertTrue(NaturalOrderComparator.compare("v1,5", "v1,20") < 0);
    }

    @Test
    public void digitRunLongerThanTheOtherWins() {
        assertTrue(NaturalOrderComparator.compare("x99", "x100") < 0);
        assertTrue(NaturalOrderComparator.compare("x1000", "x999") > 0);
    }

    @Test
    public void acceptsAnyObjectThroughToString() {
        assertTrue(NaturalOrderComparator.compare(2, 10) < 0);
        assertEquals(0, NaturalOrderComparator.compare(new StringBuilder("q"), "q"));
    }

    @Test
    public void comparisonIsAntisymmetricOnMixedNames() {
        String[] names = {"", "a", "A1", "a01", "a2", "a10", "b", "item 3", "item 03", "item 12", "1", "10", "9"};
        for (String x : names) {
            for (String y : names) {
                assertEquals(x + " vs " + y,
                        sign(NaturalOrderComparator.compare(x, y)),
                        -sign(NaturalOrderComparator.compare(y, x)));
            }
        }
    }

    @Test
    public void sortsAMixedListIntoNaturalOrder() {
        assertEquals(Arrays.asList("1", "9", "10", "a2", "a10", "b"), sorted("b", "10", "a10", "9", "a2", "1"));
    }
}
