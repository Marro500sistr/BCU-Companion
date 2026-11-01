package companion.core;

import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;
import javax.imageio.ImageIO;

/**
 * Datos de campaña (mapa y stages), mismo formato que el Companion original:
 *   game_data/campaigns.json                    {"campaigns":[{"name":..,"categories":[ids]}]}
 *   game_data/packs/&lt;categoria&gt;/category.json   category_id, name, subchapters[{subchapter_id,name,background,levels[...]}]
 *   game_data/backstages/                       imágenes de fondo de los subcapítulos
 */
public class CampaignStore {
    public final File root, packs, back;
    public Map<String, Object> campaigns = new LinkedHashMap<>();
    public final Map<String, Map<String, Object>> cats = new LinkedHashMap<>();
    private final Map<String, BufferedImage> imgs = new HashMap<>();

    public CampaignStore(File root) {
        this.root = root; packs = new File(root, "packs"); back = new File(root, "backstages");
        packs.mkdirs(); back.mkdirs();
        load();
    }

    public void load() {
        cats.clear();
        File[] dirs = packs.listFiles(File::isDirectory);
        if (dirs != null) {
            Arrays.sort(dirs);
            for (File d : dirs) {
                File f = new File(d, "category.json");
                if (f.exists()) try { cats.put(d.getName(), Json.map(Json.parse(read(f)))); } catch (Exception e) { e.printStackTrace(); setAside(f); }
            }
        }
        File cf = new File(root, "campaigns.json");
        try { if (cf.exists()) campaigns = Json.map(Json.parse(read(cf))); } catch (Exception e) { e.printStackTrace(); setAside(cf); }
        if (cats.isEmpty() || Json.list(campaigns.get("campaigns")).isEmpty()) seed();
    }

    /** Un JSON ilegible se aparta como *.corrupto-<hora>.json.txt (nunca se pisa con datos de ejemplo), así se puede reparar a mano. */
    private static void setAside(File f) {
        try { if (Vault.isEnc(Files.readAllBytes(f.toPath()))) return; } catch (Exception ignored) { }   // nunca se aparta contenido cifrado
        try { Files.move(f.toPath(), new File(f.getParentFile(), f.getName() + ".corrupto-" + System.currentTimeMillis() + ".json.txt").toPath()); }
        catch (Exception ignored) { }
    }

    /** Escribe en disco todas las categorías y campaigns.json (botón Save all / cerrar ventana). */
    public void saveAll() {
        for (String id : new ArrayList<>(cats.keySet())) saveCat(id);
        if (!campaigns.isEmpty()) saveCampaigns();
    }

    /** Campañas y categoría de ejemplo (igual que el Companion original). */
    /** Aventura nueva: Campaña 1 > Category > SubCap1 (Stage0, Stage1) y SubCap2 (Stage2). Solo si no hay datos; nunca pisa lo existente. */
    private void seed() {
        if (cats.isEmpty()) {
            Map<String, Object> c1 = Json.mk("category_id", "category", "name", "Category", "subchapters", Json.lst(
                Json.mk("subchapter_id", "subcap1", "name", "SubCap1", "background", "", "levels", Json.lst(
                    level("stage0", "Stage0", "", 0.3, 0.5, Json.lst(), Json.lst()),
                    level("stage1", "Stage1", "", 0.6, 0.5, Json.lst(), Json.lst()))),
                Json.mk("subchapter_id", "subcap2", "name", "SubCap2", "background", "", "levels", Json.lst(
                    level("stage2", "Stage2", "", 0.5, 0.5, Json.lst(), Json.lst())))));
            cats.put("category", c1);
            saveCat("category");
        }
        if (!Json.list(campaigns.get("campaigns")).isEmpty()) return;      // campañas existentes: nunca se sustituyen por las de ejemplo
        Map<String, Object> c = new LinkedHashMap<>();
        c.put("campaigns", Json.lst(Json.mk("name", "Campaña 1", "categories", Json.lst(cats.keySet().iterator().next()))));
        campaigns = c;
        saveCampaigns();
    }

