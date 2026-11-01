package companion.core;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.zip.*;

/**
 * Backups = DATOS DEL PROGRAMA (game_data/backups/AAAAMMDD_HHMMSS_motivo.zip).
 * Cada backup guarda todo lo que define las campañas: campaigns.json, packs/&lt;categoria&gt;/category.json
 * (mapas y niveles del Editor), banners.json y catalog.json (gatos, tienda, evoluciones).
 *
 * NO incluye el progreso del jugador: eso son los Saves (game_data/saves), que tienen su propia ventana.
 * NO se crean solos: solo cuando el jugador pulsa "Backup now" (o elige "Backup y ..." en un aviso de borrado).
 * Nada se borra solo: el jugador elimina los que quiera desde la ventana Backups.
 */
public final class BackupService {
    public static final class Info {
        public File file; public String when, reason, summary; public long size;
    }

    private final File root, dir;

    public BackupService(File root) {
        this.root = root;
        this.dir = new File(root, "backups");
    }

    public File dir() { return dir; }

    // ------------------------------------------------------------ crear

    /** Archivos que se respaldan, por ruta relativa a game_data. */
    private SortedMap<String, File> collect() {
        SortedMap<String, File> m = new TreeMap<>();
        for (String n : new String[]{"campaigns.json", "banners.json", "catalog.json"}) { File f = new File(root, n); if (f.isFile()) m.put(n, f); }
        File[] cats = new File(root, "packs").listFiles(File::isDirectory);
        if (cats != null) for (File c : cats) { File f = new File(c, "category.json"); if (f.isFile()) m.put("packs/" + c.getName() + "/category.json", f); }
        return m;
    }

    /**
     * Crea un backup ahora (siempre a petición del jugador). Devuelve el zip creado,
     * o null si no hay nada que copiar o si el contenido es idéntico al del backup más reciente.
     * Antes hay que volcar los editores a disco (AppContext.saveNow()).
     */
    public synchronized File create(String reason) { return create(reason, null); }

    /** Igual que create(reason) pero incluyendo además el save indicado (p. ej. antes de borrarlo): se guarda como saves/&lt;nombre&gt;.json. */
    public synchronized File create(String reason, File saveFile) {
        try {
            SortedMap<String, File> files = collect();
            if (saveFile != null && saveFile.isFile()) files.put("saves/" + saveFile.getName(), saveFile);
            if (files.isEmpty()) return null;
            Map<String, byte[]> data = new LinkedHashMap<>();
            MessageDigest md = MessageDigest.getInstance("SHA-1");
            for (Map.Entry<String, File> e : files.entrySet()) {
                byte[] b = Files.readAllBytes(e.getValue().toPath());
                data.put(e.getKey(), b);
                md.update(e.getKey().getBytes(StandardCharsets.UTF_8)); md.update(b);
            }
            StringBuilder hex = new StringBuilder();
            for (byte x : md.digest()) hex.append(String.format("%02x", x));
            String hash = hex.toString();
            List<Info> l = list();
            if (!l.isEmpty() && hash.equals(commentOf(l.get(0).file))) return null;
            dir.mkdirs();
            String stamp = new SimpleDateFormat("yyyyMMdd_HHmmss").format(new Date());
            String tag = SaveRepository.clean(reason).replace(' ', '-');
            File out = new File(dir, stamp + "_" + tag + ".zip");
            for (int i = 2; out.exists(); i++) out = new File(dir, stamp + "_" + tag + "_" + i + ".zip");
            File tmp = new File(dir, out.getName() + ".tmp");
            try (ZipOutputStream z = new ZipOutputStream(new FileOutputStream(tmp))) {
                z.setComment(hash);
                z.putNextEntry(new ZipEntry("_info.txt"));
                z.write((reason + "\n" + describe(data)).getBytes(StandardCharsets.UTF_8));
                z.closeEntry();
                for (Map.Entry<String, byte[]> e : data.entrySet()) { z.putNextEntry(new ZipEntry(e.getKey())); z.write(e.getValue()); z.closeEntry(); }
            }
            if (!tmp.renameTo(out)) Files.move(tmp.toPath(), out.toPath());
            return out;
        } catch (Exception e) { e.printStackTrace(); return null; }
    }

