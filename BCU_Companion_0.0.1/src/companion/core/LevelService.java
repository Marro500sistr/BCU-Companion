package companion.core;

import companion.model.*;

/**
 * Subida de nivel con XP.
 *
 * Regla de evolución: si el gato tiene una evolución pendiente (nivel mínimo alcanzado y/o stage cumplido) NO se puede
 * seguir subiendo de nivel ni gastando XP hasta que evolucione a su siguiente forma. Ej.: forma 1 con regla "Lv 20":
 * al llegar a Lv 20 el gato queda bloqueado hasta pulsar Evolve.
 */
public final class LevelService {
    private LevelService() {}

    public static int cost(PlayerSave s, Catalog c, String key) {
        CatState st = s.cats.get(key);
        return st == null ? -1 : c.info(key).xpCost(st.level);
    }

    /** Regla de evolución que bloquea ahora la subida de nivel de este gato (o null si no hay ninguna). */
    public static EvolutionRule evolutionGate(PlayerSave s, Catalog c, String key) {
        CatState st = s.cats.get(key);
        if (st == null) return null;
        EvolutionRule r = c.info(key).ruleFrom(st.form);
        if (r == null) return null;
        boolean levelReached = r.minLevel > 0 && st.level >= r.minLevel;
        return levelReached || r.met(st, s.clearedStages) ? r : null;
    }

    /** Motivo por el que NO se puede subir de nivel ahora mismo, o null si se puede. */
    public static String blockReason(PlayerSave s, Catalog c, String key) {
        CatState st = s.cats.get(key);
        if (st == null) return "No tienes ese gato.";
        Catalog.CatInfo info = c.info(key);
        EvolutionRule gate = evolutionGate(s, c, key);
        if (gate != null) {
            String miss = EvolutionService.missing(s, c, st);
            if (miss.isEmpty())
                return info.name + " llegó al punto de evolución (Lv " + st.level + "): evoluciónalo a la forma " + gate.toForm
                        + " para poder seguir subiéndolo de nivel. No se gasta XP hasta entonces.";
            return info.name + " llegó a Lv " + st.level + " y necesita " + miss
                    + " para evolucionar. No se gasta XP hasta entonces.";
        }
        if (st.level >= info.maxLevel) return info.name + " ya está en el nivel máximo (" + info.maxLevel + ").";
        int cost = cost(s, c, key);
        if (s.xp < cost) return "XP insuficiente: el siguiente nivel cuesta " + cost + " y tienes " + s.xp + ".";
        return null;
    }

    public static boolean canLevelUp(PlayerSave s, Catalog c, String key) { return blockReason(s, c, key) == null; }

    /** Sube un nivel. Devuelve el XP gastado, o -1 si no se pudo (no se cobra nada). */
    public static int levelUp(PlayerSave s, Catalog c, String key) {
        if (!canLevelUp(s, c, key)) return -1;
        int cost = cost(s, c, key);
        s.xp -= cost;
        s.cats.get(key).level++;
        return cost;
    }
}
