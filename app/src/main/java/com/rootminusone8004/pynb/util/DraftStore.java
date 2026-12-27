package com.rootminusone8004.pynb.util;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/**
 * Keeps unsaved notebooks in the app's private storage, one draft per opened file, so they
 * survive Android ending the app.
 *
 * <p>A draft file holds the hash of the notebook file it is based on, a newline, and the
 * notebook as .ipynb text.</p>
 */
public final class DraftStore {

    /** An unsaved version of a notebook. */
    public static final class Draft {
        /** {@link #hash} of the file's content the changes were made to. */
        public final String baseHash;
        public final String json;
        public final long savedAt;

        Draft(String baseHash, String json, long savedAt) {
            this.baseHash = baseHash;
            this.json = json;
            this.savedAt = savedAt;
        }
    }

    private static final String SUFFIX = ".draft";

    private final File dir;

    public DraftStore(File dir) {
        this.dir = dir;
    }

    /** @param target what identifies the notebook, e.g. its URI */
    public void save(String target, String baseHash, String json) throws IOException {
        if (!dir.isDirectory() && !dir.mkdirs()) throw new IOException("Could not create " + dir);
        File file = fileFor(target);
        File temp = new File(dir, file.getName() + ".tmp");
        // Replace the old draft only once the new one is complete.
        try (FileOutputStream out = new FileOutputStream(temp)) {
            out.write((baseHash + "\n").getBytes(StandardCharsets.UTF_8));
            out.write(json.getBytes(StandardCharsets.UTF_8));
            out.getFD().sync();
        }
        if (!temp.renameTo(file)) throw new IOException("Could not write " + file);
    }

    /** The draft for {@code target}, or null if there is none. */
    public Draft load(String target) throws IOException {
        File file = fileFor(target);
        if (!file.isFile()) return null;
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (InputStream in = new FileInputStream(file)) {
            byte[] buf = new byte[16384];
            int n;
            while ((n = in.read(buf)) != -1) out.write(buf, 0, n);
        }
        String text = out.toString(StandardCharsets.UTF_8.name());
        int newline = text.indexOf('\n');
        if (newline < 0) return null;
        return new Draft(text.substring(0, newline), text.substring(newline + 1), file.lastModified());
    }

    public void delete(String target) {
        fileFor(target).delete();
    }

    /** Deletes drafts not touched since {@code time}, e.g. of notebooks that no longer exist. */
    public void deleteOlderThan(long time) {
        File[] files = dir.listFiles();
        if (files == null) return;
        for (File file : files) {
            if (file.lastModified() < time) file.delete();
        }
    }

    private File fileFor(String target) {
        return new File(dir, hash(target.getBytes(StandardCharsets.UTF_8)) + SUFFIX);
    }

    public static MessageDigest newDigest() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e); // every Android version has it
        }
    }

    public static String hash(byte[] content) {
        return toHex(newDigest().digest(content));
    }

    public static String toHex(byte[] bytes) {
        StringBuilder sb = new StringBuilder();
        for (byte b : bytes) {
            sb.append(Character.forDigit((b >> 4) & 0xF, 16)).append(Character.forDigit(b & 0xF, 16));
        }
        return sb.toString();
    }
}
