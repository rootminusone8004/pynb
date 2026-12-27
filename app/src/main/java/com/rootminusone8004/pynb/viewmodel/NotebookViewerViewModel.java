package com.rootminusone8004.pynb.viewmodel;

import android.app.Application;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.SavedStateHandle;

import com.rootminusone8004.pynb.R;
import com.rootminusone8004.pynb.kernel.KernelManager;
import com.rootminusone8004.pynb.model.CellOutput;
import com.rootminusone8004.pynb.model.Notebook;
import com.rootminusone8004.pynb.model.NotebookCell;
import com.rootminusone8004.pynb.parser.NotebookParser;
import com.rootminusone8004.pynb.parser.NotebookWriter;
import com.rootminusone8004.pynb.util.DraftStore;
import com.rootminusone8004.pynb.util.RecentFilesManager;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.security.DigestInputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicLong;

/**
 * ViewModel for NotebookViewerActivity managing async notebook loading,
 * in-notebook cell search, and rendering settings.
 */
public class NotebookViewerViewModel extends AndroidViewModel {

    private final RecentFilesManager recentFilesManager;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    private final MutableLiveData<Notebook> notebook = new MutableLiveData<>(null);
    private final MutableLiveData<Boolean> isLoading = new MutableLiveData<>(false);
    private final MutableLiveData<String> errorMessage = new MutableLiveData<>(null);

    // Search state
    private final MutableLiveData<List<Integer>> searchMatches = new MutableLiveData<>(new ArrayList<>());
    private final MutableLiveData<Integer> currentMatchIndex = new MutableLiveData<>(-1);
    private final MutableLiveData<String> matchCountText = new MutableLiveData<>("0/0");

    // Formatting state
    private final MutableLiveData<Boolean> showLineNumbers = new MutableLiveData<>(true);
    private final MutableLiveData<Float> fontScale = new MutableLiveData<>(1.0f);

    // Execution & saving state
    private final ExecutorService runExecutor = Executors.newSingleThreadExecutor();
    private final ConcurrentLinkedQueue<NotebookCell> changedCells = new ConcurrentLinkedQueue<>();
    private final MutableLiveData<Long> cellsChanged = new MutableLiveData<>(0L);
    private final MutableLiveData<Boolean> dirty = new MutableLiveData<>(false);
    private final MutableLiveData<String> message = new MutableLiveData<>(null);
    private final MutableLiveData<Boolean> saving = new MutableLiveData<>(false);
    private volatile boolean cancelQueued = false;
    private long changeCounter = 0;

    // Which file is open. Kept in saved state: after "Save As" it differs from the activity's
    // intent, and it must survive the activity being recreated or the app being killed.
    private static final String KEY_TARGET_SET = "target_set";
    private static final String KEY_URI = "target_uri";
    private static final String KEY_ASSET = "target_asset";
    private static final String KEY_TITLE = "target_title";
    private static final String KEY_REMOTE_IMAGES = "remote_images";
    private final SavedStateHandle savedState;

    // Drafts: unsaved changes, written shortly after each change and when the app is left
    private static final long DRAFT_DELAY_MS = 3000;
    private static final long DRAFT_MAX_AGE_MS = 30L * 24 * 60 * 60 * 1000;
    private final DraftStore drafts;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final Runnable draftTask = this::saveDraftNow;
    /** Counts changes, to notice those made while saving. */
    private final AtomicLong changeVersion = new AtomicLong();
    private volatile long draftVersion = 0;
    private volatile long savedVersion = -1;
    private volatile boolean discarded = false;
    /** Hash of the notebook file as it was last read or written. */
    private volatile String fileHash = "";
    /** True if this screen was open before Android ended the app, and is now being restored. */
    private final boolean resumed;
    /** A draft whose notebook file was changed by something else since; the user has to choose. */
    private final MutableLiveData<DraftStore.Draft> draftConflict = new MutableLiveData<>(null);

