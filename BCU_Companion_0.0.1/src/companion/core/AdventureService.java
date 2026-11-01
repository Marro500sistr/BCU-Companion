package companion.core;

import companion.model.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;
import java.util.zip.*;

/**
 * Packs de aventura (.advpack). Una aventura = campañas, categorías, capítulos, niveles, catálogo de gatos (stats, tienda, evoluciones),
 * banners, materiales con sus imágenes y el estado inicial del jugador. Instalada vive en game_data/adventures/&lt;id&gt;/ con su propio save.
 * Protección: 0 libre | 1 bloqueada (se juega sin contraseña, la contraseña desbloquea la edición) | 2 requiere contraseña para abrirla.
 */
public final class AdventureService {
    public static final class Meta {
        public String id = "", name = "", author = "", desc = "", version = "1.0", salt = "", wrap = "", kobf = "";
        public int lock;

        public String lockText() { return lock == 0 ? "Sin protección" : lock == 1 ? "Bloqueada (no editable)" : "Contraseña para abrir"; }

        Map<String, Object> toMap() {
            return Json.mk("id", id, "name", name, "author", author, "description", desc, "version", version, "lock", lock, "salt", salt, "wrap", wrap, "kobf", kobf);
        }

        static Meta fromMap(Object o) {
            Map<String, Object> m = Json.map(o);
            Meta x = new Meta();
            x.id = Json.str(m, "id", ""); x.name = Json.str(m, "name", x.id); x.author = Json.str(m, "author", ""); x.desc = Json.str(m, "description", "");
            x.version = Json.str(m, "version", "1.0"); x.lock = Json.i(m.get("lock"), 0);
            x.salt = Json.str(m, "salt", ""); x.wrap = Json.str(m, "wrap", ""); x.kobf = Json.str(m, "kobf", "");
            return x;
        }
    }

    private static final String[] CONTENT = {"campaigns.json", "banners.json", "catalog.json", "materials.json", "initial_save.json"};
    private static final String[] IMAGES = {"backstages", "catfruits", "icons"};

    public final File globalRoot, advDir, appDir;

    public AdventureService(File globalRoot, File appDir) { this.globalRoot = globalRoot; this.appDir = appDir; advDir = new File(globalRoot, "adventures"); }

    public File rootOf(String id) { return new File(advDir, id); }

    public List<Meta> list() {
        List<Meta> l = new ArrayList<>();
        File[] ds = advDir.listFiles(File::isDirectory);
        if (ds != null) { Arrays.sort(ds); for (File d : ds) { Meta m = get(d.getName()); if (m != null) l.add(m); } }
        return l;
    }

