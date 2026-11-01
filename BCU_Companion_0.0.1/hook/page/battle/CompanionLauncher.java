package page.battle;

import common.battle.BasisLU;
import common.battle.BasisSet;
import common.util.stage.Stage;
import common.util.stage.StageMap;
import main.MainBCU;
import page.MainFrame;

import javax.swing.*;

/**
 * Lanzador de BCU Companion; se ejecuta ANTES del main normal de BCU:
 *   java -cp BCU-x.jar;BCUHook.jar page.battle.CompanionLauncher --stage pack/mapa-stage
 *        [--unlocked f] [--lineup f] [--cats f] [--result f] [--star n] [--allow-update] [--jogl] [--keep-open]
 *
 * Vive en page.battle para llamar al constructor protegido de BattleInfoPage. Orquesta; el detalle está en:
 *   CompanionArgs · StartupGuard · LineupApplier · BattleWatcher · CompanionCompat (único punto sensible a la versión).
 */
public class CompanionLauncher {

    public static void main(String[] argv) throws Exception {
        final CompanionArgs args = CompanionArgs.parse(argv);
        if (args.stage == null) { System.err.println("Falta --stage pack/mapa-stage"); System.exit(2); }

        StartupGuard guard = new StartupGuard(args);
        guard.begin();
        MainBCU.main(new String[0]);   // arranque normal de BCU; vuelve cuando MainPage ya está cargada
        guard.end();

        SwingUtilities.invokeLater(() -> {
            try { open(args); }
            catch (Throwable t) {
                t.printStackTrace();
                JOptionPane.showMessageDialog(null, "Companion: no se pudo abrir el stage " + args.stage + "\n" + t);
                BattleWatcher.write(args.result, args.stage, "error");
            }
        });
    }

    static void open(CompanionArgs a) throws Exception {
        Stage st = findStage(a.stage);
        BasisLU lu = BasisSet.current().sele.copy();

        // Pasos opcionales: si esta versión de BCU no los soporta, se usa la alineación elegida en BCU.
        if (a.cats != null) CompanionCompat.optional("niveles/evolución de cats", () -> LineupApplier.applyCats(lu, a.cats));
        if (a.lineup != null) CompanionCompat.optional("alineación del Companion", () -> LineupApplier.applyLineup(lu, a.lineup));
        if (a.unlocked != null) {
            final int[] r = {0, -1};
            if (CompanionCompat.optional("filtro de gatos desbloqueados", () -> { int[] x = LineupApplier.filterUnlocked(lu, a.unlocked); r[0] = x[0]; r[1] = x[1]; })
                    && r[1] == 0) {
                JOptionPane.showMessageDialog(null, "Tu alineación seleccionada en BCU no tiene ningún gato desbloqueado.\n"
                        + "Arma una alineación con tus gatos desbloqueados en BCU y vuelve a intentarlo.");
                BattleWatcher.write(a.result, a.stage, "empty_lineup");
                System.exit(0);
            }
            if (r[0] > 0) System.out.println("Companion: " + r[0] + " gatos bloqueados quitados de la alineación.");
        }

        BattleInfoPage page = CompanionCompat.newBattlePage(st, a.star, lu);
        MainFrame.changePanel(page);
        BattleWatcher.start(page, a.stage, a.result, !a.keepOpen);
    }

    private static Stage findStage(String ref) {
        int slash = ref.lastIndexOf('/'), dash = ref.lastIndexOf('-');
        if (slash < 0 || dash < slash) throw new IllegalArgumentException("Formato esperado pack/mapa-stage");
        String mapKey = ref.substring(0, dash);
        StageMap sm = StageMap.get(mapKey);
        if (sm == null) throw new IllegalArgumentException("No existe el mapa " + mapKey);
        Stage st = sm.list.get(Integer.parseInt(ref.substring(dash + 1)));
        if (st == null) throw new IllegalArgumentException("No existe el stage " + ref);
        return st;
    }
}