    public NotebookViewerViewModel(@NonNull Application application, @NonNull SavedStateHandle savedState) {
        super(application);
        this.savedState = savedState;
        this.resumed = hasTarget();
        this.drafts = new DraftStore(new File(application.getNoBackupFilesDir(), "drafts"));
        this.recentFilesManager = new RecentFilesManager(application);
    }

    public boolean hasTarget() {
        return Boolean.TRUE.equals(savedState.get(KEY_TARGET_SET));
    }

    /** Sets the file that is loaded, and that Save writes to. */
    public void setTarget(@Nullable Uri uri, @Nullable String assetPath, @Nullable String title) {
        savedState.set(KEY_URI, uri);
        savedState.set(KEY_ASSET, assetPath);
        savedState.set(KEY_TITLE, title);
        savedState.set(KEY_TARGET_SET, true);
    }

    @Nullable
    public Uri getTargetUri() {
        return savedState.get(KEY_URI);
    }

    @Nullable
    public String getTargetAssetPath() {
        return savedState.get(KEY_ASSET);
    }

    @Nullable
    public String getTargetTitle() {
        return savedState.get(KEY_TITLE);
    }

    /** True once the user allowed this notebook to load pictures from the web. */
    public boolean isRemoteImagesAllowed() {
        return Boolean.TRUE.equals(savedState.get(KEY_REMOTE_IMAGES));
    }

    public void allowRemoteImages() {
        savedState.set(KEY_REMOTE_IMAGES, true);
    }

    public LiveData<Notebook> getNotebook() {
        return notebook;
    }

    public LiveData<Boolean> getIsLoading() {
        return isLoading;
    }

    public LiveData<String> getErrorMessage() {
        return errorMessage;
    }

    public LiveData<List<Integer>> getSearchMatches() {
        return searchMatches;
    }

    public LiveData<Integer> getCurrentMatchIndex() {
        return currentMatchIndex;
    }

    public LiveData<String> getMatchCountText() {
        return matchCountText;
    }

    public LiveData<Boolean> getShowLineNumbers() {
        return showLineNumbers;
    }

    public LiveData<Float> getFontScale() {
        return fontScale;
    }

    /** Ticks whenever cells changed; drain the indices with {@link #drainChangedCells()}. */
    public LiveData<Long> getCellsChanged() {
        return cellsChanged;
    }

    public List<Integer> drainChangedCells() {
        List<Integer> out = new ArrayList<>();
        Notebook nb = notebook.getValue();
        NotebookCell cell;
        while ((cell = changedCells.poll()) != null) {
            int i = nb != null ? nb.getCells().indexOf(cell) : -1;
            if (i >= 0 && !out.contains(i)) out.add(i);
        }
        return out;
    }

    /** True when executed outputs have not been saved yet. */
    public LiveData<Boolean> getDirty() {
        return dirty;
    }

    public LiveData<Boolean> getSaving() {
        return saving;
    }

    /** One-shot user messages (toasts); call {@link #clearMessage()} after showing. */
    public LiveData<String> getMessage() {
        return message;
    }

    public void clearMessage() {
        message.setValue(null);
    }

    public void setShowLineNumbers(boolean show) {
        showLineNumbers.setValue(show);
    }

    public void setFontScale(float scale) {
        fontScale.setValue(Math.max(0.6f, Math.min(scale, 1.8f)));
    }

    /** Loads the target file, unless it is loaded or loading already. */
    public void loadIfNeeded() {
        if (notebook.getValue() == null && !Boolean.TRUE.equals(isLoading.getValue())) loadNotebook();
    }