    public Meta get(String id) {
        try {
            File f = new File(rootOf(id), "adventure.json");
            return f.isFile() ? Meta.fromMap(Json.parse(new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8))) : null;
        } catch (Exception e) { return null; }
    }

    public void saveMeta(Meta m) throws IOException {
        File d = rootOf(m.id); d.mkdirs();
        Files.write(new File(d, "adventure.json").toPath(), Json.write(m.toMap()).getBytes(StandardCharsets.UTF_8));
    }

    public String active() {
        try { File f = new File(globalRoot, "active_adventure.txt"); return f.isFile() ? new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8).trim() : ""; }
        catch (IOException e) { return ""; }
    }

    public void setActive(String id) {
        try { globalRoot.mkdirs(); Files.write(new File(globalRoot, "active_adventure.txt").toPath(), id.getBytes(StandardCharsets.UTF_8)); } catch (IOException ignored) { }
    }

    public String newId(String name) {
        String b = name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("^-|-$", "");
        if (b.isEmpty()) b = "aventura";
        String id = b;
        for (int i = 2; rootOf(id).exists(); i++) id = b + "-" + i;
        return id;
    }

    /** Aventura vacía (se rellena con los datos de ejemplo al abrirla). */
    public Meta create(String name) throws IOException {
        Meta m = new Meta(); m.name = name; m.id = newId(name);
        saveMeta(m);
        return m;
    }

    /** Clave K de la aventura: bloqueada = automática (pw null); con contraseña se comprueba contra la clave envuelta. */
    public byte[] keyFor(Meta m, String pw) throws Exception {
        if (m.lock == 0) return null;
        if (m.lock == 1 && pw == null) return Vault.obf(Base64.getDecoder().decode(m.kobf));
        return Vault.dec(Base64.getDecoder().decode(m.wrap), Vault.kdf(pw == null ? "" : pw, Base64.getDecoder().decode(m.salt)));
    }

    /** Estado inicial del jugador = el save activo (nuevos saves y Reset de esta aventura empiezan desde aquí). */
    public void setInitial(AppContext ctx) throws IOException {
        Files.write(ctx.repo.initialFile().toPath(), Json.write(ctx.save.toMap()).getBytes(StandardCharsets.UTF_8));
    }

    // ---------------------------------------------------------------- exportar

    public void export(AppContext ctx, Meta m, String password, int lock, boolean saveAsInitial, File dest) throws Exception {
        File root = ctx.repo.root;
        Map<String, byte[]> json = new LinkedHashMap<>(), plain = new LinkedHashMap<>(), units = new LinkedHashMap<>();
        for (String n : CONTENT) if (!n.equals("initial_save.json") && new File(root, n).isFile()) json.put(n, Vault.read(new File(root, n)));
        File[] cats = new File(root, "packs").listFiles(File::isDirectory);
        if (cats != null) for (File c : cats) { File f = new File(c, "category.json"); if (f.isFile()) json.put("packs/" + c.getName() + "/category.json", Vault.read(f)); }
        byte[] init = saveAsInitial ? Json.write(ctx.save.toMap()).getBytes(StandardCharsets.UTF_8)
                : ctx.repo.initialFile().isFile() ? Vault.read(ctx.repo.initialFile()) : Json.write(Defaults.newSave(ctx.catalog).toMap()).getBytes(StandardCharsets.UTF_8);
        json.put("initial_save.json", init);
        for (String d : IMAGES) tree(plain, new File(root, d), d);
        Set<String> packIds = new TreeSet<>();
        for (String k : ctx.catalog.cats.keySet()) { try { String p = CatRef.parse(k).pack; if (!"000000".equals(p)) packIds.add(p); } catch (RuntimeException ignored) { } }
        for (String p : packIds) tree(units, new File(appDir, "unit/" + p), "unit/" + p);   // iconos de gatos custom

        m.lock = lock; m.salt = m.wrap = m.kobf = "";
        byte[] k = null;
        if (lock != 0) {
            k = Vault.random(32);
            byte[] salt = Vault.random(16);
            m.salt = Base64.getEncoder().encodeToString(salt);
            m.wrap = Base64.getEncoder().encodeToString(Vault.enc(k, Vault.kdf(password, salt)));
            if (lock == 1) m.kobf = Base64.getEncoder().encodeToString(Vault.obf(k));
        }
        try (ZipOutputStream z = new ZipOutputStream(new FileOutputStream(dest))) {
            put(z, "adventure.json", Json.write(m.toMap()).getBytes(StandardCharsets.UTF_8));
            for (Map.Entry<String, byte[]> e : json.entrySet()) put(z, "data/" + e.getKey(), k == null ? e.getValue() : Vault.enc(e.getValue(), k));
            for (Map.Entry<String, byte[]> e : plain.entrySet()) put(z, "data/" + e.getKey(), e.getValue());
            for (Map.Entry<String, byte[]> e : units.entrySet()) put(z, e.getKey(), e.getValue());
        }
    }

    private static void put(ZipOutputStream z, String name, byte[] b) throws IOException { z.putNextEntry(new ZipEntry(name)); z.write(b); z.closeEntry(); }

    private static void tree(Map<String, byte[]> out, File f, String rel) throws IOException {
        if (f.isDirectory()) { File[] fs = f.listFiles(); if (fs != null) for (File c : fs) tree(out, c, rel + "/" + c.getName()); }
        else if (f.isFile() && !f.getName().equalsIgnoreCase("LEEME.txt")) out.put(rel, Files.readAllBytes(f.toPath()));
    }

    // ---------------------------------------------------------------- importar

    public static Meta readMeta(File pack) throws IOException {
        try (ZipFile z = new ZipFile(pack)) {
            ZipEntry e = z.getEntry("adventure.json");
            if (e == null) throw new IOException("No es un pack de aventura (.advpack).");
            Meta m = Meta.fromMap(Json.parse(new String(readAll(z.getInputStream(e)), StandardCharsets.UTF_8)));
            if (!m.id.matches("[A-Za-z0-9_-]+")) throw new IOException("El pack tiene un id no válido.");
            return m;
        } catch (IOException ex) { throw ex; } catch (Exception ex) { throw new IOException("Pack dañado: " + ex.getMessage()); }
    }

    /** Instala (o actualiza) el pack. Si ya existía se reemplaza su contenido, pero se conservan los saves del jugador. */
    public Meta install(File pack) throws Exception {
        Meta m = readMeta(pack);
        File dir = rootOf(m.id);
        if (dir.isDirectory()) { File[] fs = dir.listFiles(); if (fs != null) for (File f : fs) if (!f.getName().equals("saves") && !f.getName().equals("backups")) delete(f); }
        dir.mkdirs();
        String base = dir.getCanonicalPath() + File.separator, ubase = new File(appDir, "unit").getCanonicalPath() + File.separator;
        try (ZipFile z = new ZipFile(pack)) {
            for (Enumeration<? extends ZipEntry> en = z.entries(); en.hasMoreElements(); ) {
                ZipEntry e = en.nextElement();
                if (e.isDirectory()) continue;
                String n = e.getName();
                File out; String b;
                if (n.startsWith("data/")) { out = new File(dir, n.substring(5)); b = base; }
                else if (n.startsWith("unit/")) { out = new File(appDir, n); b = ubase; if (out.exists()) continue; }
                else continue;
                if (!out.getCanonicalPath().startsWith(b)) continue;                 // protección contra rutas con ".."
                out.getParentFile().mkdirs();
                Files.write(out.toPath(), readAll(z.getInputStream(e)));
            }
        }
        saveMeta(m);
        return m;
    }

    /** Quita la protección con la contraseña: el contenido queda descifrado y editable en esta instalación. */
    public void unlock(Meta m, String password) throws Exception {
        byte[] k = Vault.dec(Base64.getDecoder().decode(m.wrap), Vault.kdf(password, Base64.getDecoder().decode(m.salt)));   // falla si la contraseña es incorrecta
        decryptTree(rootOf(m.id), k, true);
        m.lock = 0; m.salt = m.wrap = m.kobf = "";
        saveMeta(m);
    }

    private static void decryptTree(File f, byte[] k, boolean top) throws Exception {
        if (f.isDirectory()) {
            if (top || (!f.getName().equals("saves") && !f.getName().equals("backups"))) { File[] fs = f.listFiles(); if (fs != null) for (File c : fs) decryptTree(c, k, false); }
        } else if (f.getName().endsWith(".json") && !f.getName().equals("adventure.json")) {
            byte[] b = Files.readAllBytes(f.toPath());
            if (Vault.isEnc(b)) Files.write(f.toPath(), Vault.dec(b, k));
        }
    }

    public void delete(String id) { delete(rootOf(id)); }

    private static void delete(File f) {
        File[] fs = f.listFiles();
        if (fs != null) for (File c : fs) delete(c);
        f.delete();
    }

    private static byte[] readAll(InputStream in) throws IOException {
        try (InputStream i = in) {
            ByteArrayOutputStream o = new ByteArrayOutputStream();
            byte[] b = new byte[8192]; int n;
            while ((n = i.read(b)) > 0) o.write(b, 0, n);
            return o.toByteArray();
        }
    }
}
