package companion.core;

import companion.model.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;

/**
 * Requisitos de evolución de los gatos ORIGINALES (pack 000000) a partir de unitbuy.csv (fila = id de la unidad, mismas columnas que PackPack):
 *   col 22 nivel de la 1ª evolución | col 25 nivel de la forma verdadera (-1 = no tiene) | col 26 nivel de la forma definitiva (-1 = no tiene)
 *   forma verdadera: XP col 27, materiales = pares (item, cantidad) desde col 28 | forma definitiva: XP col 38, materiales desde col 39
 * El Companion trae su propio unitbuy.csv dentro del jar; se puede reemplazar por el de tu BCU (org/data) o por game_data/unitbuy.csv.
 * Los gatos custom se editan a mano.
 */
public final class EvoImport {
    private File csv;                       // null = se usa el unitbuy.csv incluido en el jar
    private final File bcuDir, root, pathFile;
    private final MaterialService mats;
    private List<String[]> rows;

    public EvoImport(File bcuDir, File root, MaterialService mats) {
        this.bcuDir = bcuDir; this.root = root; this.mats = mats; this.pathFile = new File(root, "unitbuy_path.txt");
        csv = locate();
    }

    /** Orden: archivo elegido a mano, game_data/unitbuy.csv, org/data/unitbuy.csv de BCU; si no hay ninguno, el incluido en el jar. */
    private File locate() {
        try {
            if (pathFile.isFile()) { File f = new File(new String(Files.readAllBytes(pathFile.toPath()), StandardCharsets.UTF_8).trim()); if (f.isFile()) return f; }
        } catch (Exception ignored) { }
        File a = new File(root, "unitbuy.csv"), b = new File(bcuDir, "org/data/unitbuy.csv");
        return a.isFile() ? a : b.isFile() ? b : null;
    }

    /** Usa este unitbuy.csv (elegido a mano) y lo recuerda para los próximos arranques. */
    public synchronized boolean setCsv(File f) {
        csv = f; rows = null;
        try { Files.write(pathFile.toPath(), f.getAbsolutePath().getBytes(StandardCharsets.UTF_8)); } catch (Exception ignored) { }
        return available();
    }

    public String source() { return csv != null ? csv.getAbsolutePath() : "incluido en el programa"; }

    public boolean available() { return rows() != null; }

    private synchronized List<String[]> rows() {
        if (rows != null) return rows;
        List<String[]> l = new ArrayList<>();
        try (BufferedReader br = csv != null && csv.isFile() ? Files.newBufferedReader(csv.toPath(), StandardCharsets.UTF_8)
                : new BufferedReader(new InputStreamReader(EvoImport.class.getResourceAsStream("/companion/unitbuy.csv"), StandardCharsets.UTF_8))) {
            String s;
            while ((s = br.readLine()) != null) l.add(s.split(",", -1));
        } catch (Exception e) { return null; }
        if (l.isEmpty()) return null;
        rows = l;
        return rows;
    }

    private static int num(String[] r, int i) {
        try { return i < r.length ? Integer.parseInt(r[i].trim()) : 0; } catch (NumberFormatException e) { return 0; }
    }

    private EvolutionRule rule(String[] r, int from, int to, int lv, int xpCol) {
        EvolutionRule e = new EvolutionRule(from, to, lv, "", false);
        e.xp = Math.max(0, num(r, xpCol));
        for (int i = 0; i < 5; i++) {
            int item = num(r, xpCol + 1 + 2 * i), n = num(r, xpCol + 2 + 2 * i);
            if (item > 0 && n > 0) e.materials.merge(mats.forBc(item).id, n, Integer::sum);
        }
        return e;
    }

    /** Vincula un gato original a su fila de unitbuy.csv y rellena sus evoluciones (conserva el stage custom de cada regla). false = no es original. */
    public boolean fill(String key, Catalog.CatInfo info) {
        List<String[]> all = rows();
        CatRef ref;
        try { ref = CatRef.parse(key); } catch (RuntimeException e) { return false; }
        if (all == null || !"000000".equals(ref.pack) || ref.unit < 0 || ref.unit >= all.size()) return false;
        String[] r = all.get(ref.unit);
        int evo = num(r, 22) > 0 ? num(r, 22) : 10, tf = num(r, 25), zf = num(r, 26);
        List<EvolutionRule> nw = new ArrayList<>();
        nw.add(new EvolutionRule(0, 1, evo, "", false));
        if (tf > 0) nw.add(rule(r, 1, 2, tf, 27));
        if (zf > 0) nw.add(rule(r, 2, 3, zf, 38));
        for (EvolutionRule n : nw) for (EvolutionRule o : info.evolutions)
            if (o.fromForm == n.fromForm && o.toForm == n.toForm) { n.stageRef = o.stageRef; n.requireAll = o.requireAll; }
        int[] curve = new int[10]; boolean ok = true;
        for (int k = 0; k < 10; k++) { curve[k] = num(r, 2 + k); if (curve[k] <= 0) ok = false; }
        if (ok) info.xpCurve = curve;                                        // coste de XP propio de cada gato
        info.evolutions.clear(); info.evolutions.addAll(nw);
        if (tf > 0) info.maxLevel = Math.max(info.maxLevel, 50);
        info.maxLevel = Math.max(info.maxLevel, nw.get(nw.size() - 1).minLevel);
        return true;
    }
}
