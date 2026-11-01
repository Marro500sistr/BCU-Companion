package page.battle;

import main.MainBCU;

import javax.swing.*;
import javax.swing.text.JTextComponent;
import java.awt.Component;
import java.awt.Container;
import java.awt.Window;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

/**
 * Protege el arranque de MainBCU.main():
 *  - responde "Cancel" al aviso "New jar … is out" (bloquea el hilo principal); --allow-update lo deja visible.
 *  - fuerza render por software (JOGL=false en user/config.json) solo durante esta ejecución; --jogl lo respeta.
 * Compatibilidad pack↔BCU NO se decide aquí: el Companion lo comprueba antes de lanzar (CompatResolver).
 */
final class StartupGuard {
    private final CompanionArgs args;
    private volatile boolean done;
    private String joglBackup;

    StartupGuard(CompanionArgs args) { this.args = args; }

    void begin() {
        if (!args.allowUpdate) startDialogGuard();
        if (!args.keepJogl) joglBackup = disableJogl();
    }

    /** Llamar cuando MainBCU.main() ya devolvió el control. */
    void end() {
        done = true;
        if (joglBackup == null) return;
        try { Files.write(configFile().toPath(), joglBackup.getBytes(StandardCharsets.UTF_8)); }
        catch (Exception e) { e.printStackTrace(); }
    }

    private static File configFile() {
        try {
            File jar = new File(MainBCU.class.getProtectionDomain().getCodeSource().getLocation().toURI());
            if (jar.isFile()) return new File(jar.getParentFile(), "user/config.json");
        } catch (Exception ignored) { }
        return new File("./user/config.json");
    }

    private static String disableJogl() {
        File f = configFile();
        try {
            if (!f.isFile()) return null;
            String orig = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
            String patched = orig.replaceAll("(\"JOGL\"\\s*:\\s*)true", "$1false");
            if (patched.equals(orig)) return null;
            Files.write(f.toPath(), patched.getBytes(StandardCharsets.UTF_8));
            System.out.println("Companion: render por software (JOGL desactivado solo para esta ejecucion).");
            return orig;
        } catch (Exception e) { e.printStackTrace(); return null; }
    }

    private void startDialogGuard() {
        Thread t = new Thread(() -> {
            while (!done) {
                try { Thread.sleep(150); } catch (InterruptedException e) { return; }
                SwingUtilities.invokeLater(StartupGuard::dismissUpdatePrompt);
            }
        }, "companion-dialog-guard");
        t.setDaemon(true);
        t.start();
    }

    private static void dismissUpdatePrompt() {
        for (Window w : Window.getWindows()) {
            if (!(w instanceof JDialog) || !w.isShowing()) continue;
            JOptionPane pane = findPane(((JDialog) w).getContentPane());
            if (pane != null && textOf(pane.getMessage()).contains("Do you want to update jar?")) {
                System.out.println("Companion: aviso de actualizacion de BCU omitido (usa --allow-update para verlo).");
                pane.setValue(JOptionPane.CANCEL_OPTION);
            }
        }
    }

    private static JOptionPane findPane(Container c) {
        for (Component k : c.getComponents()) {
            if (k instanceof JOptionPane) return (JOptionPane) k;
            if (k instanceof Container) { JOptionPane p = findPane((Container) k); if (p != null) return p; }
        }
        return null;
    }

    private static String textOf(Object msg) {
        if (msg instanceof String) return (String) msg;
        if (msg instanceof JTextComponent) return ((JTextComponent) msg).getText();
        if (msg instanceof Container) {
            StringBuilder sb = new StringBuilder();
            for (Component k : ((Container) msg).getComponents()) sb.append(textOf(k));
            return sb.toString();
        }
        return "";
    }
}
