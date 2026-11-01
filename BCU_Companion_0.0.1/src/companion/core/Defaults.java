package companion.core;

import companion.model.*;
import java.util.*;

/** Valores de fábrica: gatos iniciales, banner inicial y catálogo. */
public final class Defaults {
    private Defaults() {}

    /** Gatos desbloqueados por defecto a nivel 1. */
    public static final String[] START_CATS = { "000000/0-0" };   // solo el gato básico
    public static final int START_CAT_FOOD = 0, START_XP = 0;
    private static final String[] NAMES = { "Cat", "Tank Cat", "Axe Cat", "Gross Cat", "Cow Cat", "Bird Cat", "Fish Cat", "Lizard Cat", "Titan Cat" };

    /** Save nuevo con los gatos marcados como iniciales en el catálogo (editables en Editor → Cats). */
    public static PlayerSave newSave(Catalog c) {
        PlayerSave s = new PlayerSave();
        s.catFood = START_CAT_FOOD; s.xp = START_XP;
        for (String k : c.startKeys()) s.cats.put(k, new CatState(k));
        return s;
    }

    public static PlayerSave newSave() { return newSave(newCatalog()); }

    /** catalog.json antiguo (sin campo "start"): marca como iniciales los de fábrica para no perder el comportamiento anterior. */
    public static void migrateStart(Catalog c) {
        if (c.startDefined) return;
        for (String r : START_CATS) c.info(CatRef.parse(r).key()).start = true;
        c.startDefined = true;
    }

    /** 1 banner inicial de 5 gatos (editable desde el Modo Editor). */
    public static List<Banner> newBanners() {
        Banner b = new Banner();
        b.name = "Banner inicial";
        for (int u = 9; u <= 13; u++) b.pool.add(new Banner.Entry("000000/" + u + "-0", 1));
        List<Banner> l = new ArrayList<>(); l.add(b);
        return l;
    }

    public static Catalog newCatalog() {
        Catalog c = new Catalog();
        for (int u = 0; u < NAMES.length; u++) {
            Catalog.CatInfo i = c.info("000000/" + u);
            i.name = NAMES[u];
            if (i.evolutions.isEmpty()) {                                // sin unitbuy.csv: reglas de respaldo
                i.evolutions.add(new EvolutionRule(0, 1, 10, "", false));   // nivel 10 (o stage custom si se define)
                i.evolutions.add(new EvolutionRule(1, 2, 20, "", false));
            }
        }
        c.info("000000/267");
        migrateStart(c);
        return c;
    }
}