    public void loadNotebook() {
        Uri targetUri = getTargetUri();
        String targetAssetPath = getTargetAssetPath();
        String notebookTitle = getTargetTitle();
        isLoading.setValue(true);
        errorMessage.setValue(null);

        String draftKey = draftKey();
        executor.execute(() -> {
            DraftStore.Draft draft = null;
            try {
                drafts.deleteOlderThan(System.currentTimeMillis() - DRAFT_MAX_AGE_MS);
                draft = draftKey != null ? drafts.load(draftKey) : null;
            } catch (Exception e) {
                android.util.Log.w("NotebookViewer", "Could not read the draft", e);
            }
            try {
                InputStream is;
                if (targetAssetPath != null) {
                    is = getApplication().getAssets().open(targetAssetPath);
                } else if (targetUri != null) {
                    is = getApplication().getContentResolver().openInputStream(targetUri);
                } else {
                    throw new IllegalArgumentException("No file URI or asset path provided");
                }

                if (is == null) {
                    throw new IllegalArgumentException("Could not open file input stream");
                }

                DigestInputStream digest = new DigestInputStream(is, DraftStore.newDigest());
                Notebook nb = NotebookParser.parse(digest);
                fileHash = DraftStore.toHex(digest.getMessageDigest().digest());
                if (notebookTitle != null) {
                    nb.setTitle(notebookTitle);
                }

                // Record in Recent Files
                String uriKey = targetAssetPath != null ? "asset:" + targetAssetPath : (targetUri != null ? targetUri.toString() : null);
                if (uriKey != null) {
                    recentFilesManager.addRecentItem(nb.getTitle(), uriKey, nb.getTotalCells(), targetAssetPath != null);
                }

                isLoading.postValue(false);
                if (draft != null && (resumed || draft.baseHash.equals(fileHash))
                        && restoreDraft(draft, notebookTitle)) {
                    return;
                }
                notebook.postValue(nb);
                if (draft != null) draftConflict.postValue(draft);

            } catch (Exception e) {
                android.util.Log.e("NotebookViewer", "Error loading notebook", e);
                // The file is gone or no longer accessible, but the unsaved version is not lost.
                if (draft != null && restoreDraft(draft, notebookTitle)) {
                    isLoading.postValue(false);
                    return;
                }
                isLoading.postValue(false);
                errorMessage.postValue(e.getMessage() != null ? e.getMessage() : "Unknown error (" + e.getClass().getSimpleName() + ")");
            }
        });
    }

    // ------------------------------------------------------------------ drafts

    @Nullable
    private String draftKey() {
        String asset = getTargetAssetPath();
        Uri uri = getTargetUri();
        return asset != null ? "asset:" + asset : uri != null ? uri.toString() : null;
    }

    /** Shows the draft as the open notebook, with unsaved changes. Returns false if it is unreadable. */
    private boolean restoreDraft(DraftStore.Draft draft, String title) {
        try {
            Notebook nb = NotebookParser.parse(draft.json);
            if (title != null) nb.setTitle(title);
            draftVersion = changeVersion.incrementAndGet(); // already stored
            dirty.postValue(true);
            notebook.postValue(nb);
            message.postValue(getApplication().getString(R.string.draft_restored));
            return true;
        } catch (Exception e) {
            android.util.Log.e("NotebookViewer", "Draft is unreadable", e);
            return false;
        }
    }

    public LiveData<DraftStore.Draft> getDraftConflict() {
        return draftConflict;
    }

    /** Settles {@link #getDraftConflict()}: continue with the draft, or delete it. */
    public void resolveDraftConflict(boolean useDraft) {
        DraftStore.Draft draft = draftConflict.getValue();
        draftConflict.setValue(null);
        if (draft == null) return;
        if (useDraft) {
            String title = getTargetTitle();
            executor.execute(() -> restoreDraft(draft, title));
        } else {
            deleteDraft();
        }
    }

    private void deleteDraft() {
        String key = draftKey();
        if (key != null) executor.execute(() -> drafts.delete(key));
    }

    private void markDirty() {
        changeVersion.incrementAndGet();
        if (Looper.myLooper() == Looper.getMainLooper()) {
            dirty.setValue(true);
        } else {
            dirty.postValue(true);
        }
        mainHandler.removeCallbacks(draftTask);
        mainHandler.postDelayed(draftTask, DRAFT_DELAY_MS);
    }

