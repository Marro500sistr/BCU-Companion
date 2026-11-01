package companion.model;

import companion.core.Json;
import java.util.LinkedHashMap;
import java.util.Map;

/** Progreso de un gato poseído. */
public class CatState {
    public final String key;      // pack/unidad
    public int level = 1;
    public int form = 0;          // forma actual (0 normal, 1 evolucionada, 2 true...)

    public CatState(String key) { this.key = key; }

    public Map<String, Object> toMap() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", key); m.put("level", level); m.put("form", form);
        return m;
    }

    @SuppressWarnings("unchecked")
    public static CatState fromMap(Object o) {
        Map<String, Object> m = (Map<String, Object>) o;
        CatState c = new CatState(CatRef.norm((String) m.get("id")));
        c.level = Json.i(m.get("level"), 1);
        c.form = Json.i(m.get("form"), 0);
        return c;
    }
}
