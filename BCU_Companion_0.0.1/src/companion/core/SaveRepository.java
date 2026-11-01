package companion.core;

import companion.model.*;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/**
 * Lee/escribe game_data/*.json. Si falta un archivo se crea con valores de fábrica.
 *
 * Sistema de saves (ranuras):
 *   game_data/saves/&lt;nombre&gt;.json      una ranura = un save completo (gatos, XP, Cat Food, equipo, stages, energía)
 *   game_data/saves/_active.txt         nombre de la ranura activa
 *   game_data/saves/backup/&lt;nombre&gt;.json.bak   copia de la versión anterior (se actualiza en cada guardado)
 *   game_data/user_profile/user_save.json  espejo del save activo (compatibilidad con versiones anteriores y BCUHook)
 * banners.json y catalog.json son del editor y se comparten entre todas las ranuras.
 */
public class SaveRepository {
    /** Resumen de una ranura para la lista de saves. */
    public static final class SlotInfo {
        public String name, player = "?";
        public int rank, cats, xp, catFood, cleared;
        public long modified;
    }

    public final File root;
    private String active;

    public SaveRepository(File root) { this.root = root; }

    public File saveFile()    { return new File(root, "user_profile/user_save.json"); }   // espejo del save activo
    public File bannersFile() { return new File(root, "banners.json"); }
    public File catalogFile() { return new File(root, "catalog.json"); }
    public File savesDir()    { return new File(root, "saves"); }
    public File slotFile(String name) { return new File(savesDir(), clean(name) + ".json"); }
    private File backupFile(String name) { return new File(new File(savesDir(), "backup"), clean(name) + ".json.bak"); }
    private File activeFile() { return new File(savesDir(), "_active.txt"); }

    /** Nombre válido como archivo (sin / \ : * ? " &lt; &gt; |). */
    public static String clean(String name) {
        String n = name == null ? "" : name.trim().replaceAll("[\\\\/:*?\"<>|]", "_").replaceAll("\\s+", " ");
        while (n.endsWith(".")) n = n.substring(0, n.length() - 1);
        return n.isEmpty() ? "Save" : (n.startsWith("_") ? "S" + n : n);   // "_active" está reservado
    }

    // ---------------------------------------------------------------- ranuras

    public List<String> slotNames() {
        File[] fs = savesDir().listFiles((d, n) -> n.toLowerCase(Locale.ROOT).endsWith(".json") && !n.startsWith("_"));
        List<String> l = new ArrayList<>();
        if (fs != null) for (File f : fs) l.add(f.getName().substring(0, f.getName().length() - 5));
        Collections.sort(l, String.CASE_INSENSITIVE_ORDER);
        return l;
    }

    public boolean exists(String name) {
        for (String n : slotNames()) if (n.equalsIgnoreCase(clean(name))) return true;
        return false;
    }

    /** Nombre libre a partir de uno deseado: "Save", "Save 2", "Save 3"... */
    public String uniqueName(String wanted) {
        String base = clean(wanted);
        if (!exists(base)) return base;
        for (int i = 2; ; i++) if (!exists(base + " " + i)) return base + " " + i;
    }

    /** Ranura activa. Si no hay ninguna, migra el save antiguo (user_profile/user_save.json) o crea "Save 1". */
    public synchronized String active() {
        if (active != null && slotFile(active).isFile()) return active;
        List<String> names = slotNames();
        if (names.isEmpty()) {
            PlayerSave first = null;
            Object legacy = read(saveFile());                    // save anterior al sistema de ranuras: se conserva
            if (legacy != null) first = PlayerSave.fromMap(Json.map(legacy));
            if (first == null) first = newSave(loadCatalog());
            writeSlot("Save 1", first);
            names = slotNames();
        }
        String saved = readText(activeFile());
        active = null;
        for (String n : names) if (n.equalsIgnoreCase(saved == null ? "" : saved.trim())) active = n;
        if (active == null) active = names.get(0);
        return active;
    }

    public synchronized void setActive(String name) {
        active = clean(name);
        writeText(activeFile(), active);
    }

    public PlayerSave loadSlot(String name) {
        Object o = readSlotJson(name);
        return o == null ? newSave(loadCatalog()) : PlayerSave.fromMap(Json.map(o));
    }

