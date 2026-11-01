package page.battle;

import java.io.File;

/** Argumentos de línea de comandos del hook (los escribe BattleBridge.launchHooked). */
final class CompanionArgs {
    String stage;                       // pack/mapa-stage
    File unlocked, lineup, cats, result;
    int star;
    boolean allowUpdate, keepJogl, keepOpen;

    static CompanionArgs parse(String[] a) {
        CompanionArgs r = new CompanionArgs();
        for (int i = 0; i < a.length; i++) {
            if (a[i].equals("--allow-update")) { r.allowUpdate = true; continue; }
            if (a[i].equals("--jogl")) { r.keepJogl = true; continue; }
            if (a[i].equals("--keep-open")) { r.keepOpen = true; continue; }
            if (i + 1 >= a.length) break;
            switch (a[i]) {
                case "--stage": r.stage = a[++i]; break;
                case "--unlocked": r.unlocked = new File(a[++i]); break;
                case "--lineup": r.lineup = new File(a[++i]); break;
                case "--cats": r.cats = new File(a[++i]); break;
                case "--result": r.result = new File(a[++i]); break;
                case "--star": r.star = Integer.parseInt(a[++i]); break;
                default: break;
            }
        }
        return r;
    }
}