    /** Resumen legible del contenido: "3 categorías, 12 niveles, 1 banners, 10 gatos en catálogo". */
    private static String describe(Map<String, byte[]> data) {
        int cats = 0, levels = 0, banners = 0, catalog = 0, saves = 0;
        for (Map.Entry<String, byte[]> e : data.entrySet()) {
            String n = e.getKey();
            if (n.startsWith("saves/") && n.endsWith(".json")) { saves++; continue; }
            try {
                Object o = Json.parse(new String(e.getValue(), StandardCharsets.UTF_8));
                if (n.startsWith("packs/")) {
                    cats++;
                    for (Object sc : Json.jl(Json.map(o), "subchapters")) levels += Json.jl(Json.map(sc), "levels").size();
                } else if (n.equals("banners.json")) banners = Json.list(Json.map(o).get("banners")).size();
                else if (n.equals("catalog.json")) catalog = Json.map(o).size();
            } catch (Exception ignored) { }
        }
        return cats + " categorías, " + levels + " niveles, " + banners + " banners, " + catalog + " gatos en catálogo" + (saves > 0 ? ", " + saves + " save" : "");
    }

    // ------------------------------------------------------------ listar / restaurar / borrar

    /** Backups existentes, el más reciente primero. */
    public List<Info> list() {
        File[] fs = dir.listFiles((d, n) -> n.endsWith(".zip"));
        List<File> files = fs == null ? new ArrayList<File>() : new ArrayList<>(Arrays.asList(fs));
        Collections.sort(files, (a, b) -> b.getName().compareTo(a.getName()));
        List<Info> out = new ArrayList<>();
        for (File f : files) {
            Info i = new Info();
            i.file = f; i.size = f.length();
            String n = f.getName();
            i.when = n.length() >= 15 ? n.substring(6, 8) + "/" + n.substring(4, 6) + "/" + n.substring(0, 4) + " " + n.substring(9, 11) + ":" + n.substring(11, 13) + ":" + n.substring(13, 15) : n;
            i.reason = i.summary = "";
            try (ZipFile z = new ZipFile(f)) {
                ZipEntry e = z.getEntry("_info.txt");
                if (e != null) {
                    String[] p = new String(readAll(z.getInputStream(e)), StandardCharsets.UTF_8).split("\n", 2);
                    i.reason = p[0]; i.summary = p.length > 1 ? p[1] : "";
                }
            } catch (Exception ignored) { }
            out.add(i);
        }
        return out;
    }

    /** Peso total de todos los backups, en bytes. */
    public long totalSize() {
        long t = 0;
        for (Info i : list()) t += i.size;
        return t;
    }

    /** Borra un backup. Devuelve true si se eliminó. */
    public boolean delete(File zip) {
        return zip != null && zip.getParentFile() != null && zip.getParentFile().equals(dir) && zip.getName().endsWith(".zip") && zip.delete();
    }

    /** Borra todos los backups. Devuelve cuántos se eliminaron. */
    public int deleteAll() {
        int n = 0;
        for (Info i : list()) if (delete(i.file)) n++;
        File[] tmps = dir.listFiles((d, nm) -> nm.endsWith(".tmp"));
        if (tmps != null) for (File t : tmps) t.delete();
        return n;
    }

    /**
     * Restaura los datos del programa de un backup (campañas, niveles, banners y catálogo).
     * Los Saves del jugador no se sobrescriben: si el backup trae un save (copia hecha antes de borrarlo) solo se devuelve
     * cuando ya no existe; los saves actuales nunca se pisan ni se borran.
     * Después hay que reiniciar el Companion (los editores abiertos tienen los datos viejos en memoria).
     */
    public synchronized void restore(File zip) throws Exception {
        // se lee todo antes de borrar nada: si el zip está dañado, no se pierde lo actual
        Map<String, byte[]> data = new LinkedHashMap<>();
        try (ZipFile z = new ZipFile(zip)) {
            for (Enumeration<? extends ZipEntry> en = z.entries(); en.hasMoreElements(); ) {
                ZipEntry e = en.nextElement();
                String n = e.getName();
                if (n.startsWith("_") || n.contains("..") || e.isDirectory()) continue;
                data.put(n, readAll(z.getInputStream(e)));
            }
        }
        if (data.isEmpty()) throw new IOException("El backup no contiene datos del programa.");
        File[] cats = new File(root, "packs").listFiles(File::isDirectory);
        if (cats != null) for (File c : cats) new File(c, "category.json").delete();
        for (Map.Entry<String, byte[]> e : data.entrySet()) {
            File out = new File(root, e.getKey());
            if (e.getKey().startsWith("saves/") && (out.exists() || !e.getKey().endsWith(".json"))) continue;   // nunca pisa un save actual
            out.getParentFile().mkdirs();
            Files.write(out.toPath(), e.getValue());
        }
    }

    private static String commentOf(File f) {
        try (ZipFile z = new ZipFile(f)) { return z.getComment(); } catch (Exception e) { return null; }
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
