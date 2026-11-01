package companion;

import companion.core.*;
import companion.ui.*;
import java.io.File;
import javax.swing.*;

/**
 * Arranque: java -jar BCUCompanion.jar [--root carpeta_game_data]. Por defecto usa game_data junto al jar.
 * Abre la última aventura usada (game_data/active_adventure.txt) o el editor libre (game_data) si no hay ninguna.
 */
public class Main {
    private static File appDir, globalRoot;
    private static AppContext cur;
    private static MainWindow win;

    public static void main(String[] args) {
        File root = null;
        for (int i = 0; i + 1 < args.length; i++) if (args[i].equals("--root")) root = new File(args[i + 1]);
        if (root == null) root = new File(jarDir(), "game_data");
        globalRoot = root.getAbsoluteFile(); appDir = globalRoot.getParentFile();
        SwingUtilities.invokeLater(() -> {
            BcuTheme.install();
            if (!switchTo(new AdventureService(globalRoot, appDir).active())) switchTo("");
        });
    }

    /** Abre la aventura id ("" = editor libre) en una ventana nueva y cierra la actual (guardándola antes). Pide la contraseña si hace falta. */
    public static boolean switchTo(String id) {
        AdventureService adv = new AdventureService(globalRoot, appDir);
        AdventureService.Meta m = id == null || id.isEmpty() ? null : adv.get(id);
        byte[] key = null;
        try {
            if (m != null && m.lock == 1) key = adv.keyFor(m, null);
            else if (m != null && m.lock == 2) { key = askKey(adv, m); if (key == null) return false; }
        } catch (Exception e) { JOptionPane.showMessageDialog(null, "No se pudo abrir la aventura: " + e); return false; }
        byte[] old = Vault.key;
        try {
            if (cur != null) cur.saveNow();
            Vault.key = key;
            AppContext ctx = new AppContext(m == null ? globalRoot : adv.rootOf(m.id), appDir, globalRoot, m);
            MainWindow w = new MainWindow(ctx);
            adv.setActive(m == null ? "" : m.id);
            w.setVisible(true);
            if (win != null) win.dispose();
            win = w; cur = ctx;
            return true;
        } catch (Exception | Error e) {
            Vault.key = old; e.printStackTrace();
            JOptionPane.showMessageDialog(null, "No se pudo abrir la aventura: " + e);
            return false;
        }
    }

    private static byte[] askKey(AdventureService adv, AdventureService.Meta m) {
        for (;;) {
            JPasswordField pf = new JPasswordField(20);
            if (JOptionPane.showConfirmDialog(null, new Object[]{"«" + m.name + "» está protegida. Contraseña:", pf}, "Aventura protegida",
                    JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) return null;
            try { return adv.keyFor(m, new String(pf.getPassword())); }
            catch (Exception e) { JOptionPane.showMessageDialog(null, "Contraseña incorrecta."); }
        }
    }

    static File jarDir() {
        try {
            File f = new File(Main.class.getProtectionDomain().getCodeSource().getLocation().toURI());
            return f.isDirectory() ? new File(".").getAbsoluteFile().getParentFile() : f.getParentFile();
        } catch (Exception e) { return new File(".").getAbsoluteFile().getParentFile(); }
    }
}