    /** Stores unsaved changes as a draft, if there are any new ones. Call on the main thread. */
    public void saveDraftNow() {
        mainHandler.removeCallbacks(draftTask);
        Notebook nb = notebook.getValue();
        String key = draftKey();
        long version = changeVersion.get();
        if (executor.isShutdown() || nb == null || key == null || discarded || version == draftVersion
                || !Boolean.TRUE.equals(dirty.getValue())) {
            return;
        }
        executor.execute(() -> {
            if (savedVersion >= version) return; // saved to the file in the meantime
            try {
                drafts.save(key, fileHash, NotebookWriter.write(nb));
                draftVersion = version;
            } catch (Exception e) {
                android.util.Log.w("NotebookViewer", "Could not store the draft", e);
            }
        });
    }

    /** Drops the unsaved changes; the screen is about to close. */
    public void discardChanges() {
        discarded = true;
        mainHandler.removeCallbacks(draftTask);
        deleteDraft();
    }

    public void search(String query) {
        Notebook nb = notebook.getValue();
        if (query == null || query.trim().isEmpty() || nb == null) {
            searchMatches.setValue(new ArrayList<>());
            currentMatchIndex.setValue(-1);
            matchCountText.setValue("0/0");
            return;
        }

        String lowerQuery = query.toLowerCase();
        List<NotebookCell> cells = nb.getCells();
        List<Integer> matches = new ArrayList<>();

        for (int i = 0; i < cells.size(); i++) {
            NotebookCell cell = cells.get(i);
            if (cell.getSource() != null && cell.getSource().toLowerCase().contains(lowerQuery)) {
                matches.add(i);
            }
        }

        searchMatches.setValue(matches);
        if (!matches.isEmpty()) {
            currentMatchIndex.setValue(0);
            matchCountText.setValue("1/" + matches.size());
        } else {
            currentMatchIndex.setValue(-1);
            matchCountText.setValue("0/0");
        }
    }

    public int nextMatch() {
        List<Integer> matches = searchMatches.getValue();
        if (matches == null || matches.isEmpty()) return -1;

        int current = currentMatchIndex.getValue() != null ? currentMatchIndex.getValue() : -1;
        int next = (current + 1) % matches.size();
        currentMatchIndex.setValue(next);
        matchCountText.setValue((next + 1) + "/" + matches.size());
        return matches.get(next);
    }

    public int prevMatch() {
        List<Integer> matches = searchMatches.getValue();
        if (matches == null || matches.isEmpty()) return -1;

        int current = currentMatchIndex.getValue() != null ? currentMatchIndex.getValue() : 0;
        int prev = (current - 1 + matches.size()) % matches.size();
        currentMatchIndex.setValue(prev);
        matchCountText.setValue((prev + 1) + "/" + matches.size());
        return matches.get(prev);
    }

    public void clearSearch() {
        searchMatches.setValue(new ArrayList<>());
        currentMatchIndex.setValue(-1);
        matchCountText.setValue("0/0");
    }

    // ------------------------------------------------------------------ execution

    /** Queues one code cell for execution on the connected kernel (Termux or SSH). */
    public void runCell(int index) {
        runCells(Collections.singletonList(index), true);
    }

    /** Queues every code cell, in order; stops at the first error like Jupyter's "Run all". */
    public void runAll() {
        Notebook nb = notebook.getValue();
        if (nb == null) return;
        List<Integer> indices = new ArrayList<>();
        for (int i = 0; i < nb.getCells().size(); i++) {
            if (nb.getCells().get(i).isCode()) indices.add(i);
        }
        runCells(indices, true);
    }

