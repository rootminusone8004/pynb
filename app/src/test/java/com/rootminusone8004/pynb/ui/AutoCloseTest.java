package com.rootminusone8004.pynb.ui;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class AutoCloseTest {

    /** Closer added after typing the character before the | cursor; "" for none. */
    private static String closer(String textWithCursor) {
        int cursor = textWithCursor.indexOf('|');
        String text = textWithCursor.replace("|", "");
        char c = AutoClose.closerFor(text, cursor - 1);
        return c == 0 ? "" : String.valueOf(c);
    }

    @Test
    public void closesBracketsAndQuotes() {
        assertEquals(")", closer("print(|"));
        assertEquals("]", closer("f(a[|)"));
        assertEquals("}", closer("x = {|\ny"));
        assertEquals("\"", closer("print(\"|)"));
        assertEquals("'", closer("f'|"));
        assertEquals("", closer("a|"));
    }

    @Test
    public void leavesExistingTextAlone() {
        assertEquals("", closer("(|name"));
        assertEquals("", closer("\"|name"));
    }

    @Test
    public void onlyFStringBracesCloseInsideStrings() {
        assertEquals("}", closer("print(f\"a {|\")"));
        assertEquals("", closer("print(\"a {|\")"));
        assertEquals("", closer("print(f\"a (|\")"));
        assertEquals("", closer("# don'|"));
        assertEquals("", closer("\"don'|\""));
        assertEquals(")", closer("f\"{len(|}\""));
    }

    @Test
    public void quotesThatEndOrTripleAString() {
        assertEquals("", closer("\"abc\"|"));
        assertEquals("", closer("\"\"\"|"));
    }
}
