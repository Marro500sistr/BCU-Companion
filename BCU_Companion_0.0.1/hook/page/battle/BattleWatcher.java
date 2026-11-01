package page.battle;

import common.battle.BattleField;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

/**
 * Vigila la batalla y escribe result.json una sola vez (victory | defeat | abandoned | error | empty_lineup).
 * Anti-trampas: si se pierde, o se sale con Back (la página de batalla deja de mostrarse), se escribe el resultado
 * y BCU se cierra solo; así no se puede reintentar ni cambiar la alineación dentro de la misma sesión.
 * --keep-open desactiva el cierre automático (pruebas).
 */
final class BattleWatcher {
    private BattleWatcher() {}

    private static final int POLL_MS = 250, DEFEAT_CLOSE_MS = 2500, ABANDON_CLOSE_MS = 300;

    static void start(BattleInfoPage page, String ref, File resultFile, boolean closeOnLoss) throws Exception {
        final BattleField bf = CompanionCompat.battleOf(page);
        System.out.println("Companion: vigilando el stage " + ref + " (Back / otra batalla = nivel perdido)");
        Thread t = new Thread(() -> {
            boolean shown = false; int hidden = 0;
            try {
                while (true) {
                    Thread.sleep(POLL_MS);
                    Object sb = CompanionCompat.stageBasis(bf);
                    if (sb != null && !CompanionCompat.running(sb)) {
                        boolean lost = CompanionCompat.playerLost(sb);
                        write(resultFile, ref, lost ? "defeat" : "victory");
                        if (lost && closeOnLoss) closeBcu(DEFEAT_CLOSE_MS);
                        return;
                    }
                    if (isShowing(page)) { shown = true; hidden = 0; }
                    else if (shown) hidden++;
                    // Back (la página salió de pantalla, 2 sondeos seguidos) o el jugador abrió OTRA batalla desde BCU
                    // ("Current" / iniciar otra partida): la original cuenta como perdida y BCU se cierra.
                    if (shown && (hidden >= 2 || otherBattleShowing(page))) {
                        System.out.println("Companion: saliste del stage (" + (hidden >= 2 ? "Back" : "otra batalla") + ") -> abandoned");
                        write(resultFile, ref, "abandoned");
                        if (closeOnLoss) closeBcu(ABANDON_CLOSE_MS);
                        return;
                    }
                }
            } catch (InterruptedException ignored) {
            } catch (Throwable e) {                 // API incompatible: avisar al Companion en vez de morir en silencio
                e.printStackTrace();
                write(resultFile, ref, "error");
            }
        }, "companion-watch");
        t.setDaemon(true);
        t.start();
    }

    /** BattleInfoPage es un componente Swing: si no se muestra, BCU ya cambió de página. */
    private static boolean isShowing(Object page) {
        return !(page instanceof java.awt.Component) || ((java.awt.Component) page).isShowing();
    }

    /** true si hay otra BattleInfoPage visible en cualquier ventana de BCU (otra partida iniciada con normalidad). */
    private static boolean otherBattleShowing(Object page) {
        for (java.awt.Window w : java.awt.Window.getWindows())
            if (w.isShowing() && containsOther(w, page)) return true;
        return false;
    }

    private static boolean containsOther(java.awt.Container c, Object page) {
        for (java.awt.Component k : c.getComponents()) {
            if (k instanceof BattleInfoPage && k != page && k.isShowing()) return true;
            if (k instanceof java.awt.Container && containsOther((java.awt.Container) k, page)) return true;
        }
        return false;
    }

    private static void closeBcu(int delayMs) {
        try { Thread.sleep(delayMs); } catch (InterruptedException ignored) { }
        System.exit(0);
    }

    static void write(File file, String ref, String result) {
        if (file == null) return;
        try {
            String json = "{\n  \"stage\": \"" + ref + "\",\n  \"result\": \"" + result + "\"\n}\n";
            Files.write(file.toPath(), json.getBytes(StandardCharsets.UTF_8));
        } catch (Exception e) { e.printStackTrace(); }
    }
}