    private void runCells(List<Integer> indices, boolean stopOnError) {
        Notebook nb = notebook.getValue();
        if (nb == null || indices.isEmpty()) return;
        cancelQueued = false;
        // Keep the cells, not their indices: cells may be added while these run.
        List<NotebookCell> cells = new ArrayList<>();
        for (int index : indices) {
            NotebookCell cell = nb.getCells().get(index);
            cells.add(cell);
            if (cell.getRunState() == NotebookCell.RunState.IDLE) {
                cell.setRunState(NotebookCell.RunState.QUEUED);
                markChanged(cell);
            }
        }
        runExecutor.execute(() -> {
            for (NotebookCell cell : cells) {
                if (cancelQueued) {
                    cell.setRunState(NotebookCell.RunState.IDLE);
                    markChanged(cell);
                    continue;
                }
                cell.setRunState(NotebookCell.RunState.RUNNING);
                markChanged(cell);
                boolean ok = executeCell(cell);
                cell.setRunState(NotebookCell.RunState.IDLE);
                markChanged(cell);
                if (!ok && stopOnError) {
                    cancelQueued = true;
                }
            }
        });
    }

    private boolean executeCell(NotebookCell cell) {
        try {
            JSONObject reply = KernelManager.get(getApplication()).execute(cell.getSource());
            List<CellOutput> outputs = new ArrayList<>();
            JSONArray array = reply.optJSONArray("outputs");
            if (array != null) {
                for (int i = 0; i < array.length(); i++) {
                    JSONObject out = array.optJSONObject(i);
                    if (out != null) outputs.add(NotebookParser.parseOutput(out));
                }
            }
            cell.setOutputs(outputs);
            cell.setExecutionCount(reply.has("execution_count") ? reply.optInt("execution_count") : null);
            cell.setModified(true);
            markDirty();
            return "ok".equals(reply.optString("status"));
        } catch (Exception e) {
            android.util.Log.w("NotebookViewer", "Cell execution failed", e);
            message.postValue("Run failed: " + (e.getMessage() != null ? e.getMessage() : e.toString()));
            return false;
        }
    }

    // ------------------------------------------------------------------ editing

    /** Replaces a cell's source after editing; outputs are kept, like in Jupyter. */
    public void updateCellSource(int index, String newSource) {
        Notebook nb = notebook.getValue();
        if (nb == null || index < 0 || index >= nb.getCells().size()) return;
        NotebookCell cell = nb.getCells().get(index);
        String source = newSource != null ? newSource : "";
        if (source.equals(cell.getSource())) return;
        cell.setSource(source);
        cell.setSourceModified(true);
        markDirty();
        markChanged(cell);
    }

    /**
     * Adds a code or markdown cell at {@code index}, moving the cells from there on down.
     * @return false if the cell could not be added (a message is shown).
     */
    public boolean insertCell(int index, boolean code, String source) {
        Notebook nb = notebook.getValue();
        if (nb == null || index < 0 || index > nb.getCells().size()) return false;
        if (nb.getNbformat() < 4) {
            message.setValue("Cells can only be added to nbformat 4 notebooks");
            return false;
        }
        try {
            insertCell(nb, index, NotebookWriter.newCell(nb, code, source));
            return true;
        } catch (JSONException e) {
            message.setValue("Could not add the cell: " + e.getMessage());
            return false;
        }
    }

    /**
     * Removes the cell at {@code index}.
     * @return the removed cell, for {@link #restoreCell}, or null if it could not be removed.
     */
    @Nullable
    public NotebookCell deleteCell(int index) {
        Notebook nb = notebook.getValue();
        if (nb == null || index < 0 || index >= nb.getCells().size()) return null;
        if (nb.getNbformat() < 4) {
            message.setValue("Cells can only be deleted from nbformat 4 notebooks");
            return null;
        }
        NotebookCell removed = nb.removeCell(index);
        removeSearchMatch(index);
        markDirty();
        notebook.setValue(nb);
        return removed;
    }

    /**
     * Puts a deleted cell back, with its outputs and metadata.
     * @return the index it was put at
     */
    public int restoreCell(int index, NotebookCell cell) {
        Notebook nb = notebook.getValue();
        if (nb == null) return -1;
        int at = Math.min(index, nb.getCells().size());
        insertCell(nb, at, cell);
        return at;
    }

