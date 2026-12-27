package com.rootminusone8004.pynb.util;

import android.net.Uri;
import android.text.Spanned;

import androidx.annotation.NonNull;

import java.util.Arrays;
import java.util.Collection;
import java.util.Set;
import java.util.TreeSet;

import io.noties.markwon.image.AsyncDrawableSpan;
import io.noties.markwon.image.ImageItem;
import io.noties.markwon.image.ImagesPlugin;
import io.noties.markwon.image.SchemeHandler;
import io.noties.markwon.image.network.NetworkSchemeHandler;

/**
 * Keeps Markdown pictures on web servers from loading until the user allows it: fetching one
 * tells its server that the notebook was opened, and from which address.
 */
public final class RemoteImages {

    private volatile boolean allowed = false;

    public void setAllowed(boolean allowed) {
        this.allowed = allowed;
    }

    public boolean isAllowed() {
        return allowed;
    }

    /** Markwon's image support, with every web request going through this class. */
    @NonNull
    public ImagesPlugin createPlugin(@NonNull SchemeHandler attachments) {
        return ImagesPlugin.create(plugin -> plugin
                .addSchemeHandler(attachments)
                .addSchemeHandler(new GuardedHandler()) // replaces the default http(s) handler
                .errorHandler((url, throwable) -> null)); // the alt text is shown instead
    }

    /** The servers that the pictures in rendered Markdown would be loaded from. */
    @NonNull
    public static Set<String> hosts(@NonNull Spanned markdown) {
        Set<String> hosts = new TreeSet<>();
        for (AsyncDrawableSpan span : markdown.getSpans(0, markdown.length(), AsyncDrawableSpan.class)) {
            Uri uri = Uri.parse(span.getDrawable().getDestination());
            // Plain http is blocked by network_security_config, so there is no use in offering it.
            if ("https".equalsIgnoreCase(uri.getScheme()) && uri.getHost() != null) hosts.add(uri.getHost());
        }
        return hosts;
    }

    /** The addresses of pictures in rendered Markdown that can't be loaded, e.g. of linked files. */
    @NonNull
    public static Set<String> unsupported(@NonNull Spanned markdown, @NonNull AttachmentImages attachments) {
        Set<String> out = new TreeSet<>();
        for (AsyncDrawableSpan span : markdown.getSpans(0, markdown.length(), AsyncDrawableSpan.class)) {
            String destination = span.getDrawable().getDestination();
            String scheme = Uri.parse(destination).getScheme();
            if ("https".equals(scheme) || "data".equals(scheme) || attachments.isAvailable(destination)) continue;
            out.add(destination);
        }
        return out;
    }

    private final class GuardedHandler extends SchemeHandler {
        private final SchemeHandler network = NetworkSchemeHandler.create();

        @NonNull
        @Override
        public ImageItem handle(@NonNull String raw, @NonNull Uri uri) {
            if (!allowed) throw new IllegalStateException("Loading remote pictures is not allowed");
            return network.handle(raw, uri);
        }

        @NonNull
        @Override
        public Collection<String> supportedSchemes() {
            return Arrays.asList(NetworkSchemeHandler.SCHEME_HTTP, NetworkSchemeHandler.SCHEME_HTTPS);
        }
    }
}
