package companion.model;

import companion.core.Json;
import java.util.*;

/** Banner de gacha editable: pool de gatos con pesos. */
public class Banner {
    public static class Entry {
        public String ref;      // pack/unidad-forma (la forma se ignora: siempre se obtiene en forma 0)
        public int weight;
        public Entry(String ref, int weight) { this.ref = ref; this.weight = weight; }
    }

    public String name = "Nuevo banner";
    public int cost = 1500;      // Cat Food por tirada multi
    public int rolls = 11;       // gatos por tirada multi
    public int dupXp = 500;      // XP que da un duplicado
    public final List<Entry> pool = new ArrayList<>();

    public Map<String, Object> toMap() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("name", name); m.put("cost", cost); m.put("rolls", rolls); m.put("dup_xp", dupXp);
        List<Object> p = new ArrayList<>();
        for (Entry e : pool) { Map<String, Object> x = new LinkedHashMap<>(); x.put("cat", e.ref); x.put("weight", e.weight); p.add(x); }
        m.put("pool", p);
        return m;
    }

    @SuppressWarnings("unchecked")
    public static Banner fromMap(Object o) {
        Map<String, Object> m = (Map<String, Object>) o;
        Banner b = new Banner();
        b.name = (String) m.get("name");
        b.cost = Json.i(m.get("cost"), 1500); b.rolls = Json.i(m.get("rolls"), 11); b.dupXp = Json.i(m.get("dup_xp"), 500);
        for (Object e : Json.list(m.get("pool"))) {
            Map<String, Object> x = (Map<String, Object>) e;
            b.pool.add(new Entry((String) x.get("cat"), Json.i(x.get("weight"), 1)));
        }
        return b;
    }
}
