package com.rootminusone8004.pynb.util;

import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.drawable.BitmapDrawable;
import android.net.Uri;
import android.util.Base64;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.rootminusone8004.pynb.model.NotebookCell;

import java.util.Collection;
import java.util.Collections;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import io.noties.markwon.AbstractMarkwonPlugin;
import io.noties.markwon.MarkwonConfiguration;
import io.noties.markwon.MarkwonPlugin;
import io.noties.markwon.image.ImageItem;
import io.noties.markwon.image.SchemeHandler;
import io.noties.markwon.image.destination.ImageDestinationProcessor;

/**
 * Shows pictures pasted into Markdown cells: {@code ![](attachment:image.png)}, with the data
 * stored in the cell itself.
 */
public final class AttachmentImages {

    private static final String SCHEME = "attachment";
    private static final int MAX_SIZE_PX = 2048;

    /** Base64 data by the address the picture gets while rendering, which is unique per cell. */
    private final Map<String, String> data = new ConcurrentHashMap<>();
    private NotebookCell cell;

    /** The cell whose Markdown is rendered next; attachment names only mean something in their cell. */
    public void setCell(@Nullable NotebookCell cell) {
        this.cell = cell;
    }

    public void clear() {
        data.clear();
    }

    /** True if {@code destination} (of rendered Markdown) is an attachment that can be shown. */
    public boolean isAvailable(String destination) {
        return data.containsKey(destination);
    }

    @NonNull
    public MarkwonPlugin createPlugin() {
        return new AbstractMarkwonPlugin() {
            @Override
            public void configureConfiguration(@NonNull MarkwonConfiguration.Builder builder) {
                builder.imageDestinationProcessor(new ImageDestinationProcessor() {
                    @NonNull
                    @Override
                    public String process(@NonNull String destination) {
                        return resolve(destination);
                    }
                });
            }
        };
    }

    private String resolve(String destination) {
        String prefix = SCHEME + ":";
        if (cell == null || !destination.startsWith(prefix)) return destination;
        String name = destination.substring(prefix.length());
        String base64 = cell.getAttachedImage(name);
        if (base64 == null) return destination;
        String address = prefix + System.identityHashCode(cell) + "/" + name;
        data.put(address, base64);
        return address;
    }

    @NonNull
    public SchemeHandler createSchemeHandler() {
        return new SchemeHandler() {
            @NonNull
            @Override
            public ImageItem handle(@NonNull String raw, @NonNull Uri uri) {
                String base64 = data.get(raw);
                Bitmap bitmap = base64 != null ? decode(Base64.decode(base64, Base64.DEFAULT)) : null;
                if (bitmap == null) throw new IllegalStateException("Attachment can't be shown: " + raw);
                return ImageItem.withResult(new BitmapDrawable(Resources.getSystem(), bitmap));
            }

            @NonNull
            @Override
            public Collection<String> supportedSchemes() {
                return Collections.singleton(SCHEME);
            }
        };
    }

    /** Decodes a picture, scaled down if it is much larger than a screen (e.g. a pasted photo). */
    @Nullable
    private static Bitmap decode(byte[] bytes) {
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(bytes, 0, bytes.length, options);
        options.inJustDecodeBounds = false;
        options.inSampleSize = 1;
        while (Math.max(options.outWidth, options.outHeight) / options.inSampleSize > MAX_SIZE_PX) {
            options.inSampleSize *= 2;
        }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.length, options);
    }
}
