package companion.ui;

import companion.Main;
import companion.core.*;
import java.awt.*;
import java.io.File;
import java.util.*;
import java.util.List;
import javax.swing.*;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.table.DefaultTableModel;

/** Packs de aventura: abrir, importar, exportar (con contraseña opcional), estado inicial, desbloquear y borrar. */
final class PacksDialog extends JDialog {
    private final AppContext ctx;
    private final AdventureService adv;
    private final DefaultTableModel model = new DefaultTableModel(new Object[]{"", "Aventura", "Autor", "Versión", "Protección"}, 0) {
        @Override public boolean isCellEditable(int r, int c) { return false; }
    };
    private final JTable table = new JTable(model);
    private final List<AdventureService.Meta> metas = new ArrayList<>();      // fila i+1; la fila 0 es el editor libre
    private final JLabel info = new JLabel(" ");
    private final String activeId;

    PacksDialog(Frame owner, AppContext ctx) {
        super(owner, "Packs de aventura", true);
        this.ctx = ctx;
        adv = new AdventureService(ctx.globalRoot, ctx.appDir);
        activeId = ctx.adventure == null ? "" : ctx.adventure.id;
        ctx.saveNow();
        JPanel root = BcuTheme.panel(new BorderLayout(0, 12));
        root.setBorder(BorderFactory.createEmptyBorder(15, 15, 15, 15));
        table.setRowHeight(26);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.getColumnModel().getColumn(0).setMaxWidth(30);
        table.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override public void mouseClicked(java.awt.event.MouseEvent e) { if (e.getClickCount() == 2) open(); }
        });
        String[] names = {"Open", "Import", "Export", "New", "Initial state", "Unlock", "Delete", "Close"};
        JPanel btns = BcuTheme.panel(new FlowLayout(FlowLayout.LEFT, 10, 6));
        Runnable[] acts = {this::open, this::imp, this::export, this::neu, this::initial, this::unlock, this::delete, this::dispose};
        for (int i = 0; i < names.length; i++) {
            BcuButton b = new BcuButton(names[i]); b.setPreferredSize(new Dimension(115, 38));
            final Runnable a = acts[i]; b.addActionListener(e -> a.run()); btns.add(b);
        }
        JPanel south = BcuTheme.panel(new BorderLayout(0, 6));
        south.add(btns, BorderLayout.NORTH); south.add(info, BorderLayout.SOUTH);
        root.add(new JLabel("<html><body style='width:820px'>Un pack agrupa una aventura completa: campañas, niveles, gatos, tienda, evoluciones, materiales y estado inicial del jugador. "
                + "Cada aventura tiene sus propios saves. <b>Export</b> crea un .advpack (con contraseña opcional: bloqueado = se juega pero no se edita). "
                + "<b>Initial state</b> fija tu save activo como punto de partida de los jugadores.</body></html>"), BorderLayout.NORTH);
        root.add(new JScrollPane(table), BorderLayout.CENTER);
        root.add(south, BorderLayout.SOUTH);
        setContentPane(root);
        refresh();
        setSize(960, 520); setLocationRelativeTo(owner);
    }

    private void refresh() {
        model.setRowCount(0); metas.clear();
        model.addRow(new Object[]{activeId.isEmpty() ? "▶" : "", "Editor libre (tus datos)", "", "", "Sin protección"});
        for (AdventureService.Meta m : adv.list()) {
            metas.add(m);
            model.addRow(new Object[]{m.id.equals(activeId) ? "▶" : "", m.name, m.author, m.version, m.lockText()});
        }
    }

    private AdventureService.Meta sel() { int r = table.getSelectedRow(); return r <= 0 ? null : metas.get(r - 1); }
    private boolean freeRow() { return table.getSelectedRow() == 0; }
    private void say(String t) { info.setText(t); }

    private void open() {
        if (!freeRow() && sel() == null) { say("Selecciona una aventura."); return; }
        String id = freeRow() ? "" : sel().id;
        if (id.equals(activeId)) { say("Ya está abierta."); return; }
        if (Main.switchTo(id)) dispose();
    }

    private void imp() {
        JFileChooser fc = new JFileChooser();
        fc.setFileFilter(new FileNameExtensionFilter("Pack de aventura (*.advpack)", "advpack"));
        if (fc.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return;
        try {
            AdventureService.Meta m = AdventureService.readMeta(fc.getSelectedFile());
            if (adv.get(m.id) != null && JOptionPane.showConfirmDialog(this, "«" + m.name + "» ya está instalada. ¿Actualizarla con este pack?\n(Los saves del jugador se conservan.)",
                    "Importar", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;
            if (m.id.equals(activeId)) ctx.saveNow();
            adv.install(fc.getSelectedFile());
            if (JOptionPane.showConfirmDialog(this, "«" + m.name + "» instalada (" + m.lockText() + "). ¿Abrirla ahora?", "Importar", JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION) {
                if (Main.switchTo(m.id)) { dispose(); return; }
            }
            refresh();
        } catch (Exception ex) { JOptionPane.showMessageDialog(this, "No se pudo importar: " + ex.getMessage()); }
    }

    private void export() {
        if (ctx.locked()) { say("Esta aventura está protegida: no se puede exportar. Desbloquéala con su contraseña (Unlock)."); return; }
        AdventureService.Meta c = ctx.adventure;
        JTextField name = new JTextField(c == null ? "Mi aventura" : c.name), author = new JTextField(c == null ? "" : c.author),
                ver = new JTextField(c == null ? "1.0" : c.version), desc = new JTextField(c == null ? "" : c.desc);
        JComboBox<String> prot = new JComboBox<>(new String[]{"Sin protección", "Bloqueada: se juega sin contraseña, no se puede editar", "Pide contraseña para abrirla"});
        JPasswordField pw = new JPasswordField(), pw2 = new JPasswordField();
        JCheckBox useSave = new JCheckBox("Usar mi save activo (" + ctx.slot() + ") como estado inicial");
        Object[] form = {"Nombre", name, "Autor", author, "Versión", ver, "Descripción", desc, "Protección", prot, "Contraseña", pw, "Repetir contraseña", pw2, useSave};
        if (JOptionPane.showConfirmDialog(this, form, "Exportar aventura", JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return;
        String pass = new String(pw.getPassword());
        if (name.getText().trim().isEmpty()) { say("Falta el nombre."); return; }
        if (prot.getSelectedIndex() != 0 && (pass.isEmpty() || !pass.equals(new String(pw2.getPassword())))) { say("La contraseña está vacía o no coincide."); return; }
        JFileChooser fc = new JFileChooser();
        fc.setFileFilter(new FileNameExtensionFilter("Pack de aventura (*.advpack)", "advpack"));
        fc.setSelectedFile(new File(SaveRepository.clean(name.getText()) + ".advpack"));
        if (fc.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;
        File dest = fc.getSelectedFile();
        if (!dest.getName().toLowerCase(Locale.ROOT).endsWith(".advpack")) dest = new File(dest.getParentFile(), dest.getName() + ".advpack");
        try {
            ctx.saveNow();
            AdventureService.Meta m = new AdventureService.Meta();
            m.id = c == null ? adv.newId(name.getText()) : c.id;
            m.name = name.getText().trim(); m.author = author.getText().trim(); m.version = ver.getText().trim(); m.desc = desc.getText().trim();
            adv.export(ctx, m, pass, prot.getSelectedIndex(), useSave.isSelected(), dest);
            if (c != null) { c.name = m.name; c.author = m.author; c.version = m.version; c.desc = m.desc; adv.saveMeta(c); }
            say("Exportado: " + dest.getAbsolutePath());
        } catch (Exception ex) { JOptionPane.showMessageDialog(this, "No se pudo exportar: " + ex.getMessage()); }
    }

    private void neu() {
        String n = JOptionPane.showInputDialog(this, "Nombre de la aventura nueva:", "Mi aventura");
        if (n == null || n.trim().isEmpty()) return;
        try { AdventureService.Meta m = adv.create(n.trim()); if (Main.switchTo(m.id)) dispose(); else refresh(); }
        catch (Exception ex) { JOptionPane.showMessageDialog(this, "No se pudo crear: " + ex.getMessage()); }
    }

    private void initial() {
        if (ctx.locked()) { say("Esta aventura está protegida: su estado inicial no se puede cambiar."); return; }
        if (JOptionPane.showConfirmDialog(this, "El save activo (" + ctx.slot() + ": gatos, XP, Cat Food, items y stages) será el estado inicial de los nuevos saves y del Reset. ¿Continuar?",
                "Estado inicial", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;
        try { ctx.flush(); adv.setInitial(ctx); say("Estado inicial guardado."); } catch (Exception ex) { JOptionPane.showMessageDialog(this, "No se pudo guardar: " + ex.getMessage()); }
    }

    private void unlock() {
        AdventureService.Meta m = sel();
        if (m == null || m.lock == 0) { say("Selecciona una aventura protegida."); return; }
        JPasswordField pf = new JPasswordField(20);
        if (JOptionPane.showConfirmDialog(this, new Object[]{"Contraseña de «" + m.name + "»:", pf}, "Desbloquear", JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return;
        try {
            adv.unlock(m, new String(pf.getPassword()));
            say("«" + m.name + "» desbloqueada: ya se puede editar.");
            if (m.id.equals(activeId)) { Main.switchTo(m.id); dispose(); return; }   // se reabre sin protección
            refresh();
        } catch (java.security.GeneralSecurityException ex) { say("Contraseña incorrecta.");
        } catch (Exception ex) { JOptionPane.showMessageDialog(this, "No se pudo desbloquear: " + ex.getMessage()); }
    }

    private void delete() {
        AdventureService.Meta m = sel();
        if (m == null) { say("Selecciona una aventura (el editor libre no se borra)."); return; }
        if (JOptionPane.showConfirmDialog(this, "¿Borrar «" + m.name + "» con todos sus saves? Esto no se puede deshacer.", "Borrar", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE) != JOptionPane.YES_OPTION) return;
        if (m.id.equals(activeId)) { if (!Main.switchTo("")) return; adv.delete(m.id); dispose(); return; }
        adv.delete(m.id);
        refresh();
    }
}
