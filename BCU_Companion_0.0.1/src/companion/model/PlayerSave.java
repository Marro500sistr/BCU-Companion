package companion.model;

import companion.core.Json;
import java.util.*;

/**
 * Progreso del jugador (user_save.json). Formato compatible con el Companion original:
 * inventory{xp,cat_food,rare_ticket,...}, energy/max_energy/energy_ts, rank, cleared_stages, unlocked_units.
 */
public class PlayerSave {
    public static final int SLOTS = 10;
    private static final Set<String> KNOWN = new HashSet<>(Arrays.asList(
            "player_name", "rank", "inventory", "xp", "cat_food", "energy", "max_energy", "energy_ts",
            "cats", "unlocked_units", "lineup", "cleared_stages"));

    public String playerName = "NyankoPlayer";
    public int rank = 1;
    public int catFood, xp;
    public long energy = 100, maxEnergy = 100, energyTs = System.currentTimeMillis();
    public final Map<String, Integer> items = new LinkedHashMap<>();    // rare_ticket, battle items...
    public final Map<String, CatState> cats = new LinkedHashMap<>();
    public final String[] lineup = new String[SLOTS];                    // claves pack/unidad
    public final Set<String> clearedStages = new LinkedHashSet<>();      // stage_id de la campaña
    public final Map<String, Object> extra = new LinkedHashMap<>();      // claves desconocidas: se conservan

    /** Suma una recompensa de inventario (xp / cat_food / cualquier otro item). */
    public void addInventory(String id, long n) {
        if ("xp".equals(id)) xp += n;
        else if ("cat_food".equals(id)) catFood += n;
        else items.put(id, (int) (items.containsKey(id) ? items.get(id) + n : n));
    }

    public Map<String, Object> toMap() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("player_name", playerName); m.put("rank", rank);
        Map<String, Object> inv = new LinkedHashMap<>();
        inv.put("xp", xp); inv.put("cat_food", catFood);
        for (Map.Entry<String, Integer> e : items.entrySet()) inv.put(e.getKey(), e.getValue());
        m.put("inventory", inv);
        m.put("energy", energy); m.put("max_energy", maxEnergy); m.put("energy_ts", energyTs);
        List<Object> cs = new ArrayList<>();
        for (CatState c : cats.values()) cs.add(c.toMap());
        m.put("cats", cs);
        m.put("unlocked_units", new ArrayList<Object>(cats.keySet()));   // lo lee BCUHook / el Companion anterior
        m.put("lineup", Arrays.asList((Object[]) lineup));
        m.put("cleared_stages", new ArrayList<Object>(clearedStages));
        m.putAll(extra);
        return m;
    }

    public static PlayerSave fromMap(Map<String, Object> m) {
        PlayerSave s = new PlayerSave();
        Map<String, Object> inv = Json.map(m.get("inventory"));
        s.playerName = Json.str(m, "player_name", s.playerName);
        s.rank = Json.i(m.get("rank"), 1);
        s.xp = Json.i(inv.containsKey("xp") ? inv.get("xp") : m.get("xp"), 0);
        s.catFood = Json.i(inv.containsKey("cat_food") ? inv.get("cat_food") : m.get("cat_food"), 0);
        for (Map.Entry<String, Object> e : inv.entrySet())
            if (!e.getKey().equals("xp") && !e.getKey().equals("cat_food")) s.items.put(e.getKey(), Json.i(e.getValue(), 0));
        s.maxEnergy = (long) Json.num(m, "max_energy", 100);
        s.energy = (long) Json.num(m, "energy", s.maxEnergy);
        s.energyTs = (long) Json.num(m, "energy_ts", System.currentTimeMillis());
        for (Object o : Json.list(m.get("cats"))) { CatState c = CatState.fromMap(o); s.cats.put(c.key, c); }
        for (Object o : Json.list(m.get("unlocked_units")))        // migra saves antiguos (solo lista de unidades)
            if (!s.cats.containsKey(CatRef.norm(String.valueOf(o)))) s.cats.put(CatRef.norm(String.valueOf(o)), new CatState(CatRef.norm(String.valueOf(o))));
        List<Object> l = Json.list(m.get("lineup"));
        for (int i = 0; i < SLOTS && i < l.size(); i++) s.lineup[i] = l.get(i) == null ? null : CatRef.norm(l.get(i).toString());
        for (Object o : Json.list(m.get("cleared_stages"))) s.clearedStages.add(String.valueOf(o));
        for (Map.Entry<String, Object> e : m.entrySet()) if (!KNOWN.contains(e.getKey())) s.extra.put(e.getKey(), e.getValue());
        return s;
    }
}