    /** Drops a deleted cell from the search results and shifts the ones after it. */
    private void removeSearchMatch(int index) {
        List<Integer> matches = searchMatches.getValue();
        if (matches == null || matches.isEmpty()) return;
        int current = currentMatchIndex.getValue() != null ? currentMatchIndex.getValue() : 0;
        int at = matches.indexOf(index);
        if (at >= 0) {
            matches.remove(at);
            if (at < current) current--;
        }
        for (int i = 0; i < matches.size(); i++) {
            if (matches.get(i) > index) matches.set(i, matches.get(i) - 1);
        }
        current = Math.min(current, matches.size() - 1); // -1 when none are left
        currentMatchIndex.setValue(current);
        matchCountText.setValue((current + 1) + "/" + matches.size());
    }

    private void insertCell(Notebook nb, int index, NotebookCell cell) {
        nb.insertCell(index, cell);
        // Keep the current search results pointing at the same cells.
        List<Integer> matches = searchMatches.getValue();
        if (matches != null) {
            for (int i = 0; i < matches.size(); i++) {
                if (matches.get(i) >= index) matches.set(i, matches.get(i) + 1);
            }
        }
        markDirty();
        notebook.setValue(nb);
    }

    /** Interrupts the running cell and drops the queued ones. */
    public void interrupt() {
        cancelQueued = true;
        KernelManager.get(getApplication()).interrupt();
    }

    private void markChanged(NotebookCell cell) {
        changedCells.add(cell);
        synchronized (this) {
            cellsChanged.postValue(++changeCounter);
        }
    }

    // ------------------------------------------------------------------ saving

    /** Like {@link #save}, and makes {@code uri} the file that later saves write to. */
    public void saveAs(Uri uri, String title, @Nullable Runnable onSuccess) {
        save(uri, () -> {
            setTarget(uri, null, title);
            Notebook nb = notebook.getValue();
            if (nb != null) {
                nb.setTitle(title);
                notebook.setValue(nb);
            }
            if (onSuccess != null) onSuccess.run();
        });
    }

    /** Writes the notebook (with executed outputs) to {@code uri}. */
    public void save(Uri uri, @Nullable Runnable onSuccess) {
        Notebook nb = notebook.getValue();
        if (nb == null || uri == null) {
            message.setValue("Could not save: the notebook is not loaded");
            return;
        }
        saving.setValue(true);
        String draftKey = draftKey();
        executor.execute(() -> {
            try {
                long version = changeVersion.get();
                List<NotebookCell> saved = nb.getCells();
                byte[] json = NotebookWriter.write(nb).getBytes(StandardCharsets.UTF_8);
                try (OutputStream os = getApplication().getContentResolver().openOutputStream(uri, "wt")) {
                    if (os == null) throw new IllegalStateException("Could not open the file for writing");
                    os.write(json);
                }
                for (NotebookCell cell : saved) {
                    if (cell.isModified() || cell.isSourceModified()) {
                        cell.setRawJson(NotebookWriter.cellJson(cell));
                        cell.setModified(false);
                        cell.setSourceModified(false);
                    }
                }
                fileHash = DraftStore.hash(json);
                savedVersion = version;
                if (draftKey != null) drafts.delete(draftKey);
                drafts.delete(uri.toString()); // of a notebook this one replaced (Save As)
                // Still unsaved if something was changed while writing.
                dirty.postValue(changeVersion.get() != version);
                message.postValue("Notebook saved");
                if (onSuccess != null) {
                    new android.os.Handler(android.os.Looper.getMainLooper()).post(onSuccess);
                }
            } catch (Exception e) {
                android.util.Log.e("NotebookViewer", "Save failed", e);
                message.postValue("Could not save: " + (e.getMessage() != null ? e.getMessage() : e.toString()));
            } finally {
                saving.postValue(false);
            }
        });
    }

    @Override
    protected void onCleared() {
        super.onCleared();
        saveDraftNow();
        executor.shutdown();
        runExecutor.shutdown();
    }
}
