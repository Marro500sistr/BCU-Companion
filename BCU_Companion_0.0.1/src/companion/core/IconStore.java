package companion.core;

import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.*;
import javax.imageio.ImageIO;
import javax.swing.ImageIcon;
import javax.swing.SwingUtilities;

/**
 * Iconos de unidades, leídos de BCU igual que lo hace BCU (common.util.unit.Form / AnimUD):
 *
 *   org/unit/&lt;NNN&gt;/&lt;f|c|s|u&gt;/uni&lt;NNN&gt;_&lt;f|c|s|u&gt;00.png     icono de despliegue (el de las listas de BCU)
 *   org/unit/&lt;NNN&gt;/&lt;f|c|s|u&gt;/edi&lt;NNN&gt;_&lt;f|c|s|u&gt;.png        imagen de la ficha (respaldo)
 *   org/data/uni.imgcut                                  recorte del icono dentro del png (BCU: unicut)
 *
 * Orden de búsqueda para una unidad "pack/id" y su forma:
 *   1) game_data/icons/ (tus propios iconos): "pack_id-forma.png", "pack_id.png" o "id-forma.png"
 *   2) unidades originales (pack 000000): ruta directa en org/unit (sin escanear nada, es instantáneo)
 *   3) packs propios: workspace/&lt;pack&gt;/units/&lt;id&gt;/.../uni*.png (índice en segundo plano) y, si la ruta de org/unit
 *      difiere en tu versión de BCU, también se indexa org/unit entero como respaldo.
 * Si falta la forma pedida se usa la anterior (una unidad sin forma "u" muestra la "s").
 */
public final class IconStore {
    private static final Pattern BC_UNI = Pattern.compile("(?i)^uni0*(\\d+)_([fcsu])\\d*\\.png$");
    private static final Pattern BC_UDI = Pattern.compile("(?i)^(?:udi|edi)0*(\\d+)_([fcsu])\\d*\\.png$");
    private static final String FORMS = "fcsu";
    private static final String DEFAULT_PACK = "000000";
    private static final int MAX_FILES = 300000;

    private final File userDir, orgDir, workspaceDir;
    /** BCU_Companion/unit: tus propias imágenes, con la misma arquitectura que org/unit de BCU (unit/000/f/uni000_f.png). */
    public final File customDir;
    private final Map<String, File> uni = new ConcurrentHashMap<>(), udi = new ConcurrentHashMap<>();
    private final Map<String, ImageIcon> cache = new HashMap<>();
    private int[] cut;                       // x,y,w,h de org/data/uni.imgcut (null = recorte automático)
    private volatile boolean ready;
    private int scanned;

    public IconStore(File root, File appDir, File bcuDir, Runnable onReady) {
        userDir = new File(root, "icons");
        customDir = new File(appDir, "unit");
        prepareCustomDir();
        orgDir = new File(bcuDir, "org");
        workspaceDir = new File(bcuDir, "workspace");
        cut = readUniCut(new File(orgDir, "data/uni.imgcut"));
        Thread t = new Thread(() -> {
            walk(new File(orgDir, "unit"), 0);
            walk(workspaceDir, 0);
            ready = true;
            System.out.println("Companion: iconos de unidades — org/unit " + (hasOrgUnits() ? "OK" : "NO ENCONTRADO en " + orgDir)
                    + "; indexados: " + uni.size() + " (uni) + " + udi.size() + " (udi/edi)");
            if (onReady != null) SwingUtilities.invokeLater(onReady);
        }, "icon-index");
        t.setDaemon(true);
        t.start();
    }

    /** Crea la carpeta unit/ (y un LEEME) si no existe, para que el usuario solo tenga que copiar sus unidades dentro. */
    private void prepareCustomDir() {
        try {
            customDir.mkdirs();
            File r = new File(customDir, "LEEME.txt");
            if (!r.exists()) Files.write(r.toPath(), String.join("\r\n",
                    "Imagenes de unidades del BCU Companion",
                    "",
                    "Copia aqui las carpetas de tus unidades con la misma arquitectura que org/unit de BCU:",
                    "  unit/000/f/uni000_f.png      <- icono 110x85 (el que se usa en las listas)",
                    "  unit/000/c/uni000_c.png",
                    "  unit/000/s/uni000_s.png",
                    "  unit/001/f/uni001_f.png ...",
                    "f = forma normal, c = evolucionada, s = true form, u = ultra (forma 0,1,2,3).",
                    "",
                    "Orden de busqueda dentro de cada forma: uniNNN_X.png, uniNNN_X00.png (128x128, se recorta), udiNNN_X.png, ediNNN_X.png.",
                    "Si falta una forma se usa la anterior. El resto de archivos (maanim, mamodel, imgcut, csv) se ignoran.",
                    "Packs propios: unit/<id_del_pack>/<NNN>/<f|c|s|u>/uni<NNN>_<f|c|s|u>.png",
                    "Despues de copiar imagenes pulsa Progress > Reload images (o reinicia el Companion).", "").getBytes(StandardCharsets.UTF_8));
        } catch (Exception ignored) { }
    }

