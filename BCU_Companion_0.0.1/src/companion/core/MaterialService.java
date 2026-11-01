package companion.core;

import companion.model.*;
import java.awt.Image;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;
import javax.imageio.ImageIO;
import javax.swing.ImageIcon;

/**
 * Materiales de evolución: definición (game_data/materials.json), imágenes (game_data/catfruits/), inventario (PlayerSave.items),
 * intercambio por XP / Cat Food y fusión de semillas (5 -> 1 fruta). Para añadir un material propio: Editor -> Materials.
 */
public final class MaterialService {
    public static final String PLACEHOLDER = "White_actinidia.png";
    /** Instancia de la app (para textos en servicios estáticos). */
    public static MaterialService INSTANCE;

    public final File dir, file;
    public boolean migrated;                          // true = se corrigieron ids de una versión anterior (hay que re-vincular los gatos)
    public final boolean fresh;                       // true = materials.json se creó ahora (primer arranque con esta versión)
    private final Map<String, Material> mats = new LinkedHashMap<>();
    private final Map<String, ImageIcon> cache = new HashMap<>();

    public MaterialService(File root) {
        dir = new File(root, "catfruits"); dir.mkdirs();
        file = new File(root, "materials.json");
        fresh = !file.isFile();
        if (!fresh) try {
            for (Object o : Json.list(Json.parse(new String(Vault.read(file), StandardCharsets.UTF_8)))) {
                Material m = Material.fromMap(o); if (!m.id.isEmpty()) mats.put(m.id, m);
            }
        } catch (Exception e) { e.printStackTrace(); }
        if (mats.isEmpty()) { defaults(); save(); }
        String[] col = {"purple", "red", "blue", "green", "yellow"};     // unitbuy.csv: las 5 frutas de color son 35-39 y la Epic 40
        for (int i = 0; i < col.length; i++) {
            Material m = mats.get(col[i] + "_actinidia");
            if (m != null && m.bcId == 30 + i) { m.bcId = 35 + i; migrated = true; }
        }
        Material ep = mats.get("catfruit_epic");
        if (migrated && ep != null && ep.bcId == 0) ep.bcId = 40;
        if (migrated) save();
        INSTANCE = this;
    }

    private void add(String id, String name, String img, int xp, int bc, String fuse) { mats.put(id, new Material(id, name, img, xp, 0, bc, fuse)); }

    /** Frutas y semillas de fábrica (valores de XP de la tabla del juego). La blanca vale 0 y es el modelo de fruta custom. */
    private void defaults() {
        String[] col = {"purple", "red", "blue", "green", "yellow"};
        for (int i = 0; i < col.length; i++) {
            String c = col[i], C = Character.toUpperCase(c.charAt(0)) + c.substring(1);
            add(c + "_actinidia", C + " Catfruit", C + "_actinidia.png", 50000, 35 + i, "");
            add("seed_" + c, C + " Catfruit Seed", "Seed_" + c + ".png", 5000, 30 + i, c + "_actinidia");
        }
        add("white_actinidia", "White Catfruit", "White_actinidia.png", 0, 0, "");
        add("seed_white", "White Catfruit Seed", "Seed_white.png", 0, 0, "white_actinidia");
        add("catfruit_epic", "Epic Catfruit", "Catfruit_icon.png", 500000, 40, "");
        add("seed_epic", "Epic Catfruit Seed", "Epic_Catfruit_Seed.png", 100000, 43, "catfruit_epic");
        add("catfruit_elder", "Elder Catfruit", "AncientFruit.png", 500000, 42, "");
        add("seed_elder", "Elder Catfruit Seed", "Elder_CatFruit_Seed.png", 5000, 41, "catfruit_elder");
        add("catfruit_aku", "Aku Catfruit", "AkuFruit2.png", 500000, 161, "");
        add("seed_aku", "Aku Catfruit Seed", "AkuSeed.png", 5000, 160, "catfruit_aku");
        add("catfruit_gold", "Gold Catfruit", "GoldenFruit.png", 1000000, 44, "");
        add("seed_gold", "Gold Catfruit Seed", "GoldSeed.png", 3000000, 164, "catfruit_gold");
    }

    public synchronized void save() {
        if (Vault.key != null) return;                       // aventura cifrada: solo lectura
        try {
            List<Object> l = new ArrayList<>();
            for (Material m : mats.values()) l.add(m.toMap());
            Files.write(file.toPath(), Json.write(l).getBytes(StandardCharsets.UTF_8));
        } catch (Exception e) { e.printStackTrace(); }
    }

