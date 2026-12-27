package com.rootminusone8004.pynb.model;

import com.rootminusone8004.pynb.model.CellOutput.Display;
import com.rootminusone8004.pynb.parser.NotebookParser;

import org.json.JSONObject;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

public class CellOutputTest {

    private static Display display(String data) throws Exception {
        return NotebookParser.parseOutput(new JSONObject(
                "{\"output_type\":\"display_data\",\"metadata\":{},\"data\":" + data + "}")).getDisplay();
    }

    @Test
    public void picksTheMostUsefulFormat() throws Exception {
        assertEquals(Display.TEXT, display("{'text/plain':'  a\\n0 1','text/html':'<table></table>'}"));
        assertEquals(Display.IMAGE, display("{'text/plain':'<Figure>','image/png':'iVBO','image/svg+xml':'<svg/>'}"));
        assertEquals(Display.SVG, display("{'text/plain':'<Figure size 640x480 with 1 Axes>','image/svg+xml':['<svg>','</svg>']}"));
        assertEquals(Display.HTML, display("{'text/plain':'<IPython.core.display.HTML object>','text/html':'<b>x</b>'}"));
        assertEquals(Display.HTML, display("{'text/html':'<b>x</b>'}"));
        assertEquals(Display.LATEX, display("{'text/plain':['<IPython.core.display.Latex object>'],'text/latex':'$x$'}"));
        assertEquals(Display.MARKDOWN, display("{'text/markdown':'# x'}"));
    }

    @Test
    public void neverHidesAnOutputSilently() throws Exception {
        assertEquals(Display.UNSUPPORTED, display("{'application/vnd.plotly.v1+json':{'data':[]}}"));
        assertEquals(Display.UNSUPPORTED, display("{'text/plain':'<x at 0x7f>','application/pdf':'JVBE'}"));
        assertEquals(Display.TEXT, display("{'text/plain':'<object at 0x7f>'}"));
        assertEquals(Display.NOTHING, display("{}"));
    }

    @Test
    public void streamsAndErrors() throws Exception {
        assertEquals(Display.TEXT, NotebookParser.parseOutput(new JSONObject(
                "{'output_type':'stream','name':'stdout','text':'<b>\\n'}")).getDisplay());
        assertEquals(Display.ERROR, NotebookParser.parseOutput(new JSONObject(
                "{'output_type':'error','ename':'E','evalue':'','traceback':[]}")).getDisplay());
    }

    @Test
    public void attachmentsAreFoundByName() throws Exception {
        NotebookCell cell = NotebookParser.parse("{\"nbformat\":4,\"cells\":[{\"cell_type\":\"markdown\",\"source\":\"\","
                + "\"attachments\":{\"image.png\":{\"image/png\":\"AAA\"},\"my pic+1.jpg\":{\"image/jpeg\":[\"B\",\"C\"]},"
                + "\"d.svg\":{\"image/svg+xml\":\"<svg/>\"}}}]}").getCells().get(0);
        assertEquals("AAA", cell.getAttachedImage("image.png"));
        assertEquals("BC", cell.getAttachedImage("my%20pic+1.jpg"));
        assertNull(cell.getAttachedImage("d.svg"));
        assertNull(cell.getAttachedImage("other.png"));
        assertNull(cell.getAttachedImage("100%"));
    }
}
