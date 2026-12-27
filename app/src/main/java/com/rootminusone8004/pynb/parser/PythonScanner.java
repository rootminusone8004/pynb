package com.rootminusone8004.pynb.parser;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Finds the strings and comments in Python code, so that everything else can be treated as code.
 *
 * <p>Expressions in the {@code {}} of f-strings (and of {@code "...".format()} strings) are not
 * part of the string tokens: they count as code, with a {@link Kind#BRACE} token at each end.
 * Works on incomplete code, as it is while typing.</p>
 */
public final class PythonScanner {

    public enum Kind { STRING, COMMENT, BRACE }

    /** What a character typed at the end of some code would be part of. */
    public enum Context { CODE, STRING, FORMATTED_STRING, COMMENT }

    public static final class Token {
        public final Kind kind;
        public final int start;
        public final int end;
        /** False if the string was not closed where this token ends. */
        final boolean closed;
        final boolean formatted;

        Token(Kind kind, int start, int end, boolean closed, boolean formatted) {
            this.kind = kind;
            this.start = start;
            this.end = end;
            this.closed = closed;
            this.formatted = formatted;
        }
    }

    /** Stands in for masked characters: neither a word character nor whitespace. */
    private static final char MASK = '\u0001';
    private static final int MAX_NESTING = 5;
    private static final Pattern FORMAT_CALL = Pattern.compile("\\s*\\.\\s*format\\s*\\(");

    private final String code;
    private final int n;
    private final List<Token> tokens = new ArrayList<>();

    private PythonScanner(String code) {
        this.code = code;
        this.n = code.length();
    }

    /** The strings, comments and f-string braces of {@code code}, in order. */
    public static List<Token> scan(String code) {
        PythonScanner scanner = new PythonScanner(code);
        scanner.scanCode();
        return scanner.tokens;
    }

    /** {@code code} with every token blanked out; offsets stay the same. */
    public static String maskTokens(String code, List<Token> tokens) {
        StringBuilder sb = new StringBuilder(code);
        for (Token token : tokens) {
            for (int i = token.start; i < token.end; i++) {
                if (code.charAt(i) != '\n') sb.setCharAt(i, MASK);
            }
        }
        return sb.toString();
    }

    public static Context contextAtEnd(String code) {
        List<Token> tokens = scan(code);
        Token last = tokens.isEmpty() ? null : tokens.get(tokens.size() - 1);
        if (last == null || last.closed || last.end != code.length()) return Context.CODE;
        if (last.kind == Kind.COMMENT) return Context.COMMENT;
        return last.formatted ? Context.FORMATTED_STRING : Context.STRING;
    }

    private void scanCode() {
        int i = 0;
        while (i < n) {
            char c = code.charAt(i);
            if (c == '#') {
                int end = code.indexOf('\n', i);
                if (end < 0) end = n;
                tokens.add(new Token(Kind.COMMENT, i, end, false, false));
                i = end;
            } else {
                i = codeItem(i, 0);
            }
        }
    }

    /** Skips the word, string or single character at {@code i}. */
    private int codeItem(int i, int nesting) {
        char c = code.charAt(i);
        if (isQuote(c)) return string(i, i, nesting);
        if (!Character.isJavaIdentifierPart(c)) return i + 1;
        int end = i + 1;
        while (end < n && Character.isJavaIdentifierPart(code.charAt(end))) end++;
        if (end < n && isQuote(code.charAt(end)) && isStringPrefix(code.substring(i, end))) {
            return string(i, end, nesting);
        }
        return end;
    }

    private static boolean isQuote(char c) {
        return c == '"' || c == '\'';
    }

    static boolean isStringPrefix(String word) {
        switch (word.toLowerCase(java.util.Locale.ROOT)) {
            case "r": case "b": case "u": case "f": case "t":
            case "rb": case "br": case "rf": case "fr": case "rt": case "tr":
                return true;
            default:
                return false;
        }
    }

    /** Scans the string whose prefix starts at {@code start} and quote at {@code q}; returns its end. */
    private int string(int start, int q, int nesting) {
        String prefix = code.substring(start, q).toLowerCase(java.util.Locale.ROOT);
        boolean raw = prefix.indexOf('r') >= 0;
        String quote = code.substring(q, q + 1);
        if (code.startsWith(quote + quote + quote, q)) quote = quote + quote + quote;
        boolean multiline = quote.length() == 3;
        boolean fString = prefix.indexOf('f') >= 0 || prefix.indexOf('t') >= 0;
        boolean fields = nesting < MAX_NESTING
                && (fString || (prefix.indexOf('b') < 0 && isFormatCall(q + quote.length(), quote)));

        int segment = start;
        int i = q + quote.length();
        while (i < n) {
            char c = code.charAt(i);
            if (code.startsWith(quote, i)) {
                addString(segment, i + quote.length(), true, fString);
                return i + quote.length();
            }
            if (c == '\n' && !multiline) break;
            if (c == '\\') {
                i = escape(i, raw);
            } else if (fields && c == '{' && !code.startsWith("{{", i)) {
                addString(segment, i, false, fString);
                int mark = tokens.size();
                int end = field(i, quote, fString, nesting);
                if (end < 0) {
                    // Never closed: end the expression at the string's own closing quote instead.
                    while (tokens.size() > mark) tokens.remove(tokens.size() - 1);
                    end = unclosedField(i, quote, nesting);
                }
                segment = i = end;
            } else {
                i += fields && (c == '{') ? 2 : 1;
            }
        }
        i = Math.min(i, n);
        addString(segment, i, false, fString);
        return i;
    }

    private int escape(int i, boolean raw) {
        if (code.startsWith("\\{", i)) return i + 1;
        if (!raw && code.startsWith("\\N{", i)) { // \N{LATIN SMALL LETTER A}
            int end = i + 3;
            while (end < n && (Character.isLetterOrDigit(code.charAt(end))
                    || code.charAt(end) == ' ' || code.charAt(end) == '-')) end++;
            return end < n && code.charAt(end) == '}' ? end + 1 : end;
        }
        return i + 2;
    }

    /** True if the string whose text starts at {@code i} is followed by {@code .format(}. */
    private boolean isFormatCall(int i, String quote) {
        while (i < n && !code.startsWith(quote, i)) {
            char c = code.charAt(i);
            if (c == '\n' && quote.length() == 1) return false;
            i += c == '\\' ? 2 : 1;
        }
        return i < n && FORMAT_CALL.matcher(code).region(i + quote.length(), n).lookingAt();
    }

    /**
     * Scans the replacement field at {@code open}; returns the index after its closing brace, or
     * -1 if it has none.
     *
     * @param nestedQuotes whether the expression may reuse the string's own quotes (Python 3.12)
     */
    private int field(int open, String quote, boolean nestedQuotes, int nesting) {
        tokens.add(new Token(Kind.BRACE, open, open + 1, true, true));
        int depth = 0;
        int i = open + 1;
        while (i < n) {
            char c = code.charAt(i);
            if (c == '\n' && quote.length() == 1) return -1;
            if (!nestedQuotes && code.startsWith(quote, i)) return -1;
            if (depth == 0 && c == '}') {
                tokens.add(new Token(Kind.BRACE, i, i + 1, true, true));
                return i + 1;
            }
            if (depth == 0 && (c == ':' || (c == '!' && !code.startsWith("!=", i)))) {
                return formatSpec(i, quote, nestedQuotes, nesting);
            }
            if (c == '(' || c == '[' || c == '{') depth++;
            if ((c == ')' || c == ']' || c == '}') && depth > 0) depth--;
            i = codeItem(i, nesting + 1);
        }
        return -1;
    }

    /** The {@code !r} and {@code :>10} part of a field, which may contain fields itself. */
    private int formatSpec(int start, String quote, boolean nestedQuotes, int nesting) {
        int segment = start;
        int i = start;
        while (i < n) {
            char c = code.charAt(i);
            if (code.startsWith(quote, i) || (c == '\n' && quote.length() == 1)) return -1;
            if (c == '}') {
                addString(segment, i, true, true);
                tokens.add(new Token(Kind.BRACE, i, i + 1, true, true));
                return i + 1;
            }
            if (c == '{' && nesting < MAX_NESTING) {
                addString(segment, i, true, true);
                i = field(i, quote, nestedQuotes, nesting + 1);
                if (i < 0) return -1;
                segment = i;
            } else {
                i++;
            }
        }
        return -1;
    }

    /** A field still being typed: code up to the string's closing quote or the end of the line. */
    private int unclosedField(int open, String quote, int nesting) {
        tokens.add(new Token(Kind.BRACE, open, open + 1, true, true));
        int i = open + 1;
        while (i < n && !code.startsWith(quote, i)
                && !(code.charAt(i) == '\n' && quote.length() == 1)) {
            i = codeItem(i, nesting + 1);
        }
        return i;
    }

    private void addString(int start, int end, boolean closed, boolean formatted) {
        if (end > start) tokens.add(new Token(Kind.STRING, start, end, closed, formatted));
    }
}
