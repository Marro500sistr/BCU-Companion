package companion.ui;

import companion.core.*;
import java.awt.*;
import javax.swing.*;

/** Recursos de prueba y acceso a BCU. */
class ProgressPanel extends JPanel {
    ProgressPanel(AppContext ctx) {
        super(new FlowLayout(FlowLayout.LEFT, 15, 15)); setBackground(Color.WHITE);
        BcuButton folder = new BcuButton("BCU folder...");
        JLabel assets = new JLabel();
        BcuButton open = new BcuButton("Open unit folder"), reload = new BcuButton("Reload images");
        open.addActionListener(e -> { try { java.awt.Desktop.getDesktop().open(ctx.icons.customDir); } catch (Exception ex) { JOptionPane.showMessageDialog(this, ctx.icons.customDir.getAbsolutePath()); } });
        reload.addActionListener(e -> { ctx.icons.reload(); ctx.refreshViews(); });
        Runnable upd = () -> assets.setText("<html>Imágenes de unidades: <b>" + ctx.icons.customDir.getAbsolutePath() + "</b> (" + ctx.icons.customUnits()
                + " unidades). Copia ahí tus carpetas unit/000/f/uni000_f.png ...<br>Respaldo: org/unit de BCU en " + ctx.bcuDir().getAbsolutePath()
                + (ctx.icons.hasOrgUnits() ? " (encontrado)" : " (no encontrado)") + "</html>");
        setBorder(BorderFactory.createEmptyBorder(30, 20, 20, 20));
        BcuButton food = new BcuButton("+1500 Cat Food"), xp = new BcuButton("+1000 XP"), en = new BcuButton("Refill energy"), bcu = new BcuButton("Open BCU");
        food.addActionListener(e -> { ctx.save.catFood += 1500; ctx.changed(); });
        xp.addActionListener(e -> { ctx.save.xp += 1000; ctx.changed(); });
        en.addActionListener(e -> { ctx.save.energy = ctx.save.maxEnergy; ctx.changed(); });
        bcu.addActionListener(e -> { try { BattleBridge.openBcu(ctx); } catch (Exception ex) { JOptionPane.showMessageDialog(this, ex.getMessage()); } });
        folder.addActionListener(e -> {
            JFileChooser fc = new JFileChooser(ctx.bcuDir());
            fc.setDialogTitle("Elige la carpeta de BCU (la que contiene org, workspace y BCU-*.jar)");
            fc.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
            if (fc.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return;
            java.io.File d = fc.getSelectedFile();
            if (!new java.io.File(d, "org/unit").isDirectory()
                    && JOptionPane.showConfirmDialog(this, "Esa carpeta no tiene org/unit. ¿Usarla de todos modos?", "BCU folder", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;
            ctx.settings.setBcuDir(d);
            JOptionPane.showMessageDialog(this, "Guardado. Cierra y vuelve a abrir el Companion para cargar los iconos desde:\n" + d.getAbsolutePath());
        });
        BcuButton tools = new BcuButton("");
        Runnable tl = () -> tools.setText("Test buttons: " + (ctx.settings.testTools() ? "ON" : "OFF"));
        tools.addActionListener(e -> { ctx.settings.setTestTools(!ctx.settings.testTools()); tl.run(); ctx.refreshViews(); });
        tl.run();
        if (ctx.locked()) for (BcuButton b : new BcuButton[]{food, xp, tools, en}) {     // aventura protegida: sin trucos de prueba
            b.setEnabled(false); b.setToolTipText("Desactivado: esta aventura está protegida");
        }
        upd.run();
        ctx.onChange(upd);
        add(food); add(xp); add(tools); add(en); add(bcu); add(open); add(reload); add(folder); add(assets);
    }
}