    /** Cantidad de unidades (carpetas numéricas) que hay en unit/. */
    public int customUnits() {
        File[] fs = customDir.listFiles((d, n) -> n.matches("\\d+") && new File(d, n).isDirectory());
        return fs == null ? 0 : fs.length;
    }

    /** Olvida las imágenes ya cargadas (tras copiar archivos nuevos a unit/). */
    public synchronized void reload() { cache.clear(); }

    private File custom(String pack, int uid, int top) {
        File base = DEFAULT_PACK.equals(pack) ? customDir : new File(customDir, pack);
        String[] pre = {"uni", "uni", "udi", "edi"}, suf = {"", "00", "", ""};
        for (int fm = top; fm >= 0; fm--) {
            String x = String.valueOf(FORMS.charAt(fm));
            for (int i = 0; i < pre.length; i++) {
                File f = new File(base, trio(uid) + "/" + x + "/" + pre[i] + trio(uid) + "_" + x + suf[i] + ".png");
                if (f.isFile()) return f;
            }
        }
        return null;
    }

    /** true si existe org/unit de BCU (de ahí salen los iconos de las unidades originales). */
    public boolean hasOrgUnits() { return new File(orgDir, "unit").isDirectory(); }

    public File orgUnitDir() { return new File(orgDir, "unit"); }

    // ---------------------------------------------------------------- búsqueda

    private static String trio(int n) { return String.format("%03d", n); }

    /** Ruta directa de BCU para una unidad original: org/unit/000/f/uni000_f00.png */
    private File bcPath(int unit, int form, String prefix, String suffix) {
        String s = String.valueOf(FORMS.charAt(form));
        return new File(orgDir, "unit/" + trio(unit) + "/" + s + "/" + prefix + trio(unit) + "_" + s + suffix + ".png");
    }

    private File find(String key, int form) {
        String flat = key.replace('/', '_');
        String unit = key.substring(key.indexOf('/') + 1);
        String[] own = {flat + "-" + form + ".png", flat + ".png", unit + "-" + form + ".png"};
        for (String n : own) { File f = new File(userDir, n); if (f.isFile()) return f; }

        int slash = key.indexOf('/');
        String pack = slash < 0 ? DEFAULT_PACK : key.substring(0, slash);
        int uid = -1;
        try { uid = Integer.parseInt(unit.trim()); } catch (NumberFormatException ignored) { }
        int top = Math.min(form, FORMS.length() - 1);

        if (uid >= 0) { File c = custom(pack, uid, top); if (c != null) return c; }
        if (DEFAULT_PACK.equals(pack) && uid >= 0) {
            for (int fm = top; fm >= 0; fm--) { File f = bcPath(uid, fm, "uni", "00"); if (f.isFile()) return f; }
        }
        for (int fm = top; fm >= 0; fm--) { File f = uni.get(key + "-" + fm); if (f != null) return f; }
        if (DEFAULT_PACK.equals(pack) && uid >= 0) {
            for (int fm = top; fm >= 0; fm--) { File f = bcPath(uid, fm, "edi", ""); if (f.isFile()) return f; }
        }
        for (int fm = top; fm >= 0; fm--) { File f = udi.get(key + "-" + fm); if (f != null) return f; }
        return null;
    }

    /** true si la unidad tiene un icono propio para esa forma (no el de una forma anterior): sirve para no repetir iconos al mostrar todas las formas. */
    public synchronized boolean hasForm(String key, int form) {
        if (key == null || form < 0 || form >= FORMS.length()) return false;
        File f = find(key, form);
        return f != null && (form == 0 || !f.equals(find(key, form - 1)));
    }

    /** Icono de la unidad ya escalado a w×h, o null si no se encuentra (todavía o nunca). */
    public synchronized ImageIcon icon(String key, int form, int w, int h) {
        if (key == null) return null;
        String ck = key + "-" + form + "@" + w + "x" + h;
        if (cache.containsKey(ck)) return cache.get(ck);
        ImageIcon ic = null;
        File f = find(key, form);
        if (f != null) {
            try {
                BufferedImage im = ImageIO.read(f);
                if (im != null) {
                    if (f.getName().toLowerCase(Locale.ROOT).startsWith("uni")) im = cropUni(im);
                    ic = new ImageIcon(fit(im, w, h));
                }
            } catch (Exception ignored) { }
        }
        if (ic != null || ready) cache.put(ck, ic);      // no recordar fallos mientras aún se indexa
        return ic;
    }

    // ---------------------------------------------------------------- recorte (unicut de BCU)

