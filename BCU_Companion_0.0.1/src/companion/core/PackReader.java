package companion.core;

import companion.core.compat.PackCoreReader;
import companion.model.CoreVersion;
import companion.model.PackInfo;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;

/**
 * Lee los packs de BCU desde disco (sin usar BCU_java_util):
 *   workspace/&lt;id&gt;/pack.json          → legible: desc.names, mc.maps.data[{ind,val{names,list.data[{ind,val{names}}]}}]
 *   packs/&lt;id&gt;.pack.bcuzip             → cifrado: solo se conoce el id (no se pueden listar sus stages)
 * Es tolerante: si una clave falta, usa valores por defecto en vez de fallar.
 */
public final class PackReader {
    private PackReader() {}

    /** Todos los packs que BCU puede abrir (legibles primero). */
    public static List<PackInfo> scan(BcuLocator bcu) {
        Map<String, PackInfo> out = new LinkedHashMap<>();
        File[] ws = bcu.workspace().listFiles(File::isDirectory);
        if (ws != null) {
            Arrays.sort(ws);
            for (File d : ws) {
                if (d.getName().startsWith("_") || d.getName().startsWith(".")) continue;
                File pj = new File(d, "pack.json");
                if (!pj.isFile()) continue;
                try { PackInfo p = read(d.getName(), pj); out.put(p.id, p); }
                catch (Exception e) { System.err.println("PackReader: no se pudo leer " + pj + ": " + e); }
            }
        }
        for (File dir : new File[]{bcu.packs(), bcu.workspace()}) {
            File[] zs = dir.listFiles((d, n) -> n.toLowerCase().endsWith(".bcuzip"));
            if (zs == null) continue;
            Arrays.sort(zs);
            for (File z : zs) {
                String id = z.getName().replaceAll("(?i)\\.(pack\\.)?bcuzip$", "");
                if (out.containsKey(id)) continue;
                PackInfo p = new PackInfo(id);
                p.readable = false;
                p.core = PackCoreReader.fromZip(z);   // la descripción se puede leer aunque el contenido no
                out.put(id, p);
            }
        }
        return new ArrayList<>(out.values());
    }

    public static PackInfo find(BcuLocator bcu, String packId) {
        for (PackInfo p : scan(bcu)) if (p.id.equals(packId)) return p;
        return null;
    }

    static PackInfo read(String folder, File packJson) throws Exception {
        Map<String, Object> root = Json.map(Json.parse(new String(Files.readAllBytes(packJson.toPath()), StandardCharsets.UTF_8)));
        Map<String, Object> desc = Json.map(root.get("desc"));
        PackInfo p = new PackInfo(Json.str(desc, "id", folder));
        String n = text(desc.get("names"));
        if (n.isEmpty()) n = Json.str(desc, "name", "");
        if (!n.isEmpty()) p.name = n;
        p.core = CoreVersion.parse(Json.str(desc, "BCU_VERSION", ""));

        for (Map<String, Object> me : entries(Json.map(Json.map(root.get("mc")).get("maps")))) {
            Map<String, Object> mv = Json.map(me.get("val"));
            int mi = Json.i(me.get("ind"), p.maps.size());
            PackInfo.Map m = new PackInfo.Map(mi, nameOf(mv, "Mapa " + mi));
            for (Map<String, Object> se : entries(Json.map(mv.get("list")))) {
                int si = Json.i(se.get("ind"), m.stages.size());
                m.stages.add(new PackInfo.Stage(si, nameOf(Json.map(se.get("val")), "Stage " + si)));
            }
            p.maps.add(m);
        }
        return p;
    }

    /** FixIndexMap serializado: {"data":[{"ind":n,"val":{...}}], "order":[...]} */
    private static List<Map<String, Object>> entries(Map<String, Object> fim) {
        List<Map<String, Object>> l = new ArrayList<>();
        for (Object o : Json.list(fim.get("data"))) l.add(Json.map(o));
        return l;
    }

    private static String nameOf(Map<String, Object> v, String def) {
        String s = text(v.get("names"));
        if (s.isEmpty()) s = Json.str(v, "name", "");
        return s.isEmpty() ? def : s;
    }

    /** Códigos de idioma de BCU: nunca son un nombre (antes salía "en" como nombre de pack/mapa/stage). */
    private static final Set<String> LOCALES = new HashSet<>(Arrays.asList(
            "en", "jp", "ja", "kr", "ko", "tw", "zh", "cn", "fr", "de", "it", "es", "th", "ru", "pt", "id", "ar", "tr", "vi",
            "zh-tw", "zh_tw", "zh-cn", "zh_cn", "en-us", "en_us"));

    private static boolean isLocale(String s) { return LOCALES.contains(s.trim().toLowerCase(Locale.ROOT)); }

    /** Primer nombre real dentro de un MultiLangData ({"dat":{"EN":"x"}}, {"dat":[{"key":"en","val":"x"}]}, ["en","x"]…). */
    static String text(Object o) {
        if (o instanceof String) { String s = ((String) o).trim(); return isLocale(s) ? "" : s; }
        if (o instanceof Map) {
            Map<?, ?> m = (Map<?, ?>) o;
            for (String k : new String[]{"val", "value", "name", "text"})           // entrada {clave, valor}: el nombre es el valor
                if (m.containsKey(k)) { String s = text(m.get(k)); if (!s.isEmpty()) return s; }
            Object en = null;
            for (Map.Entry<?, ?> e : m.entrySet()) if (String.valueOf(e.getKey()).equalsIgnoreCase("en")) en = e.getValue();
            if (en != null) { String s = text(en); if (!s.isEmpty()) return s; }   // preferir inglés
            for (Object v : m.values()) { String s = text(v); if (!s.isEmpty()) return s; }
        }
        if (o instanceof List) {
            List<?> l = (List<?>) o;
            if (l.size() == 2 && l.get(0) instanceof String && l.get(1) instanceof String) return text(l.get(1));
            for (Object v : l) { String s = text(v); if (!s.isEmpty()) return s; }
        }
        return "";
    }
}
