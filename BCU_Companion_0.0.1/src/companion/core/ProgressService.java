package companion.core;

/** Borrado de progreso / valores de fábrica. */
public final class ProgressService {
    private ProgressService() {}

    /** Solo progreso del jugador (gatos, XP, Cat Food, equipo, stages). */
    public static void resetProgress(AppContext ctx) {
        ctx.save = ctx.repo.newSave(ctx.catalog);            // vuelve al estado inicial de la aventura
        ctx.changed();
    }

    /** Progreso + banners + catálogo de evoluciones. */
    public static void factoryReset(AppContext ctx) {
        ctx.catalog = Defaults.newCatalog();
        ctx.save = Defaults.newSave(ctx.catalog);
        ctx.banners = Defaults.newBanners();
        ctx.changed();
    }
}
