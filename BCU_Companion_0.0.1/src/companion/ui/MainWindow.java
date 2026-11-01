package companion.ui;

import companion.core.*;
import java.awt.*;
import javax.swing.*;

/** Ventana principal: barra de modos (Editor / Prueba) + reset. */
public class MainWindow extends JFrame {
    private final CardLayout cards = new CardLayout();
    private final JPanel body = BcuTheme.panel(cards);
    private AppContext ctxRef;
    private final BcuButton editorBtn = new BcuButton("Editor"), testBtn = new BcuButton("Prueba");

    public MainWindow(AppContext ctx) {
        super("BCU Companion");
        this.ctxRef = ctx;
        if (!ctx.locked()) body.add(new EditorPanel(ctx), "editor");     // aventura protegida: sin editor
        body.add(new TestPanel(ctx), "test");

        JPanel bar = BcuTheme.panel(new FlowLayout(FlowLayout.LEFT, 20, 15));
        BcuButton save = new BcuButton("Save all"), saves = new BcuButton("Saves"), backups = new BcuButton("Backups"), reset = new BcuButton("Reset"), packs = new BcuButton("Packs");
        save.addActionListener(e -> ctx.saveAll());                       // campañas + niveles + banners + catálogo + save activo
        saves.addActionListener(e -> new SavesDialog(this, ctx).setVisible(true));       // progreso del jugador
        backups.addActionListener(e -> new BackupsDialog(this, ctx).setVisible(true));   // datos del programa (campañas...)
        reset.addActionListener(e -> resetDialog(ctx));
        packs.addActionListener(e -> new PacksDialog(this, ctx).setVisible(true));   // aventuras (packs)
        editorBtn.addActionListener(e -> mode("editor"));
        testBtn.addActionListener(e -> mode("test"));
        if (!ctx.locked()) bar.add(editorBtn);
        bar.add(testBtn); bar.add(save); bar.add(saves); if (!ctx.locked()) bar.add(backups); bar.add(packs); bar.add(reset);
        JLabel hud = new JLabel();
        Runnable upd = () -> {
            EnergyService.regen(ctx.save);
            setTitle("BCU Companion — " + (ctx.adventure == null ? "" : ctx.adventure.name + (ctx.locked() ? " [protegida]" : "") + " — ") + ctx.slot());
            hud.setText("[" + ctx.slot() + "]  " + ctx.save.playerName + "  Rango " + ctx.save.rank + "  |  Cat Food " + ctx.save.catFood + "  |  XP " + ctx.save.xp
                    + "  |  Energía " + ctx.save.energy + "/" + ctx.save.maxEnergy);
        };
        ctx.onChange(upd); new javax.swing.Timer(5000, e -> upd.run()).start(); upd.run();
        bar.add(hud);

        setLayout(new BorderLayout());
        add(bar, BorderLayout.NORTH); add(body, BorderLayout.CENTER);
        mode("test");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        addWindowListener(new java.awt.event.WindowAdapter() {   // no perder cambios del editor al cerrar
            @Override public void windowClosing(java.awt.event.WindowEvent e) { ctx.saveNow(); }
        });
        setSize(1000, 640); setLocationRelativeTo(null);
    }

    private void mode(String m) {
        if (ctxRef != null) ctxRef.flush();
        cards.show(body, m);
        editorBtn.setEnabled(!m.equals("editor"));   // el modo activo queda en gris, como "Current" en BCU
        testBtn.setEnabled(!m.equals("test"));
    }

    private void resetDialog(AppContext ctx) {
        if (ctx.locked()) {                                  // aventura protegida: solo se reinicia el progreso (vuelve a su estado inicial)
            if (JOptionPane.showConfirmDialog(this, "¿Reiniciar el progreso del save activo (" + ctx.slot() + ") al estado inicial de la aventura?", "Reset", JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION)
                ProgressService.resetProgress(ctx);
            return;
        }
        ctx.flush();                              // aplica lo pendiente de los editores antes de leer los gatos iniciales
        StringBuilder starters = new StringBuilder();
        for (String k : ctx.catalog.startKeys()) starters.append(starters.length() > 0 ? ", " : "").append(ctx.catalog.info(k).name);
        Object[] opts = {"Solo progreso", "Valores de fábrica", "Cancelar"};
        int r = JOptionPane.showOptionDialog(this, "¿Qué quieres borrar? (solo afecta al save activo: " + ctx.slot() + ")\n\nSolo progreso: gatos, XP, Cat Food y equipo.\n"
                + "   (quedarán solo los gatos iniciales actuales: " + (starters.length() == 0 ? "ninguno" : starters) + ")\n"
                + "Valores de fábrica: además banners, evoluciones y gatos iniciales (solo el gato básico).", "Reset", JOptionPane.DEFAULT_OPTION,
                JOptionPane.WARNING_MESSAGE, null, opts, opts[2]);
        if (r == 0) ProgressService.resetProgress(ctx);
        else if (r == 1) {
            // los valores de fábrica también borran banners, tienda y evoluciones (datos del programa): se ofrece un backup antes
            Object[] o2 = {"Backup y continuar", "Continuar sin backup", "Cancelar"};
            int c = JOptionPane.showOptionDialog(this, "Los valores de fábrica borran también banners, tienda, evoluciones y gatos iniciales (datos del Editor).\n"
                    + "Un backup guarda esos datos para poder restaurarlos desde Backups.", "Valores de fábrica", JOptionPane.DEFAULT_OPTION,
                    JOptionPane.WARNING_MESSAGE, null, o2, o2[0]);
            if (c < 0 || c > 1) return;
            if (c == 0) { ctx.saveNow(); ctx.backup.create("antes-de-reset"); }
            ProgressService.factoryReset(ctx);
        }
    }
}
