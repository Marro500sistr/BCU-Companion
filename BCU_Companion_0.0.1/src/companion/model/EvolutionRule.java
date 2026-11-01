package companion.model;

import companion.core.Json;
import java.util.*;

/** Condición para desbloquear la evolución fromForm -> toForm, más su coste (XP, Cat Food y materiales). */
public class EvolutionRule {
    public int fromForm, toForm;
    public int minLevel;            // 0 = sin requisito de nivel
    public String stageRef = "";    // stage custom (pack/mapa-stage); vacío = sin requisito
    public boolean requireAll;      // false: nivel O stage; true: nivel Y stage
    public int xp, catFood;                                              // coste que se descuenta al evolucionar
    public final Map<String, Integer> materials = new LinkedHashMap<>(); // id de material -> cantidad

    public EvolutionRule(int from, int to, int minLevel, String stageRef, boolean requireAll) {
        this.fromForm = from; this.toForm = to; this.minLevel = minLevel; this.stageRef = stageRef; this.requireAll = requireAll;
    }

    public boolean met(CatState c, Set<String> cleared) {
        boolean hasLv = minLevel > 0, hasSt = stageRef != null && !stageRef.isEmpty();
        boolean lv = c.level >= minLevel, st = hasSt && cleared.contains(stageRef);
        if (!hasLv && !hasSt) return true;
        if (hasLv && !hasSt) return lv;
        if (!hasLv) return st;
        return requireAll ? lv && st : lv || st;
    }

    public boolean hasCost() { return xp > 0 || catFood > 0 || !materials.isEmpty(); }

    public boolean affordable(PlayerSave s) { return costMissing(s).isEmpty(); }

    /** Lo que falta para pagar el coste, ej. "XP 500/1000; Red Catfruit 1/3". Vacío si alcanza. */
    public String costMissing(PlayerSave s) {
        List<String> m = new ArrayList<>();
        if (s.xp < xp) m.add("XP " + s.xp + "/" + xp);
        if (s.catFood < catFood) m.add("Cat Food " + s.catFood + "/" + catFood);
        for (Map.Entry<String, Integer> e : materials.entrySet()) {
            int have = s.items.containsKey(e.getKey()) ? s.items.get(e.getKey()) : 0;
            if (have < e.getValue()) m.add(companion.core.MaterialService.label(e.getKey()) + " " + have + "/" + e.getValue());
        }
        return String.join("; ", m);
    }

    /** Descuenta el coste (llamar solo si affordable). */
    public void pay(PlayerSave s) {
        s.xp -= xp; s.catFood -= catFood;
        for (Map.Entry<String, Integer> e : materials.entrySet()) companion.core.MaterialService.take(s, e.getKey(), e.getValue());
    }

    /** "red_actinidia:3, blue_actinidia:2" <-> mapa (texto editable en la tabla del editor). */
    public static String encode(Map<String, Integer> m) {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, Integer> e : m.entrySet()) sb.append(sb.length() > 0 ? ", " : "").append(e.getKey()).append(':').append(e.getValue());
        return sb.toString();
    }

    public static Map<String, Integer> decode(String s) {
        Map<String, Integer> m = new LinkedHashMap<>();
        if (s == null) return m;
        for (String p : s.split(",")) {
            int i = p.indexOf(':'); if (i < 1) continue;
            try { int n = Integer.parseInt(p.substring(i + 1).trim()); if (n > 0) m.put(p.substring(0, i).trim(), n); } catch (NumberFormatException ignored) { }
        }
        return m;
    }

    public Map<String, Object> toMap() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("from", fromForm); m.put("to", toForm); m.put("min_level", minLevel);
        m.put("stage", stageRef); m.put("require_all", requireAll);
        if (xp > 0) m.put("xp", xp);
        if (catFood > 0) m.put("cat_food", catFood);
        if (!materials.isEmpty()) m.put("materials", new LinkedHashMap<String, Object>(materials));
        return m;
    }

    @SuppressWarnings("unchecked")
    public static EvolutionRule fromMap(Object o) {
        Map<String, Object> m = (Map<String, Object>) o;
        EvolutionRule r = new EvolutionRule(Json.i(m.get("from"), 0), Json.i(m.get("to"), 1), Json.i(m.get("min_level"), 0),
                m.get("stage") == null ? "" : (String) m.get("stage"), Boolean.TRUE.equals(m.get("require_all")));
        r.xp = Json.i(m.get("xp"), 0); r.catFood = Json.i(m.get("cat_food"), 0);
        for (Map.Entry<String, Object> e : Json.map(m.get("materials")).entrySet()) {
            int n = Json.i(e.getValue(), 0); if (n > 0) r.materials.put(e.getKey(), n);
        }
        return r;
    }
}
