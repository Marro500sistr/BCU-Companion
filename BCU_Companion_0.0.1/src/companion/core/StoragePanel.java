package companion.ui;

import companion.core.*;
import companion.model.*;
import java.awt.*;
import javax.swing.*;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;

/** Almacén de materiales de evolución: cantidades, intercambio por XP / Cat Food y fusión de semillas (5 -> 1 fruta). */
class StoragePanel extends JPanel {
    private final AppContext ctx;
    private final DefaultTableModel model = new DefaultTableModel(new Object[]{"ID", "Material", "Cantidad", "Intercambio (c/u)", "Fusión"}, 0) {
        @Override public boolean isCellEditable(int r, int c) { return false; }
    };
    private final JTable table = new JTable(model);
    private final JLabel balance = new JLabel(), msg = new JLabel(" ");

    StoragePanel(AppContext ctx) {
        super(new BorderLayout(0, 12)); this.ctx = ctx; setBackground(Color.WHITE);
        setBorder(BorderFactory.createEmptyBorder(20, 10, 20, 20));
        BcuButton ex = new BcuButton("Exchange"), fu = new BcuButton("Fuse seeds"), add = new BcuButton("+10 (prueba)");
        ex.addActionListener(e -> exchange()); fu.addActionListener(e -> fuse()); add.addActionListener(e -> give());
        JPanel btns = BcuTheme.panel(new FlowLayout(FlowLayout.LEFT, 15, 0));
        btns.add(ex); btns.add(fu); btns.add(add);
        JPanel south = BcuTheme.panel(new GridLayout(0, 1, 0, 6));
        south.add(btns); south.add(balance); south.add(msg);
        add(new JScrollPane(table), BorderLayout.CENTER); add(south, BorderLayout.SOUTH);
        table.setRowHeight(50);
        table.getColumnModel().getColumn(1).setCellRenderer(new DefaultTableCellRenderer() {
            @Override public Component getTableCellRendererComponent(JTable t, Object v, boolean sel, boolean foc, int row, int c) {
                JLabel l = (JLabel) super.getTableCellRendererComponent(t, v, sel, foc, row, c);
                l.setIcon(ctx.materials.icon((String) model.getValueAt(t.convertRowIndexToModel(row), 0), 42));
                l.setIconTextGap(8);
                return l;
            }
        });
        int[] w = {140, 240, 80, 200, 200};
        for (int i = 0; i < w.length; i++) table.getColumnModel().getColumn(i).setPreferredWidth(w[i]);
        ctx.onChange(() -> { add.setVisible(ctx.settings.testTools() && !ctx.locked()); refresh(); });
        add.setVisible(ctx.settings.testTools() && !ctx.locked());
        refresh();
    }

    private void refresh() {
        int sel = table.getSelectedRow();
        model.setRowCount(0);
        for (Material m : ctx.materials.all()) {
            String ex = (m.xp > 0 ? m.xp + " XP" : "") + (m.xp > 0 && m.catFood > 0 ? " + " : "") + (m.catFood > 0 ? m.catFood + " Cat Food" : "");
            String fu = m.fuseTo.isEmpty() ? "" : Material.FUSE + " → 1 " + ctx.materials.name(m.fuseTo);
            model.addRow(new Object[]{m.id, m.name, ctx.materials.count(ctx.save, m.id), ex.isEmpty() ? "0" : ex, fu});
        }
        if (sel >= 0 && sel < model.getRowCount()) table.setRowSelectionInterval(sel, sel);
        balance.setText("XP: " + ctx.save.xp + "  |  Cat Food: " + ctx.save.catFood);
    }

    private String selected() { int r = table.getSelectedRow(); return r < 0 ? null : (String) model.getValueAt(r, 0); }

    private int ask(String what, int max) {
        if (max <= 0) return 0;
        String s = JOptionPane.showInputDialog(this, what + " (1-" + max + "):", "1");
        if (s == null) return 0;
        try { return Math.max(0, Math.min(max, Integer.parseInt(s.trim()))); } catch (NumberFormatException e) { return 0; }
    }

    private void done(String err, String ok) { if (err != null) say(err); else { say(ok); ctx.changed(); } }
    private void say(String t) { msg.setText(t); }

    private void exchange() {
        String id = selected(); if (id == null) return;
        int n = ask("Cantidad a intercambiar", ctx.materials.count(ctx.save, id));
        if (n > 0) done(ctx.materials.exchange(ctx.save, id, n), "Intercambiado x" + n + " " + ctx.materials.name(id));
        else say("No tienes " + ctx.materials.name(id) + ".");
    }

    private void fuse() {
        String id = selected(); if (id == null) return;
        int n = ask("Frutas a crear (" + Material.FUSE + " semillas c/u)", ctx.materials.count(ctx.save, id) / Material.FUSE);
        if (n > 0) done(ctx.materials.fuse(ctx.save, id, n), "Fusionadas " + n * Material.FUSE + " semillas → " + n + " fruta(s)");
        else say("Necesitas " + Material.FUSE + " semillas del mismo tipo.");
    }

    private void give() {
        String id = selected(); if (id == null) return;
        ctx.save.addInventory(id, 10); ctx.changed();
    }
}
