package companion.core;

import companion.model.PackInfo;
import java.util.*;

/**
 * Vincula packs de BCU con la campaña del Companion:
 *   pack → categoría · mapa (StageMap) → subcapítulo · stage → nivel con bcu_ref = pack/mapa-stage.
 * Es idempotente: volver a vincular solo añade lo que falta y nunca pisa lo que el usuario ya editó.
 */
public final class PackLinker {
    private PackLinker() {}

    public static final class Result {
        public String catId; public int newSubs, newLevels, kept; public String error;
        public String summary() {
            return error != null ? error : "Vinculado: +" + newSubs + " subcapítulos, +" + newLevels + " niveles nuevos, " + kept + " ya existían.";
        }
    }

    // ---- generar / actualizar campaña desde un pack ----

    public static Result link(AppContext ctx, PackInfo p) {
        Result r = new Result();
        if (!p.readable || p.maps.isEmpty()) {
            r.error = p.readable ? "El pack \"" + p.id + "\" no tiene mapas." :
                    "El pack \"" + p.id + "\" está empaquetado (.bcuzip cifrado): el Companion no puede listar sus stages.\n"
                    + "Ábrelo en BCU (Pack Manager) para que quede en workspace/, o escribe la referencia pack/mapa-stage a mano.";
            return r;
        }
        CampaignStore st = ctx.store;
        r.catId = categoryFor(st, p);
        for (PackInfo.Map m : p.maps) {
            Map<String, Object> sub = subFor(st, r.catId, p, m, r);
            List<Object> levels = Json.jl(sub, "levels");
            int n = m.stages.size();
            for (int i = 0; i < n; i++) {
                PackInfo.Stage s = m.stages.get(i);
                String ref = PackInfo.ref(p.id, m.index, s.index);
                if (hasRef(levels, ref)) { r.kept++; continue; }
                String id = CampaignStore.unique(CampaignStore.slug(p.id + "_" + m.name + "_" + s.name), st.allStageIds());
                levels.add(CampaignStore.level(id, s.name, ref, n == 1 ? 0.5 : 0.1 + 0.8 * i / (n - 1), i % 2 == 0 ? 0.62 : 0.38,
                        Json.lst(), Json.lst()));
                r.newLevels++;
            }
        }
        includeInCampaign(st, r.catId);
        st.saveCat(r.catId);
        st.saveCampaigns();
        return r;
    }

    private static String categoryFor(CampaignStore st, PackInfo p) {
        for (String cid : st.cats.keySet())
            for (Map<String, Object> s : st.subs(cid))
                for (Map<String, Object> l : st.levels(s))
                    if (Json.str(l, "bcu_ref", "").startsWith(p.id + "/")) return cid;
        String id = CampaignStore.unique(CampaignStore.slug(p.name), st.cats.keySet());
        st.cats.put(id, Json.mk("category_id", id, "name", p.name, "subchapters", Json.lst()));
        return id;
    }

    private static Map<String, Object> subFor(CampaignStore st, String cat, PackInfo p, PackInfo.Map m, Result r) {
        String key = p.id + "/" + m.index;
        for (Map<String, Object> s : st.subs(cat)) {
            if (key.equals(Json.str(s, "bcu_map", ""))) return s;
            for (Map<String, Object> l : st.levels(s)) if (Json.str(l, "bcu_ref", "").startsWith(key + "-")) { s.put("bcu_map", key); return s; }
        }
        Set<String> used = new HashSet<>();
        for (Map<String, Object> s : st.subs(cat)) used.add(Json.str(s, "subchapter_id", ""));
        Map<String, Object> sub = Json.mk("subchapter_id", CampaignStore.unique(CampaignStore.slug(m.name), used), "name", m.name,
                "background", "", "bcu_map", key, "levels", Json.lst());
        Json.jl(st.cats.get(cat), "subchapters").add(sub);
        r.newSubs++;
        return sub;
    }

    private static boolean hasRef(List<Object> levels, String ref) {
        for (Object o : levels) if (ref.equals(Json.str(Json.map(o), "bcu_ref", ""))) return true;
        return false;
    }

    private static void includeInCampaign(CampaignStore st, String cat) {
        List<Map<String, Object>> camps = st.campaignList();
        for (Map<String, Object> c : camps) if (Json.list(c.get("categories")).contains(cat)) return;
        if (camps.isEmpty()) {
            List<Object> l = Json.jl(st.campaigns, "campaigns");
            l.add(Json.mk("name", "Campaña 1", "categories", Json.lst(cat)));
        } else Json.jl(camps.get(0), "categories").add(cat);
    }

    // ---- validar una referencia pack/mapa-stage ----

    /** null = la referencia es válida (o no se puede comprobar); si no, el motivo en texto. */
    public static String check(AppContext ctx, String ref) {
        if (ref == null || ref.trim().isEmpty()) return "El nivel no tiene referencia de BCU (pack/mapa-stage).";
        int slash = ref.indexOf('/'), dash = ref.lastIndexOf('-');
        if (slash <= 0 || dash < slash + 2) return "Formato inválido \"" + ref + "\": se espera pack/mapa-stage (ej. 86m2mrjd/0-0).";
        String pack = ref.substring(0, slash);
        int map, stage;
        try { map = Integer.parseInt(ref.substring(slash + 1, dash)); stage = Integer.parseInt(ref.substring(dash + 1)); }
        catch (NumberFormatException e) { return "Formato inválido \"" + ref + "\": mapa y stage deben ser números."; }
        if ("000000".equals(pack)) return null;                         // stages originales de BCU
        PackInfo p = ctx.pack(pack);
        if (p == null) return "BCU no tiene el pack \"" + pack + "\" (revisa workspace/ y packs/ de BCU).";
        if (!p.readable) return null;
        if (p.find(map, stage) == null) return "El pack \"" + pack + "\" no tiene el stage " + map + "-" + stage + ".";
        return null;
    }
}
