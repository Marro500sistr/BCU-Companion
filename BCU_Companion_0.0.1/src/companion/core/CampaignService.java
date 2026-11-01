package companion.core;

import companion.model.*;
import java.util.*;

/** Reglas del mapa: desbloqueo de subcapítulos/niveles y recompensas de victoria. */
public final class CampaignService {
    private CampaignService() {}

    public static boolean cleared(PlayerSave s, String stageId) { return s.clearedStages.contains(stageId); }

    public static int clearedCount(CampaignStore st, PlayerSave s, Map<String, Object> sub) {
        int n = 0;
        for (Map<String, Object> l : st.levels(sub)) if (cleared(s, Json.str(l, "stage_id", ""))) n++;
        return n;
    }

    public static boolean subDone(CampaignStore st, PlayerSave s, Map<String, Object> sub) {
        int total = st.levels(sub).size();
        return total > 0 && clearedCount(st, s, sub) == total;
    }

    public static boolean subUnlocked(CampaignStore st, PlayerSave s, String catId, int si) {
        return si == 0 || subDone(st, s, st.subs(catId).get(si - 1));
    }

    /** Motivo de bloqueo o null si el nivel se puede jugar. */
    public static String lockedReason(CampaignStore st, PlayerSave s, String catId, int si, int li) {
        if (!subUnlocked(st, s, catId, si)) return "Completa el subcapítulo anterior";
        List<Map<String, Object>> lvs = st.levels(st.subs(catId).get(si));
        if (li > 0 && !cleared(s, Json.str(lvs.get(li - 1), "stage_id", ""))) return "Completa el nivel anterior";
        Map<String, Object> cond = Json.sub(lvs.get(li), "unlock_conditions");
        String req = Json.str(cond, "required_stage_cleared", "");
        if (!req.isEmpty() && !cleared(s, req)) return "Requiere haber completado: " + req;
        double rank = Json.num(cond, "required_user_rank", 0);
        if (s.rank < rank) return "Requiere rango " + (long) rank;
        return null;
    }

    /** Entrega recompensas de una victoria. Devuelve líneas de resumen (vacía = sin recompensas). */
    public static List<String> claim(PlayerSave s, Map<String, Object> level, Random rnd) {
        String id = Json.str(level, "stage_id", "");
        boolean first = !cleared(s, id);
        Map<String, Object> rw = Json.sub(level, "completion_rewards");
        List<Object> drops = new ArrayList<>();
        drops.addAll(Json.jl(rw, first ? "first_time_drops" : "repeatable_drops"));   // 1ª victoria: solo su premio; después, solo los repetibles
        List<String> out = new ArrayList<>();
        for (Object o : drops) {
            Map<String, Object> d = Json.map(o);
            if (rnd.nextDouble() * 100 >= Json.num(d, "probability_percentage", 100)) continue;
            long amount = (long) Json.num(d, "amount", 1);
            String rid = Json.str(d, "reward_id", "?");
            if ("unit_unlock".equals(Json.str(d, "reward_type", "currency"))) {
                if (!s.cats.containsKey(rid)) { s.cats.put(rid, new CatState(rid)); out.add("Nuevo gato: " + rid); }
            } else { s.addInventory(rid, amount); out.add("+" + amount + " " + rid); }
        }
        if (first) { s.clearedStages.add(id); out.add(0, "Primera victoria en " + Json.str(level, "stage_name", id)); }
        return out;
    }
}
