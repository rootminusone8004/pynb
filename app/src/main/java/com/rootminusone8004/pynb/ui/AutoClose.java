package com.rootminusone8004.pynb.ui;

import com.rootminusone8004.pynb.parser.PythonScanner;
import com.rootminusone8004.pynb.parser.PythonScanner.Context;

/** Decides which closing bracket or quote to add after a typed opening one. */
final class AutoClose {

    private AutoClose() {
    }

    /** The closer that belongs to an opening bracket or a quote, or 0. */
    static char closerOf(char opener) {
        switch (opener) {
            case '(': return ')';
            case '[': return ']';
            case '{': return '}';
            case '"': case '\'': return opener;
            default: return 0;
        }
    }

    /** The closer to add after the character just typed at {@code at}, or 0 for none. */
    static char closerFor(CharSequence text, int at) {
        char typed = text.charAt(at);
        char closer = closerOf(typed);
        if (closer == 0) return 0;

        // Only in front of a gap: "(" typed before a word most likely wraps that word.
        if (at + 1 < text.length()) {
            char next = text.charAt(at + 1);
            if (!Character.isWhitespace(next) && ")]}\"',:;".indexOf(next) < 0) return 0;
        }

        Context context = PythonScanner.contextAtEnd(text.subSequence(0, at).toString());
        if (context == Context.FORMATTED_STRING) return typed == '{' ? closer : 0;
        if (context != Context.CODE) return 0;
        // The third quote of """ is not a new string.
        return closer == typed && at > 0 && text.charAt(at - 1) == typed ? 0 : closer;
    }
}
