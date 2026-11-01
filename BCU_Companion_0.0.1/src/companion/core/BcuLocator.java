package companion.core;

import companion.core.compat.BcuInstall;
import java.io.File;
import java.util.*;
import java.util.regex.*;

/** Encuentra el BCU instalado: el jar MÁS NUEVO (por número de versión, no por orden alfabético) y sus carpetas. */
public final class BcuLocator {
    private static final Pattern JAR = Pattern.compile("(?i)^BCU-(\\d+(?:-\\d+)*)\\.jar$");

    /** Versión de BCU contra la que se compila BCUHook.jar (usa API que no existe en jars anteriores). */
    public static final int[] HOOK_MIN = {0, 5, 8, 8};

    private final File bcuDir;
    public BcuLocator(File bcuDir) { this.bcuDir = bcuDir; }

    public File dir()       { return bcuDir; }
    public File workspace() { return new File(bcuDir, "workspace"); }
    public File packs()     { return new File(bcuDir, "packs"); }

    /** Todos los BCU-*.jar, del más nuevo al más antiguo. */
    public List<File> jars() {
        File[] fs = bcuDir.listFiles((d, n) -> JAR.matcher(n).matches());
        List<File> l = fs == null ? new ArrayList<File>() : new ArrayList<>(Arrays.asList(fs));
        l.sort((a, b) -> compare(version(b), version(a)));
        return l;
    }

    /** Jar por defecto: el de core más nuevo. */
    public File jar() { List<BcuInstall> l = installs(); return l.isEmpty() ? null : l.get(0).jar; }

    /** Cada BCU-*.jar con el core que trae dentro, del más nuevo al más antiguo (por core; si no se conoce, por nombre). */
    public List<BcuInstall> installs() {
        List<BcuInstall> l = new ArrayList<>();
        for (File f : jars()) l.add(new BcuInstall(f));
        l.sort((a, b) -> a.core.isKnown() && b.core.isKnown() && a.core.compareTo(b.core) != 0
                ? b.core.compareTo(a.core) : compare(b.jarVersion, a.jarVersion));
        return l;
    }

    /** "BCU-0-5-8-8.jar" → [0,5,8,8]. */
    public static int[] version(File jar) {
        Matcher m = JAR.matcher(jar.getName());
        if (!m.matches()) return new int[0];
        String[] p = m.group(1).split("-");
        int[] v = new int[p.length];
        for (int i = 0; i < p.length; i++) v[i] = Integer.parseInt(p[i]);
        return v;
    }

    /** true si el jar es de versión >= min. */
    public static boolean atLeast(File jar, int[] min) { return compare(version(jar), min) >= 0; }

    public static String versionLabel(File jar) { return jar == null ? "?" : jar.getName().replaceAll("(?i)^BCU-|\\.jar$", ""); }

    private static int compare(int[] a, int[] b) {
        for (int i = 0; i < Math.max(a.length, b.length); i++) {
            int x = i < a.length ? a[i] : 0, y = i < b.length ? b[i] : 0;
            if (x != y) return Integer.compare(x, y);
        }
        return 0;
    }
}
