package companion.core;

import companion.core.compat.*;
import companion.model.*;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;

/** Puente con BCU: exporta equipo/desbloqueos, lanza el stage con BCUHook.jar y lee result.json. */
public final class BattleBridge {
    private BattleBridge() {}

    public static File dir(AppContext ctx) { return new File(ctx.repo.root, "user_profile"); }

    public static void export(AppContext ctx) throws Exception {
        PlayerSave s = ctx.save;
        StringBuilder un = new StringBuilder(), lu = new StringBuilder();
        for (String k : s.cats.keySet()) un.append(k).append('\n');
        for (String k : s.lineup) {
            if (k == null || !s.cats.containsKey(k)) continue;
            CatState c = s.cats.get(k);
            lu.append(k).append('-').append(c.form).append(':').append(c.level).append('\n');
        }
        StringBuilder all = new StringBuilder();
        for (CatState c : s.cats.values()) all.append(c.key).append('-').append(c.form).append(':').append(c.level).append('\n');
        write(new File(dir(ctx), "cats.txt"), all.toString());
        write(new File(dir(ctx), "unlocked_units.txt"), un.toString());
        write(new File(dir(ctx), "lineup.txt"), lu.toString());
    }

    /**
     * Abre BCU directamente en el stage (pack/mapa-stage). Lanza excepción si falta BCU o el hook, o si la referencia
     * no existe en los packs. Usa el jar de BCU más nuevo; CompanionLauncher cierra solo el aviso de actualización
     * (antes bloqueaba MainBCU.main y el stage nunca se abría).
     */
    public static Process launchHooked(AppContext ctx, String stageRef) throws Exception {
        File hook = ctx.hookJar();
        if (hook == null) throw new IllegalStateException("BCUHook.jar no encontrado");
        String bad = PackLinker.check(ctx, stageRef);          // evita abrir BCU para fallar dentro
        if (bad != null) throw new IllegalStateException(bad);
        CompatResolver.Decision d = decide(ctx, stageRef);     // BCU cuyo core >= core del pack
        if (!d.ok()) throw d.install == null ? new IllegalStateException(d.problem) : new CompatException(d);
        for (String n : d.notes) System.err.println("Companion: " + n);
        File bcu = d.install.jar;
        export(ctx);
        new File(dir(ctx), "result.json").delete();
        File lineup = new File(dir(ctx), "lineup.txt");
        List<String> cmd = new ArrayList<>(Arrays.asList(
                new File(System.getProperty("java.home"), "bin/java").getPath(),
                "-cp", bcu.getAbsolutePath() + File.pathSeparator + hook.getAbsolutePath(),
                "page.battle.CompanionLauncher",
                "--stage", stageRef,
                "--unlocked", new File(dir(ctx), "unlocked_units.txt").getAbsolutePath(),
                "--result", new File(dir(ctx), "result.json").getAbsolutePath()));
        cmd.add("--cats"); cmd.add(new File(dir(ctx), "cats.txt").getAbsolutePath());
        if (lineup.length() > 0) { cmd.add("--lineup"); cmd.add(lineup.getAbsolutePath()); }
        return new ProcessBuilder(cmd).directory(ctx.bcuDir()).inheritIO().start();
    }

    /** Compatibilidad pack ↔ BCU para una referencia pack/mapa-stage (pack null = stages originales). */
    public static CompatResolver.Decision decide(AppContext ctx, String stageRef) {
        int slash = stageRef == null ? -1 : stageRef.indexOf('/');
        String packId = slash > 0 ? stageRef.substring(0, slash) : null;
        return ctx.compat.resolve(packId == null || "000000".equals(packId) ? null : ctx.pack(packId));
    }

    /** Abre BCU normal. */
    public static void openBcu(AppContext ctx) throws Exception {
        File bcu = ctx.bcuJar();
        if (bcu == null) throw new IllegalStateException("No se encontró BCU-*.jar junto a esta carpeta.\nÁbrelo manualmente.");
        new ProcessBuilder(new File(System.getProperty("java.home"), "bin/java").getPath(), "-jar", bcu.getAbsolutePath())
                .directory(ctx.bcuDir()).inheritIO().start();
    }

    /** Lee y borra result.json. Devuelve "victory", "defeat", etc., o null si aún no existe. */
    public static String readResult(AppContext ctx) {
        File f = new File(dir(ctx), "result.json");
        if (!f.isFile()) return null;
        try {
            Map<String, Object> m = Json.map(Json.parse(new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8)));
            f.delete();
            return Json.str(m, "result", null);
        } catch (Exception e) { return null; }   // archivo a medio escribir: reintentar luego
    }

    private static void write(File f, String s) throws Exception {
        f.getParentFile().mkdirs();
        Files.write(f.toPath(), s.getBytes(StandardCharsets.UTF_8));
    }
}
