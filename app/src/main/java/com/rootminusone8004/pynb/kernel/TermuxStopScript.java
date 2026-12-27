package com.rootminusone8004.pynb.kernel;

/**
 * Shell script that ends every pynb kernel running in Termux, including ones the app has lost
 * track of (e.g. after its data was cleared).
 *
 * <p>Kernels are started with {@code python -c <pynb_kernel.py>}, so they are recognized by a
 * piece of that file in their command line. No other process is touched.</p>
 */
final class TermuxStopScript {

    /** Text from pynb_kernel.py, in every version of it. */
    static final String MARKER = "usage: pynb_kernel --port";
    private static final String RESULT_PREFIX = "PYNB_STOPPED ";

    private TermuxStopScript() {
    }

    static String script() {
        // The marker is split so that this script's own command line does not match.
        String splitMarker = MARKER.replace("kernel", "ker''nel");
        return "is_kernel() {\n"
                + "  tr '\\0' '\\n' < \"/proc/$1/cmdline\" 2>/dev/null | grep -qF '" + splitMarker + "'\n"
                + "}\n"
                + "found=''\n"
                + "count=0\n"
                + "for p in /proc/[0-9]*; do\n"
                + "  pid=${p#/proc/}\n"
                + "  if is_kernel \"$pid\" && kill \"$pid\" 2>/dev/null; then\n"
                + "    found=\"$found $pid\"\n"
                + "    count=$((count+1))\n"
                + "  fi\n"
                + "done\n"
                + "if [ $count -gt 0 ]; then\n"
                + "  sleep 1\n"
                + "  for pid in $found; do\n"
                + "    if is_kernel \"$pid\"; then kill -9 \"$pid\" 2>/dev/null; fi\n"
                + "  done\n"
                + "fi\n"
                + "echo \"" + RESULT_PREFIX + "$count\"\n";
    }

    /** The number of kernels stopped, or -1 if the script did not finish. */
    static int parseCount(String stdout) {
        int at = stdout == null ? -1 : stdout.indexOf(RESULT_PREFIX);
        if (at < 0) return -1;
        try {
            return Integer.parseInt(stdout.substring(at + RESULT_PREFIX.length()).trim());
        } catch (NumberFormatException e) {
            return -1;
        }
    }
}
