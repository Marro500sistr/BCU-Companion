package companion.model;

import java.util.regex.*;

/** Versión de core de BCU ("0.7.18.1"). Mismo criterio que Data.getVer de BCU: números separados, comparados por posición. Dato puro. */
public final class CoreVersion implements Comparable<CoreVersion> {
    public static final CoreVersion UNKNOWN = new CoreVersion(new int[0]);
    private static final Pattern NUM = Pattern.compile("\\d+");

    private final int[] parts;
    private CoreVersion(int[] parts) { this.parts = parts; }

    public static CoreVersion parse(String s) {
        if (s == null) return UNKNOWN;
        Matcher m = NUM.matcher(s);
        int[] tmp = new int[16]; int n = 0;
        while (m.find() && n < tmp.length) {
            try { tmp[n++] = Integer.parseInt(m.group()); } catch (NumberFormatException e) { return UNKNOWN; }
        }
        return n == 0 ? UNKNOWN : new CoreVersion(java.util.Arrays.copyOf(tmp, n));
    }

    public boolean isKnown() { return parts.length > 0; }

    @Override public int compareTo(CoreVersion o) {
        for (int i = 0; i < Math.max(parts.length, o.parts.length); i++) {
            int a = i < parts.length ? parts[i] : 0, b = i < o.parts.length ? o.parts[i] : 0;
            if (a != b) return Integer.compare(a, b);
        }
        return 0;
    }

    @Override public boolean equals(Object o) { return o instanceof CoreVersion && compareTo((CoreVersion) o) == 0; }
    @Override public int hashCode() { int h = 0; for (int p : parts) h = h * 31 + p; return h; }

    @Override public String toString() {
        if (!isKnown()) return "?";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < parts.length; i++) sb.append(i == 0 ? "" : ".").append(parts[i]);
        return sb.toString();
    }
}