    public synchronized Collection<Material> all() { return new ArrayList<>(mats.values()); }
    public synchronized List<String> ids() { return new ArrayList<>(mats.keySet()); }
    public synchronized Material get(String id) { return mats.get(id); }

    /** Reemplaza todas las definiciones (Editor -> Materials). */
    public synchronized void replaceAll(List<Material> l) {
        mats.clear(); cache.clear();
        for (Material m : l) mats.put(m.id, m);
        save();
    }

    /** Material del juego original por su id (gatyaitemD_<id>); si no existe se crea uno con la fruta blanca de modelo. */
    public synchronized Material forBc(int bcId) {
        for (Material m : mats.values()) if (m.bcId == bcId) return m;
        Material m = new Material("item_" + bcId, "Item " + bcId, PLACEHOLDER, 0, 0, bcId, "");
        mats.put(m.id, m); save();
        return m;
    }

    public String name(String id) {
        if ("xp".equals(id)) return "XP";
        if ("cat_food".equals(id)) return "Cat Food";
        Material m = get(id);
        return m == null || m.name.isEmpty() ? id : m.name;
    }

    /** Nombre legible desde cualquier parte. */
    public static String label(String id) { return INSTANCE == null ? id : INSTANCE.name(id); }

    /** Icono del material; XP, Cat Food y materiales sin imagen usan la fruta blanca como modelo. */
    public synchronized ImageIcon icon(String id, int size) {
        Material m = get(id);
        String img = m == null ? PLACEHOLDER : m.image;
        String key = img + "|" + size;
        ImageIcon ic = cache.get(key);
        if (ic != null) return ic;
        BufferedImage bi = read(img);
        if (bi == null) bi = read(PLACEHOLDER);
        if (bi == null) {                                      // sin ninguna imagen: círculo gris
            bi = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
            java.awt.Graphics2D g = bi.createGraphics(); g.setColor(java.awt.Color.LIGHT_GRAY); g.fillOval(4, 4, 56, 56); g.dispose();
        }
        double k = Math.min((double) size / bi.getWidth(), (double) size / bi.getHeight());
        ic = new ImageIcon(bi.getScaledInstance(Math.max(1, (int) (bi.getWidth() * k)), Math.max(1, (int) (bi.getHeight() * k)), Image.SCALE_SMOOTH));
        cache.put(key, ic);
        return ic;
    }

    private BufferedImage read(String name) {
        try { File f = new File(dir, name); return f.isFile() ? ImageIO.read(f) : null; } catch (Exception e) { return null; }
    }

    public synchronized void reloadImages() { cache.clear(); }

    // ---------------------------------------------------------------- inventario

    public int count(PlayerSave s, String id) {
        if ("xp".equals(id)) return s.xp;
        if ("cat_food".equals(id)) return s.catFood;
        Integer n = s.items.get(id);
        return n == null ? 0 : n;
    }

    public static void take(PlayerSave s, String id, int n) {
        int left = (s.items.containsKey(id) ? s.items.get(id) : 0) - n;
        if (left <= 0) s.items.remove(id); else s.items.put(id, left);
    }

    /** Vende n unidades por su recompensa de intercambio (XP y/o Cat Food). Devuelve null si salió bien, o el motivo. */
    public String exchange(PlayerSave s, String id, int n) {
        Material m = get(id);
        if (m == null) return "Material desconocido.";
        if (n <= 0 || count(s, id) < n) return "No tienes " + n + " de " + m.name + ".";
        take(s, id, n);
        s.xp = (int) Math.min(Integer.MAX_VALUE, (long) s.xp + (long) m.xp * n);
        s.catFood = (int) Math.min(Integer.MAX_VALUE, (long) s.catFood + (long) m.catFood * n);
        return null;
    }

    /** Fusiona semillas: FUSE semillas = 1 fruta, n veces. Devuelve null si salió bien, o el motivo. */
    public String fuse(PlayerSave s, String seedId, int n) {
        Material m = get(seedId);
        if (m == null || m.fuseTo.isEmpty()) return "Este material no es una semilla.";
        if (n <= 0 || count(s, seedId) < n * Material.FUSE) return "Necesitas " + Math.max(1, n) * Material.FUSE + " semillas.";
        take(s, seedId, n * Material.FUSE);
        s.addInventory(m.fuseTo, n);
        return null;
    }
}
