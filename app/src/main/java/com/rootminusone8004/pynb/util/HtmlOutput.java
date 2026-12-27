package com.rootminusone8004.pynb.util;

import java.util.regex.Pattern;

/** What can be shown of an HTML output without running scripts or using the network. */
public final class HtmlOutput {

    private static final Pattern BLOCKED = Pattern.compile(
            "<(script|iframe|object|embed)\\b|\\bsrc\\s*=\\s*[\"']?\\s*(https?:)?//", Pattern.CASE_INSENSITIVE);
    private static final Pattern INVISIBLE = Pattern.compile(
            "<!--.*?-->|<(script|style|head|iframe|object)\\b.*?</\\1\\s*>", Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
    private static final Pattern VISIBLE_TAG = Pattern.compile(
            "<(img|svg|table|hr|progress|meter|input|button)\\b", Pattern.CASE_INSENSITIVE);

    private HtmlOutput() {
    }

    /** True if the output has scripts, embedded pages or web content, which pynb doesn't load. */
    public static boolean hasBlockedParts(String html) {
        return BLOCKED.matcher(html).find();
    }

    /** False if nothing would be visible, as for charts that are drawn by a script. */
    public static boolean hasVisibleParts(String html) {
        String rest = INVISIBLE.matcher(html).replaceAll("");
        if (VISIBLE_TAG.matcher(rest).find()) return true;
        return !rest.replaceAll("<[^>]*>", "").replace("&nbsp;", "").trim().isEmpty();
    }
}
