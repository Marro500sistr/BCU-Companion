package companion.model;

import companion.core.Json;
import java.util.*;

/** Metadatos editables por gato: nombre, nivel máximo, curva de XP y evoluciones. */
public class Catalog {
    public static class CatInfo {
        public String name = "";
        public int maxLevel = 30;
        public int xpBase = 100;     // sin curva: coste para subir de nivel L = xpBase * L
        public int[] xpCurve;        // 10 valores (unitbuy.csv cols 2-11); null = usar xpBase
        public boolean start = false;          // gato inicial: se entrega en un save nuevo / Reset
        public String shopCurrency = "";       // "" = no se vende | "xp" | "cat_food"
        public int shopPrice = 0;
        public String shopStage = "";          // stage_id que debe estar completado para que aparezca en la tienda ("" = siempre)
        public final List<EvolutionRule> evolutions = new ArrayList<>();

        public boolean sells() { return !shopCurrency.isEmpty() && shopPrice > 0; }

        /**
         * XP para subir del nivel indicado al siguiente. Con curva (tabla "Costo de actualización" del juego): curva[nivel mod 10] * (nivel div 10 + 1),
         * así el coste sube en cada nivel (Tank Cat: 700, 1600, 2800... y al llegar a Lv 10 vuelve a 800 y sube de nuevo). Sin curva: xpBase * nivel.
         */
        public int xpCost(int level) {
            if (xpCurve != null && xpCurve.length > 0) {
                if (level <= 0) return 0;
                return xpCurve[Math.min(xpCurve.length - 1, level % 10)] * (level / 10 + 1);
            }
            return xpBase * level;
        }
        public EvolutionRule ruleFrom(int form) {
            for (EvolutionRule r : evolutions) if (r.fromForm == form) return r;
            return null;
        }
    }

    public final Map<String, CatInfo> cats = new LinkedHashMap<>();
    public boolean startDefined = false;       // false = catalog.json antiguo sin campo "start" (se migra con Defaults)

    /** Claves de los gatos marcados como iniciales, en orden del catálogo. */
    public List<String> startKeys() {
        List<String> l = new ArrayList<>();
        for (Map.Entry<String, CatInfo> e : cats.entrySet()) if (e.getValue().start) l.add(e.getKey());
        return l;
    }

    /** Se llama al crear un gato nuevo en el catálogo (rellena sus evoluciones si es un gato original). */
    public static java.util.function.BiConsumer<String, CatInfo> onCreate;

    public CatInfo info(String key) {
        CatInfo i = cats.get(key);
        if (i == null) { i = new CatInfo(); i.name = "Cat " + key; cats.put(key, i); if (onCreate != null) onCreate.accept(key, i); }
        return i;
    }

    public Map<String, Object> toMap() {
        Map<String, Object> m = new LinkedHashMap<>();
        for (Map.Entry<String, CatInfo> e : cats.entrySet()) {
            CatInfo i = e.getValue();
            Map<String, Object> x = new LinkedHashMap<>();
            x.put("name", i.name); x.put("max_level", i.maxLevel); x.put("xp_base", i.xpBase);
            if (i.xpCurve != null) { List<Object> cv = new ArrayList<>(); for (int v : i.xpCurve) cv.add(v); x.put("xp_curve", cv); }
            x.put("start", i.start);
            if (!i.shopCurrency.isEmpty()) {
                Map<String, Object> sh = new LinkedHashMap<>();
                sh.put("currency", i.shopCurrency); sh.put("price", i.shopPrice); sh.put("stage", i.shopStage);
                x.put("shop", sh);
            }
            List<Object> ev = new ArrayList<>();
            for (EvolutionRule r : i.evolutions) ev.add(r.toMap());
            x.put("evolutions", ev);
            m.put(e.getKey(), x);
        }
        return m;
    }

    @SuppressWarnings("unchecked")
    public static Catalog fromMap(Map<String, Object> m) {
        Catalog c = new Catalog();
        for (Map.Entry<String, Object> e : m.entrySet()) {
            Map<String, Object> x = (Map<String, Object>) e.getValue();
            CatInfo i = new CatInfo();
            i.name = (String) x.get("name"); i.maxLevel = Json.i(x.get("max_level"), 30); i.xpBase = Json.i(x.get("xp_base"), 100);
            List<Object> cv = Json.list(x.get("xp_curve"));
            if (!cv.isEmpty()) { i.xpCurve = new int[cv.size()]; for (int k = 0; k < cv.size(); k++) i.xpCurve[k] = Json.i(cv.get(k), 0); }
            if (x.containsKey("start")) { c.startDefined = true; i.start = Boolean.TRUE.equals(x.get("start")); }
            Map<String, Object> sh = Json.map(x.get("shop"));
            i.shopCurrency = Json.str(sh, "currency", ""); i.shopPrice = Json.i(sh.get("price"), 0); i.shopStage = Json.str(sh, "stage", "");
            for (Object o : Json.list(x.get("evolutions"))) i.evolutions.add(EvolutionRule.fromMap(o));
            String k = CatRef.norm(e.getKey());                     // "000000/1-0" y "000000/1" son el mismo gato
            CatInfo old = c.cats.get(k);
            if (old == null || (old.name != null && old.name.startsWith("Cat ") && i.name != null && !i.name.startsWith("Cat "))) c.cats.put(k, i);
        }
        return c;
    }
}
