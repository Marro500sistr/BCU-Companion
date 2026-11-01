package page.battle;

import common.battle.BasisLU;
import common.pack.Identifier;
import common.util.unit.Form;
import common.util.unit.Level;
import common.util.unit.Unit;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;

/** Companion = datos, BCU = pantalla: aplica cats.txt / lineup.txt / unlocked_units.txt sobre la alineación de BCU. */
final class LineupApplier {
    private LineupApplier() {}

    /** Línea "pack/unidad-forma:nivel". */
    private static final class Entry {
        final String pack, unitKey; final int uid, form, level;
        Entry(String line) {
            String[] p = line.split(":");
            int slash = p[0].indexOf('/'), dash = p[0].lastIndexOf('-');
            pack = p[0].substring(0, slash);
            uid = Integer.parseInt(p[0].substring(slash + 1, dash));
            form = Integer.parseInt(p[0].substring(dash + 1));
            level = p.length > 1 ? Integer.parseInt(p[1]) : 1;
            unitKey = pack + "/" + uid;
        }
        Unit unit() { return new Identifier<Unit>(pack, Unit.class, uid).get(); }
    }

    private static List<Entry> read(File f) throws Exception {
        List<Entry> out = new ArrayList<>();
        for (String l : Files.readAllLines(f.toPath(), StandardCharsets.UTF_8))
            if (!l.trim().isEmpty()) out.add(new Entry(l.trim()));
        return out;
    }

    /** Fija el nivel de cada gato poseído y recorta las formas de la alineación a la evolución alcanzada. */
    static void applyCats(BasisLU lu, File file) throws Exception {
        Map<String, Integer> maxForm = new HashMap<>();
        for (Entry e : read(file)) {
            Unit u = e.unit();
            if (u == null) continue;
            Level level = new Level();
            level.setLevel(e.level);
            lu.lu.setLv(u, level);
            maxForm.put(e.unitKey, e.form);
        }
        Form[][] fs = lu.lu.fs;
        for (int r = 0; r < fs.length; r++)
            for (int c = 0; c < fs[r].length; c++) {
                Form f = fs[r][c];
                Integer mf = f == null ? null : maxForm.get(f.unit.id.toString());
                if (mf != null && f.fid > mf) fs[r][c] = f.unit.forms[Math.min(mf, f.unit.forms.length - 1)];
            }
        lu.lu.renew();
    }

    /** Sustituye la alineación por la del Companion (forma y nivel incluidos). */
    static void applyLineup(BasisLU lu, File file) throws Exception {
        Form[][] fs = lu.lu.fs;
        for (Form[] row : fs) Arrays.fill(row, null);
        int n = 0, cap = fs.length * fs[0].length;
        for (Entry e : read(file)) {
            if (n >= cap) break;
            Unit u = e.unit();
            if (u == null) continue;
            Level level = new Level();
            level.setLevel(e.level);
            lu.lu.setLv(u, level);
            fs[n / fs[0].length][n % fs[0].length] = u.forms[Math.min(e.form, u.forms.length - 1)];
            n++;
        }
        lu.lu.renew();
    }

    /** Quita de la alineación los gatos no desbloqueados. Devuelve {quitados, restantes}. */
    static int[] filterUnlocked(BasisLU lu, File file) throws Exception {
        Set<String> ok = new HashSet<>();
        for (String l : Files.readAllLines(file.toPath(), StandardCharsets.UTF_8)) if (!l.trim().isEmpty()) ok.add(l.trim());
        int removed = 0, left = 0;
        Form[][] fs = lu.lu.fs;
        for (int r = 0; r < fs.length; r++)
            for (int c = 0; c < fs[r].length; c++) {
                Form f = fs[r][c];
                if (f == null) continue;
                if (ok.contains(f.unit.id.toString())) left++;
                else { fs[r][c] = null; removed++; }
            }
        return new int[]{removed, left};
    }
}