    /** org/data/uni.imgcut: 2 líneas de cabecera, nombre, n y luego "x,y,w,h,nombre" por recorte (ImgCut de BCU). */
    private static int[] readUniCut(File f) {
        try {
            if (!f.isFile()) return null;
            List<String> ls = Files.readAllLines(f.toPath(), StandardCharsets.UTF_8);
            if (ls.size() < 5) return null;
            String[] p = ls.get(4).split(",");
            int[] c = {Integer.parseInt(p[0].trim()), Integer.parseInt(p[1].trim()), Integer.parseInt(p[2].trim()), Integer.parseInt(p[3].trim())};
            return c[2] > 0 && c[3] > 0 ? c : null;
        } catch (Exception e) { return null; }
    }

    /** El png uni*.png de BC trae el icono dentro de un lienzo mayor: se recorta como hace BCU (o, sin imgcut, quitando el borde transparente). */
    private BufferedImage cropUni(BufferedImage im) {
        if (im.getWidth() <= 110 && im.getHeight() <= 85) return im;          // ya es el icono recortado (uni000_f.png)
        if (cut != null && cut[0] >= 0 && cut[1] >= 0 && cut[0] + cut[2] <= im.getWidth() && cut[1] + cut[3] <= im.getHeight()
                && (im.getWidth() > cut[2] || im.getHeight() > cut[3]))
            return im.getSubimage(cut[0], cut[1], cut[2], cut[3]);
        return trim(im);
    }

    private static BufferedImage trim(BufferedImage im) {
        if (!im.getColorModel().hasAlpha()) return im;
        int w = im.getWidth(), h = im.getHeight(), x0 = w, y0 = h, x1 = -1, y1 = -1;
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++)
                if ((im.getRGB(x, y) >>> 24) > 8) { if (x < x0) x0 = x; if (x > x1) x1 = x; if (y < y0) y0 = y; if (y > y1) y1 = y; }
        if (x1 < 0 || (x0 == 0 && y0 == 0 && x1 == w - 1 && y1 == h - 1)) return im;
        return im.getSubimage(x0, y0, x1 - x0 + 1, y1 - y0 + 1);
    }

    // ---------------------------------------------------------------- índice (respaldo y packs propios)

    private void walk(File dir, int depth) {
        if (depth > 12 || scanned > MAX_FILES) return;
        File[] fs = dir.listFiles();
        if (fs == null) return;
        for (File f : fs) {
            if (f.isDirectory()) { if (!f.getName().startsWith(".")) walk(f, depth + 1); }
            else index(f);
        }
    }

    private void index(File f) {
        String name = f.getName();
        if (!name.toLowerCase(Locale.ROOT).endsWith(".png")) return;
        scanned++;
        Matcher m = BC_UNI.matcher(name);
        if (m.matches()) { uni.putIfAbsent(DEFAULT_PACK + "/" + Integer.parseInt(m.group(1)) + "-" + FORMS.indexOf(Character.toLowerCase(m.group(2).charAt(0))), f); return; }
        m = BC_UDI.matcher(name);
        if (m.matches()) { udi.putIfAbsent(DEFAULT_PACK + "/" + Integer.parseInt(m.group(1)) + "-" + FORMS.indexOf(Character.toLowerCase(m.group(2).charAt(0))), f); return; }
        String low = name.toLowerCase(Locale.ROOT);
        boolean isUni = low.startsWith("uni"), isUdi = low.startsWith("udi") || low.startsWith("edi");
        if (!isUni && !isUdi) return;
        // pack personalizado: .../<pack>/units/<id>[/<forma>]/uni*.png
        List<String> seg = new ArrayList<>();
        for (File p = f.getParentFile(); p != null; p = p.getParentFile()) seg.add(0, p.getName());
        int u = -1;
        for (int i = seg.size() - 1; i > 0; i--) if (seg.get(i).equalsIgnoreCase("units")) { u = i; break; }
        if (u < 1 || u + 1 >= seg.size()) return;
        int uid;
        try { uid = Integer.parseInt(seg.get(u + 1).trim()); } catch (NumberFormatException e) { return; }
        int form = 0;
        if (u + 2 < seg.size()) {
            String s = seg.get(u + 2).trim();
            if (s.matches("\\d+")) form = Integer.parseInt(s);
            else if (s.length() == 1 && FORMS.indexOf(Character.toLowerCase(s.charAt(0))) >= 0) form = FORMS.indexOf(Character.toLowerCase(s.charAt(0)));
        }
        (isUni ? uni : udi).putIfAbsent(seg.get(u - 1) + "/" + uid + "-" + form, f);
    }

    private static Image fit(BufferedImage im, int w, int h) {
        double s = Math.min((double) w / im.getWidth(), (double) h / im.getHeight());
        int nw = Math.max(1, (int) Math.round(im.getWidth() * s)), nh = Math.max(1, (int) Math.round(im.getHeight() * s));
        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.drawImage(im, (w - nw) / 2, (h - nh) / 2, nw, nh, null);
        g.dispose();
        return out;
    }
}
