package com.rootminusone8004.pynb.kernel;

import org.junit.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class TermuxStopScriptTest {

    @Test
    public void markerIsInTheKernelButNotInTheScriptItself() throws Exception {
        String kernel = new String(Files.readAllBytes(Paths.get("src/main/assets/kernel/pynb_kernel.py")),
                StandardCharsets.UTF_8);
        assertTrue(kernel.contains(TermuxStopScript.MARKER));
        assertFalse(TermuxStopScript.script().contains(TermuxStopScript.MARKER));
    }

    @Test
    public void parsesCount() {
        assertEquals(2, TermuxStopScript.parseCount("PYNB_STOPPED 2\n"));
        assertEquals(0, TermuxStopScript.parseCount("PYNB_STOPPED 0\n"));
        assertEquals(-1, TermuxStopScript.parseCount(""));
        assertEquals(-1, TermuxStopScript.parseCount(null));
    }
}
