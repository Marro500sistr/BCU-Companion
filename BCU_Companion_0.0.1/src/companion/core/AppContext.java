package companion.core;

import companion.core.compat.CompatResolver;
import companion.model.*;
import java.io.File;
import java.util.*;

/** Estado compartido de la app + notificación de cambios (guarda automáticamente). */
public class AppContext {
    public final SaveRepository repo;
    public final CampaignStore store;
    public final File globalRoot;    // game_data (ajustes y aventuras instaladas)
    public final AdventureService.Meta adventure;   // aventura abierta; null = editor libre
    public final File appDir;        // carpeta BCU_Companion (junto a BCUCompanion.jar)
    public final BackupService backup;  // backups manuales de los datos del programa (game_data/backups)
    public final Settings settings;  // game_data/settings.json (carpeta de BCU elegida a mano)
    private final File bcuDir;       // carpeta de BCU (la que tiene org/, workspace/ y BCU-*.jar)
    public final BcuLocator bcu;     // jar / packs / workspace de BCU
    public final CompatResolver compat; // elige el BCU compatible con cada pack
    public final MaterialService materials;  // frutas / materiales de evolución (imágenes en game_data/catfruits)
    public final EvoImport evoImport;        // requisitos de evolución de los gatos originales (org/data/unitbuy.csv)
    public final IconStore icons;    // iconos de unidades (se indexan en segundo plano)
    private List<PackInfo> packs;    // caché de packs leídos de disco
    public PlayerSave save;
    public List<Banner> banners;
    public Catalog catalog;
    private final List<Runnable> listeners = new ArrayList<>();
    private final List<Runnable> flushers = new ArrayList<>();

    public AppContext(File root) { this(root, root.getAbsoluteFile().getParentFile(), root.getAbsoluteFile(), null); }

    /** root = datos de la aventura abierta (o game_data si es el editor libre); appDir = carpeta del programa; globalRoot = game_data. */
    public AppContext(File root, File appDir, File globalRoot, AdventureService.Meta adventure) {
        root = root.getAbsoluteFile();
        this.appDir = appDir; this.globalRoot = globalRoot; this.adventure = adventure;
        backup = new BackupService(root);
        settings = new Settings(globalRoot);
        bcuDir = detectBcuDir();
        bcu = new BcuLocator(bcuDir());
        compat = new CompatResolver(bcu);
        materials = new MaterialService(root);
        evoImport = new EvoImport(bcuDir(), globalRoot, materials);
        final EvoImport ei = evoImport;
        Catalog.onCreate = (k, i) -> ei.fill(k, i);       // gato original nuevo => niveles y materiales ya definidos
        repo = new SaveRepository(root);
        store = new CampaignStore(root);
        save = repo.loadSave(); banners = repo.loadBanners(); catalog = repo.loadCatalog();
        EnergyService.regen(save);
        if ((materials.fresh || materials.migrated) && !locked()) {                              // primer arranque con materiales: completa los gatos originales ya existentes
            for (Map.Entry<String, Catalog.CatInfo> e : catalog.cats.entrySet()) evoImport.fill(e.getKey(), e.getValue());
            repo.saveAll(save, banners, catalog);
        }
        icons = new IconStore(root, appDir, bcuDir(), this::refreshViews);
    }

    /** Carpeta de BCU: la elegida en Progress → BCU folder…, o la que contiene BCU_Companion (o la primera cercana que tenga org/unit). */
    public File bcuDir() { return bcuDir; }

    private File detectBcuDir() {
        File chosen = settings.bcuDir();
        if (chosen != null && chosen.isDirectory()) return chosen;
        File parent = appDir.getParentFile() == null ? appDir : appDir.getParentFile();
        File cwd = new File(".").getAbsoluteFile().getParentFile();
        File[] cands = {parent, appDir, cwd, cwd == null ? null : cwd.getParentFile()};
        for (File c : cands) if (c != null && new File(c, "org/unit").isDirectory()) return c;
        for (File c : cands) if (c != null && c.isDirectory() && !new BcuLocator(c).jars().isEmpty()) return c;
        return parent;
    }

