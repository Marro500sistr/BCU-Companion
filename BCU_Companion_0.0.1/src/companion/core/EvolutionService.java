package companion.core;

import companion.model.*;
import java.util.*;

/** Evoluciones condicionales: por nivel y/o por stage custom completado. */
public final class EvolutionService {
    private EvolutionService() {}

    public static EvolutionRule available(PlayerSave s, Catalog c, String key) {
        CatState st = s.cats.get(key);
        if (st == null) return null;
        EvolutionRule r = c.info(key).ruleFrom(st.form);
        return r != null && r.met(st, s.clearedStages) && r.affordable(s) ? r : null;   // condiciones + coste (XP / Cat Food / materiales)
    }

    public static boolean evolve(PlayerSave s, Catalog c, String key) {
        EvolutionRule r = available(s, c, key);
        if (r == null) return false;
        r.pay(s);
        s.cats.get(key).form = r.toForm;
        return true;
    }

    /** Qué falta para evolucionar, ej. "stage x_01; Lv 7/10". Vacío si ya se cumple o no hay regla. */
    public static String missing(PlayerSave s, Catalog c, CatState st) {
        EvolutionRule r = c.info(st.key).ruleFrom(st.form);
        if (r == null) return "";
        String cost = r.costMissing(s);
        if (r.met(st, s.clearedStages)) return cost;
        String cond = conditions(s, r, st);
        return cost.isEmpty() ? cond : cond + "; " + cost;
    }

    private static String conditions(PlayerSave s, EvolutionRule r, CatState st) {
        boolean hasLv = r.minLevel > 0, hasSt = r.stageRef != null && !r.stageRef.isEmpty();
        List<String> m = new ArrayList<>();
        if (r.requireAll || !hasSt) { if (hasLv && st.level < r.minLevel) m.add("Lv " + st.level + "/" + r.minLevel); }
        if ((r.requireAll || !hasLv) && hasSt && !s.clearedStages.contains(r.stageRef)) m.add("stage " + r.stageRef);
        if (!r.requireAll && hasLv && hasSt) return "Lv " + st.level + "/" + r.minLevel + " o stage " + r.stageRef;
        return String.join("; ", m);
    }

    /** Avisos al ganar un stage: gatos cuya evolución depende de él. */
    public static List<String> unlockedByStage(PlayerSave s, Catalog c, String stageId) {
        List<String> out = new ArrayList<>();
        for (CatState st : s.cats.values()) {
            EvolutionRule r = c.info(st.key).ruleFrom(st.form);
            if (r == null || !stageId.equals(r.stageRef)) continue;
            String name = c.info(st.key).name;
            if (r.met(st, s.clearedStages)) out.add(name + ": ¡ya puede evolucionar!");
            else out.add(name + ": stage cumplido, sube a Lv " + r.minLevel + " para evolucionar (ahora Lv " + st.level + ")");
        }
        return out;
    }

    /** Texto con el requisito pendiente (para la UI). */
    public static String requirement(Catalog c, CatState st) {
        EvolutionRule r = c.info(st.key).ruleFrom(st.form);
        if (r == null) return "-";
        StringBuilder sb = new StringBuilder();
        if (r.minLevel > 0) sb.append("Lv ").append(r.minLevel);
        if (r.stageRef != null && !r.stageRef.isEmpty()) sb.append(sb.length() > 0 ? (r.requireAll ? " + " : " o ") : "").append("stage ").append(r.stageRef);
        return sb.length() == 0 ? "libre" : sb.toString();
    }
}
