package com.rootminusone8004.pynb.util;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class HtmlOutputTest {

    @Test
    public void staticHtmlIsShownWithoutHint() {
        String html = "<style>td{color:red}</style><table><tr><td>1</td></tr></table>";
        assertTrue(HtmlOutput.hasVisibleParts(html));
        assertFalse(HtmlOutput.hasBlockedParts(html));
        assertFalse(HtmlOutput.hasBlockedParts("<img src='data:image/png;base64,AA//BB'><a href='https://x'>x</a>"));
    }

    @Test
    public void scriptOnlyOutputHasNothingVisible() {
        String chart = "<div id='c'>&nbsp;</div><script type='text/javascript'>if (a < b) draw('text');</script>";
        assertFalse(HtmlOutput.hasVisibleParts(chart));
        assertTrue(HtmlOutput.hasBlockedParts(chart));
        assertFalse(HtmlOutput.hasVisibleParts("<iframe srcdoc='<b>map</b>'></iframe>"));
    }

    @Test
    public void webContentIsBlocked() {
        assertTrue(HtmlOutput.hasBlockedParts("<IMG SRC=\"https://example.org/a.png\">"));
        assertTrue(HtmlOutput.hasBlockedParts("<img src=//example.org/a.png>"));
    }

    @Test
    public void latexGetsDelimitersOnlyWhenMissing() {
        assertEquals("$$x^2$$", MathFormatter.ensureDelimiters(" x^2\n"));
        assertEquals("$x$", MathFormatter.ensureDelimiters("$x$"));
        assertEquals("\\begin{align}x\\end{align}", MathFormatter.ensureDelimiters("\\begin{align}x\\end{align}"));
    }
}