    public void writeSlot(String name, PlayerSave s) {
        File f = slotFile(name);
        try {                                                   // copia de la versión anterior antes de sobrescribir
            if (f.isFile() && f.length() > 0) {
                File b = backupFile(name);
                b.getParentFile().mkdirs();
                Files.copy(f.toPath(), b.toPath(), StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) { e.printStackTrace(); }
        write(f, s.toMap());
    }

    public void deleteSlot(String name) {
        slotFile(name).delete();
        backupFile(name).delete();
    }

    public boolean renameSlot(String from, String to) {
        File a = slotFile(from), b = slotFile(to);
        if (!a.isFile() || (b.exists() && !a.equals(b) && !clean(from).equalsIgnoreCase(clean(to)))) return false;
        try {
            Files.move(a.toPath(), b.toPath(), StandardCopyOption.REPLACE_EXISTING);
            File ba = backupFile(from);
            if (ba.isFile()) Files.move(ba.toPath(), backupFile(to).toPath(), StandardCopyOption.REPLACE_EXISTING);
            if (active != null && active.equalsIgnoreCase(clean(from))) setActive(to);
            return true;
        } catch (IOException e) { e.printStackTrace(); return false; }
    }

    public boolean copySlot(String from, String to) {
        File a = slotFile(from), b = slotFile(to);
        if (!a.isFile() || b.exists()) return false;
        try { Files.copy(a.toPath(), b.toPath()); return true; }
        catch (IOException e) { e.printStackTrace(); return false; }
    }

    /** Datos resumidos de cada ranura (para la ventana Saves). */
    public List<SlotInfo> slotInfos() {
        List<SlotInfo> out = new ArrayList<>();
        for (String n : slotNames()) {
            SlotInfo i = new SlotInfo();
            i.name = n; i.modified = slotFile(n).lastModified();
            try {
                PlayerSave s = loadSlot(n);
                i.player = s.playerName; i.rank = s.rank; i.cats = s.cats.size(); i.xp = s.xp; i.catFood = s.catFood; i.cleared = s.clearedStages.size();
            } catch (RuntimeException e) { i.player = "(ilegible)"; }
            out.add(i);
        }
        return out;
    }

    // ---------------------------------------------------------------- carga / guardado general

    /** Save de la ranura activa. */
    public PlayerSave loadSave() { return loadSlot(active()); }

    public List<Banner> loadBanners() {
        Object o = read(bannersFile());
        if (o == null) return Defaults.newBanners();
        List<Banner> l = new ArrayList<>();
        for (Object b : Json.list(Json.map(o).get("banners"))) l.add(Banner.fromMap(b));
        return l.isEmpty() ? Defaults.newBanners() : l;
    }

    public Catalog loadCatalog() {
        Object o = read(catalogFile());
        if (o == null) return Defaults.newCatalog();
        Catalog c = Catalog.fromMap(Json.map(o));
        Defaults.migrateStart(c);
        return c;
    }

    /** Guarda la ranura activa (+ espejo user_profile/user_save.json), banners y catálogo. */
    public void saveAll(PlayerSave s, List<Banner> banners, Catalog c) {
        writeSlot(active(), s);
        write(saveFile(), s.toMap());
        Map<String, Object> bm = new LinkedHashMap<>();
        List<Object> bl = new ArrayList<>();
        for (Banner b : banners) bl.add(b.toMap());
        bm.put("banners", bl);
        write(bannersFile(), bm);
        write(catalogFile(), c.toMap());
    }

    // ---------------------------------------------------------------- E/S

    /** Lee el JSON de una ranura; si está dañado intenta la copia de seguridad y aparta el archivo roto (nunca lo pisa). */
    private Object readSlotJson(String name) {
        File f = slotFile(name);
        if (!f.isFile()) return null;
        try { return Json.parse(new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8)); }
        catch (Exception e) {
            e.printStackTrace();
            try { Files.move(f.toPath(), new File(f.getParentFile(), clean(name) + ".corrupto-" + System.currentTimeMillis() + ".json.txt").toPath()); }
            catch (IOException ignored) { }
            return read(backupFile(name));
        }
    }

    /** Estado inicial de la aventura (initial_save.json); sin él, el de fábrica. */
    public PlayerSave newSave(Catalog c) {
        Object o = read(initialFile());
        return o == null ? Defaults.newSave(c) : PlayerSave.fromMap(Json.map(o));
    }

    public File initialFile() { return new File(root, "initial_save.json"); }

    /** Solo el save activo (aventuras bloqueadas: el contenido no se toca). */
    public void saveSlotOnly(PlayerSave s) { writeSlot(active(), s); write(saveFile(), s.toMap()); }

    private Object read(File f) {
        try { return f.isFile() ? Json.parse(new String(Vault.read(f), StandardCharsets.UTF_8)) : null; }
        catch (Exception e) { e.printStackTrace(); return null; }
    }

    private String readText(File f) {
        try { return f.isFile() ? new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8).trim() : null; }
        catch (IOException e) { return null; }
    }

    private void writeText(File f, String s) {
        try { f.getParentFile().mkdirs(); Files.write(f.toPath(), s.getBytes(StandardCharsets.UTF_8)); }
        catch (IOException e) { e.printStackTrace(); }
    }

    /** Escritura atómica: se escribe a un temporal y se renombra, así un corte a mitad no deja el save a medias. */
    private void write(File f, Object o) {
        try {
            f.getParentFile().mkdirs();
            File tmp = new File(f.getParentFile(), f.getName() + ".tmp");
            Files.write(tmp.toPath(), Json.write(o).getBytes(StandardCharsets.UTF_8));
            try { Files.move(tmp.toPath(), f.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE); }
            catch (AtomicMoveNotSupportedException e) { Files.move(tmp.toPath(), f.toPath(), StandardCopyOption.REPLACE_EXISTING); }
        } catch (IOException e) { e.printStackTrace(); }
    }
}