    public static Map<String, Object> level(String id, String name, String ref, double x, double y, List<Object> first, List<Object> rep) {
        return Json.mk("stage_id", id, "stage_name", name, "bcu_ref", ref, "energy", 10L, "map_x", x, "map_y", y,
                "unlock_conditions", Json.mk("required_stage_cleared", "", "required_user_rank", 0L),
                "completion_rewards", Json.mk("first_time_drops", first, "repeatable_drops", rep));
    }

    public static Map<String, Object> drop(String type, String id, long amount, long prob) {
        return Json.mk("reward_type", type, "reward_id", id, "amount", amount, "probability_percentage", prob);
    }

    public List<Map<String, Object>> campaignList() {
        List<Map<String, Object>> l = new ArrayList<>();
        for (Object o : Json.list(campaigns.get("campaigns"))) l.add(Json.map(o));
        return l;
    }

    public List<Map<String, Object>> subs(String catId) {
        List<Map<String, Object>> l = new ArrayList<>();
        Map<String, Object> c = cats.get(catId);
        if (c != null) for (Object o : Json.jl(c, "subchapters")) l.add(Json.map(o));
        return l;
    }

    public List<Map<String, Object>> levels(Map<String, Object> sub) {
        List<Map<String, Object>> l = new ArrayList<>();
        for (Object o : Json.jl(sub, "levels")) l.add(Json.map(o));
        return l;
    }

    public void saveCat(String id) {
        Map<String, Object> c = cats.get(id);
        if (c != null) write(new File(new File(packs, id), "category.json"), c);
    }

    public void saveCampaigns() { write(new File(root, "campaigns.json"), campaigns); }

    public BufferedImage bg(String name) {
        if (name == null || name.isEmpty()) return null;
        if (imgs.containsKey(name)) return imgs.get(name);
        BufferedImage im = null;
        try { File f = new File(back, name); if (f.isFile()) im = ImageIO.read(f); } catch (Exception ignored) { }
        imgs.put(name, im);
        return im;
    }

    public void clearImageCache() { imgs.clear(); }

    public static String slug(String s) {
        String r = s.toLowerCase().replaceAll("[^a-z0-9]+", "_").replaceAll("^_+|_+$", "");
        return r.isEmpty() ? "item_" + (System.currentTimeMillis() % 100000) : r;
    }

    /** base, base_2, base_3… hasta que no esté en used. */
    public static String unique(String base, Collection<String> used) {
        String id = base; int n = 2;
        while (used.contains(id)) id = base + "_" + n++;
        return id;
    }

    public Set<String> allStageIds() {
        Set<String> ids = new LinkedHashSet<>();
        for (String c : cats.keySet()) for (Map<String, Object> s : subs(c)) for (Map<String, Object> l : levels(s)) ids.add(Json.str(l, "stage_id", ""));
        return ids;
    }

    private static String read(File f) throws Exception { return new String(Vault.read(f), StandardCharsets.UTF_8); }

    /** Escritura atómica (archivo temporal + renombrar): un cierre a mitad de guardado no corrompe el JSON. */
    private static void write(File f, Object o) {
        if (Vault.key != null) return;                       // aventura cifrada: su contenido no se reescribe
        try {
            f.getParentFile().mkdirs();
            File tmp = new File(f.getParentFile(), f.getName() + ".tmp");
            Files.write(tmp.toPath(), Json.write(o).getBytes(StandardCharsets.UTF_8));
            try { Files.move(tmp.toPath(), f.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING, java.nio.file.StandardCopyOption.ATOMIC_MOVE); }
            catch (java.nio.file.AtomicMoveNotSupportedException e) { Files.move(tmp.toPath(), f.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING); }
        } catch (Exception e) { e.printStackTrace(); }
    }
}
