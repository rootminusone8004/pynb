package com.rootminusone8004.pynb.util;

import com.rootminusone8004.pynb.model.Notebook;
import com.rootminusone8004.pynb.parser.NotebookParser;
import com.rootminusone8004.pynb.parser.NotebookWriter;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

public class DraftStoreTest {

    @Rule
    public TemporaryFolder folder = new TemporaryFolder();

    private DraftStore store() {
        return new DraftStore(new File(folder.getRoot(), "drafts"));
    }

    @Test
    public void keepsOneDraftPerNotebook() throws Exception {
        DraftStore store = store();
        assertNull(store.load("content://a"));
        store.save("content://a", "h1", "{\n \"x\": \"ü😀\"\n}\n");
        store.save("content://b", "h2", "{}");
        store.save("content://b", "h3", "{\"b\": 1}");

        assertEquals("h1", store.load("content://a").baseHash);
        assertEquals("{\n \"x\": \"ü😀\"\n}\n", store.load("content://a").json);
        assertEquals("h3", store.load("content://b").baseHash);
        assertEquals("{\"b\": 1}", store.load("content://b").json);

        store.delete("content://a");
        assertNull(store.load("content://a"));
        assertNotNull(store.load("content://b"));
    }

    @Test
    public void onlyOldDraftsArePruned() throws Exception {
        DraftStore store = store();
        store.deleteOlderThan(1); // no folder yet
        store.save("a", "h", "{}");
        long savedAt = store.load("a").savedAt;
        store.deleteOlderThan(savedAt - 10_000);
        assertNotNull(store.load("a"));
        store.deleteOlderThan(savedAt + 10_000);
        assertNull(store.load("a"));
    }

    @Test
    public void editedNotebookComesBackAndSavesTheSame() throws Exception {
        Notebook nb = NotebookParser.parse(NotebookWriter.blankNotebook());
        nb.insertCell(0, NotebookWriter.newCell(nb, true, "a = 1"));
        nb.getCells().get(0).setSource("a = 2\nprint(a)");
        nb.getCells().get(0).setSourceModified(true);
        String json = NotebookWriter.write(nb);

        DraftStore store = store();
        store.save("nb", "h", json);
        Notebook restored = NotebookParser.parse(store.load("nb").json);
        assertEquals("a = 2\nprint(a)", restored.getCells().get(0).getSource());
        assertEquals(json, NotebookWriter.write(restored));
    }
}