    /** El BCU-*.jar MÁS NUEVO (comparación numérica: 0-5-10-0 > 0-5-8-8). */
    public File bcuJar() { return bcu.jar(); }

    /** Packs de BCU (workspace/ y packs/). Se leen una vez; rescanPacks() fuerza una nueva lectura. */
    public synchronized List<PackInfo> packs() { if (packs == null) packs = PackReader.scan(bcu); return packs; }
    public synchronized void rescanPacks() { packs = null; }
    public PackInfo pack(String id) { for (PackInfo p : packs()) if (p.id.equals(id)) return p; return null; }

    public File hookJar() { File f = new File(appDir, "BCUHook.jar"); return f.isFile() ? f : null; }

    public void onChange(Runnable r) { listeners.add(r); }

    /** Registra un guardado pendiente (p. ej. un editor con autoguardado diferido). */
    public void onFlush(Runnable r) { flushers.add(r); }

    /** Obliga a todos los editores a volcar sus cambios pendientes (cerrar ventana, cambiar de modo, Attack…). */
    public void flush() { for (Runnable r : flushers) r.run(); }

    /** Repinta los paneles sin guardar nada (p. ej. cuando terminan de indexarse los iconos). */
    public void refreshViews() { for (Runnable r : listeners) r.run(); }

    // ------------------------------------------------------------ saves (ranuras)

    public String slot() { return repo.active(); }

    /**
     * Guarda ya TODO sin repintar ni exportar: editores pendientes, campañas y niveles (campaigns.json y cada category.json de packs),
     * save activo, banners y catálogo.
     */
    public void saveNow() { flush(); if (locked()) { repo.saveSlotOnly(save); return; } store.saveAll(); repo.saveAll(save, banners, catalog); }

    /** Aventura protegida: se juega pero no se edita ni se escribe su contenido. */
    public boolean locked() { return adventure != null && adventure.lock != 0; }

    /** Botón "Save all": lo mismo que saveNow() y además deja los datos listos para BCU y repinta los paneles. */
    public void saveAll() { flush(); if (!locked()) store.saveAll(); changed(); }

    /** Cambia a otra ranura: primero guarda la actual y luego carga la elegida. */
    public void useSlot(String name) {
        saveNow();
        repo.setActive(name);
        save = repo.loadSlot(name);
        EnergyService.regen(save);
        changed();
    }

    /** Ranura nueva con los gatos iniciales del catálogo; queda activa. Devuelve el nombre final. */
    public String createSlot(String wanted) {
        saveNow();
        String name = repo.uniqueName(wanted);
        repo.writeSlot(name, repo.newSave(catalog));
        useSlot(name);
        return name;
    }

    public String duplicateSlot(String from, String wantedName) {
        saveNow();
        String name = repo.uniqueName(wantedName);
        return repo.copySlot(from, name) ? name : null;
    }

    public boolean renameSlot(String from, String to) {
        saveNow();
        boolean ok = repo.renameSlot(from, to);
        if (ok) changed();
        return ok;
    }

    /** Borra una ranura. Si era la activa, pasa a otra (o crea "Save 1" si no queda ninguna). */
    public void deleteSlot(String name) {
        saveNow();
        boolean wasActive = name.equalsIgnoreCase(repo.active());
        repo.deleteSlot(name);
        if (wasActive) {
            List<String> left = repo.slotNames();
            if (left.isEmpty()) { String n = repo.uniqueName("Save 1"); repo.writeSlot(n, repo.newSave(catalog)); left = repo.slotNames(); }
            repo.setActive(left.get(0));
            save = repo.loadSlot(left.get(0));
            EnergyService.regen(save);
        }
        changed();
    }

    public void changed() {
        if (locked()) repo.saveSlotOnly(save); else repo.saveAll(save, banners, catalog);
        try { BattleBridge.export(this); } catch (Exception e) { e.printStackTrace(); }   // BCU siempre ve datos al día
        for (Runnable r : listeners) r.run();
    }
}
