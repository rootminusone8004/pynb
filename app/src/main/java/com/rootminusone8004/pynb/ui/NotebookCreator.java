package com.rootminusone8004.pynb.ui;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.provider.DocumentsContract;
import android.util.Log;
import android.widget.Toast;

import androidx.activity.ComponentActivity;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContract;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.rootminusone8004.pynb.R;
import com.rootminusone8004.pynb.parser.NotebookWriter;
import com.rootminusone8004.pynb.util.FileUtils;

import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

/**
 * Asks where to create a notebook, writes a blank .ipynb there and opens it.
 * Must be created before its activity is started (e.g. as a field).
 */
final class NotebookCreator {

    private static final int GRANT_FLAGS =
            Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION;

    private final ComponentActivity activity;
    private final Runnable onCreated;
    private final ActivityResultLauncher<Uri> launcher;

    /** @param onCreated runs on the main thread once the file has been written */
    NotebookCreator(@NonNull ComponentActivity activity, @NonNull Runnable onCreated) {
        this.activity = activity;
        this.onCreated = onCreated;
        this.launcher = activity.registerForActivityResult(new CreateNotebookContract(), uri -> {
            if (uri != null) create(uri);
        });
    }

    /** @param folder folder the system dialog should start in, or null for its default */
    void launch(@Nullable Uri folder) {
        launcher.launch(folder);
    }

    private void create(Uri uri) {
        try {
            activity.getContentResolver().takePersistableUriPermission(uri, GRANT_FLAGS);
        } catch (SecurityException ignored) {
            // Not every provider offers lasting access; the notebook still opens now.
        }
        // Off the main thread: the file may belong to a slow (cloud) provider.
        new Thread(() -> {
            try (OutputStream os = activity.getContentResolver().openOutputStream(uri, "wt")) {
                if (os == null) throw new IllegalStateException("Could not open the file for writing");
                os.write(NotebookWriter.blankNotebook().getBytes(StandardCharsets.UTF_8));
            } catch (Exception e) {
                Log.e("NotebookCreator", "Could not create notebook", e);
                String reason = e.getMessage() != null ? e.getMessage() : e.toString();
                activity.runOnUiThread(() -> Toast.makeText(activity,
                        activity.getString(R.string.new_notebook_failed, reason), Toast.LENGTH_LONG).show());
                return;
            }
            String name = FileUtils.getFileName(activity, uri);
            activity.runOnUiThread(() -> {
                onCreated.run();
                open(uri, name);
            });
        }, "create-notebook").start();
    }

    private void open(Uri uri, String name) {
        Intent intent = new Intent(activity, NotebookViewerActivity.class);
        intent.setData(uri);
        intent.putExtra(NotebookViewerActivity.EXTRA_URI_STRING, uri.toString());
        intent.putExtra(NotebookViewerActivity.EXTRA_TITLE, name);
        intent.addFlags(GRANT_FLAGS);
        activity.startActivity(intent);
    }

    /** Like {@code CreateDocument}, but can start in a given folder. */
    private static final class CreateNotebookContract extends ActivityResultContract<Uri, Uri> {
        @NonNull
        @Override
        public Intent createIntent(@NonNull Context context, @Nullable Uri folder) {
            Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT)
                    .addCategory(Intent.CATEGORY_OPENABLE)
                    .setType("application/x-ipynb+json")
                    .putExtra(Intent.EXTRA_TITLE, "Untitled.ipynb");
            if (folder != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                // The picker wants a plain document URI, not one inside an opened folder tree.
                intent.putExtra(DocumentsContract.EXTRA_INITIAL_URI, DocumentsContract.buildDocumentUri(
                        folder.getAuthority(), DocumentsContract.getDocumentId(folder)));
            }
            return intent;
        }

        @Override
        public Uri parseResult(int resultCode, @Nullable Intent intent) {
            return resultCode == Activity.RESULT_OK && intent != null ? intent.getData() : null;
        }
    }
}
