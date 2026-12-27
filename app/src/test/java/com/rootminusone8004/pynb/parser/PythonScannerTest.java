package com.rootminusone8004.pynb.parser;

import com.rootminusone8004.pynb.parser.PythonScanner.Context;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class PythonScannerTest {

    /** The code with each string character shown as s, comment as c and field brace as b. */
    private static String show(String code) {
        StringBuilder sb = new StringBuilder(code);
        int last = 0;
        for (PythonScanner.Token t : PythonScanner.scan(code)) {
            assertTrue("tokens out of order in " + code, t.start >= last && t.end > t.start);
            last = t.end;
            char c = t.kind == PythonScanner.Kind.STRING ? 's' : t.kind == PythonScanner.Kind.COMMENT ? 'c' : 'b';
            for (int i = t.start; i < t.end; i++) if (code.charAt(i) != '\n') sb.setCharAt(i, c);
        }
        return sb.toString();
    }

    @Test
    public void fStringExpressionsAreCode() {
        assertEquals("print(ssssbnamebs)", show("print(f\"a {name}\")"));
        assertEquals("sssblen(x)bs", show("rf'{len(x)}'"));
        assertEquals("ssbxbssssbybs", show("f'{x} -- {y}'"));
    }

    @Test
    public void plainStringsAndEscapedBracesHaveNoExpressions() {
        assertEquals("sssss", show("'{x}'"));
        assertEquals("ssssssss", show("f'{{x}}'"));
        assertEquals("ssssssssss", show("f'\\N{DOT}'"));
    }

    @Test
    public void formatSpecIsStringWithNestedFields() {
        assertEquals("ssbxssssbs", show("f'{x:.2f}'"));
        assertEquals("ssbxssbs", show("f'{x!r}'"));
        assertEquals("ssbxsbwbbs", show("f'{x:{w}}'"));
        assertEquals("ssba!=bbs", show("f'{a!=b}'"));
        assertEquals("ssbd[1:2]bs", show("f'{d[1:2]}'"));
    }

    @Test
    public void nestedStringsInExpressions() {
        assertEquals("ssbd[sss]bs", show("f\"{d['k']}\""));
        assertEquals("ssbd[sss]bs", show("f\"{d[\"k\"]}\"")); // Python 3.12
    }

    @Test
    public void formatCallFieldsAreCode() {
        assertEquals("sbnamebs.format(name=1)", show("'{name}'.format(name=1)"));
        assertEquals("sbbs.format(a)", show("'{}'.format(a)"));
    }

    @Test
    public void unfinishedCodeStaysOnItsLine() {
        assertEquals("sss\nx = 1", show("'ab\nx = 1"));
        assertEquals("ssbname\nx = 1", show("f'{name\nx = 1"));
        assertEquals("ssbnames + b", show("f'{name' + b"));
        assertEquals("ssss\nss", show("'''a\nb "));
    }

    @Test
    public void commentsAndHashesInStrings() {
        assertEquals("sssss cccc", show("'#ab' # it"));
        assertEquals("ccccc\nx", show("# it'\nx"));
    }

    @Test
    public void contextAtEnd() {
        assertEquals(Context.CODE, PythonScanner.contextAtEnd("x = 'a'"));
        assertEquals(Context.STRING, PythonScanner.contextAtEnd("x = 'a"));
        assertEquals(Context.FORMATTED_STRING, PythonScanner.contextAtEnd("x = f'a"));
        assertEquals(Context.CODE, PythonScanner.contextAtEnd("x = f'{a"));
        assertEquals(Context.FORMATTED_STRING, PythonScanner.contextAtEnd("x = f'{a} "));
        assertEquals(Context.COMMENT, PythonScanner.contextAtEnd("x  # a"));
        assertEquals(Context.CODE, PythonScanner.contextAtEnd("# a\n"));
    }

    @Test(timeout = 5000)
    public void manyUnclosedFieldsStayFast() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 2000; i++) sb.append("f'{f\"{x[' ");
        PythonScanner.scan(sb.toString());
        PythonScanner.scan("f'''" + sb);
    }
}
