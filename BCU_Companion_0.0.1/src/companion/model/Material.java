package companion.model;

import companion.core.Json;
import java.util.*;

/**
 * Material de evolución (fruta, semilla, piedra...). Se define por: imagen (archivo en game_data/catfruits/) y recompensa de
 * intercambio (XP y/o Cat Food). Una semilla tiene fuseTo = id de su fruta (FUSE semillas = 1 fruta).
 */
public class Material {
    public static final int FUSE = 5;

    public String id, name, image = "White_actinidia.png";
    public int xp, catFood;       // recompensa al intercambiar 1 unidad
    public int bcId;              // id del item en el juego original (gatyaitemD_<id>); 0 = ninguno
    public String fuseTo = "";    // semilla -> id de la fruta

    public Material(String id, String name, String image, int xp, int catFood, int bcId, String fuseTo) {
        this.id = id; this.name = name; this.image = image; this.xp = xp; this.catFood = catFood; this.bcId = bcId; this.fuseTo = fuseTo;
    }

    public Map<String, Object> toMap() {
        return Json.mk("id", id, "name", name, "image", image, "xp", xp, "cat_food", catFood, "bc_id", bcId, "fuse_to", fuseTo);
    }

    public static Material fromMap(Object o) {
        Map<String, Object> m = Json.map(o);
        return new Material(Json.str(m, "id", ""), Json.str(m, "name", ""), Json.str(m, "image", "White_actinidia.png"),
                Json.i(m.get("xp"), 0), Json.i(m.get("cat_food"), 0), Json.i(m.get("bc_id"), 0), Json.str(m, "fuse_to", ""));
    }
}
