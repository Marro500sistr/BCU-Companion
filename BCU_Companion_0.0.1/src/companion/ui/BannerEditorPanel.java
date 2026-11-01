package companion.ui;

import companion.core.AppContext;
import companion.model.*;
import java.awt.*;
import java.util.LinkedHashSet;
import java.util.Set;
import javax.swing.*;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;

/** Edita qué gatos entran en cada banner (con peso) y su coste. Muestra el icono de cada gato en la tabla y una tira de iconos de cada banner en la lista. */
class BannerEditorPanel extends JPanel {
    private final AppContext ctx;
    private final DefaultListModel<String> listModel = new DefaultListModel<>();
    private final JList<String> list = new JList<>(listModel);
    private final JTextField name = new JTextField(), cost = new JTextField(), rolls = new JTextField(), dup = new JTextField();
    private final DefaultTableModel pool = new DefaultTableModel(new Object[]{"Cat (pack/id-forma)", "Peso"}, 0);
    private final JTable table = new JTable(pool);

    BannerEditorPanel(AppContext ctx) {
        super(new BorderLayout(15, 15)); this.ctx = ctx; setBackground(Color.WHITE);
        setBorder(BorderFactory.createEmptyBorder(20, 10, 20, 20));
        list.addListSelectionListener(e -> load());
        list.setCellRenderer(new BannerCell());
        table.setRowHeight(54);
        table.getColumnModel().getColumn(0).setCellRenderer(new DefaultTableCellRenderer() {
            @Override public Component getTableCellRendererComponent(JTable t, Object v, boolean sel, boolean foc, int row, int c) {
                JLabel l = (JLabel) super.getTableCellRendererComponent(t, v, sel, foc, row, c);
                try {
                    CatRef r = CatRef.parse(String.valueOf(v));
                    l.setIcon(ctx.icons.icon(r.key(), 0, 64, 50));          // en el gacha siempre se obtiene la forma 0
                    Catalog.CatInfo ci = ctx.catalog.cats.get(r.key());
                    l.setToolTipText(ci != null ? ci.name : null);
                } catch (RuntimeException ex) { l.setIcon(null); l.setToolTipText(null); }
                l.setIconTextGap(8);
                return l;
            }
        });
        ctx.onChange(() -> { list.revalidate(); list.repaint(); table.repaint(); });   // también cuando terminan de indexarse los iconos
        JPanel left = BcuTheme.panel(new BorderLayout(0, 10));
        left.add(new JScrollPane(list), BorderLayout.CENTER);
        BcuButton nw = new BcuButton("New banner"), del = new BcuButton("Delete banner");
        nw.addActionListener(e -> { ctx.banners.add(new Banner()); ctx.changed(); refresh(ctx.banners.size() - 1); });
        del.addActionListener(e -> { int i = list.getSelectedIndex(); if (i >= 0 && ctx.banners.size() > 1) { ctx.banners.remove(i); ctx.changed(); refresh(0); } });
        JPanel lb = BcuTheme.panel(new GridLayout(2, 1, 0, 8)); lb.add(nw); lb.add(del);
        left.add(lb, BorderLayout.SOUTH); left.setPreferredSize(new Dimension(240, 0));

        JPanel fields = BcuTheme.panel(new GridLayout(4, 2, 8, 8));
        fields.add(new JLabel("Nombre")); fields.add(name);
        fields.add(new JLabel("Coste multi (Cat Food)")); fields.add(cost);
        fields.add(new JLabel("Gatos por multi")); fields.add(rolls);
        fields.add(new JLabel("XP por duplicado")); fields.add(dup);

        BcuButton add = new BcuButton("Add cat"), rem = new BcuButton("Remove cat"), apply = new BcuButton("Apply");
        add.addActionListener(e -> pool.addRow(new Object[]{"000000/0-0", 1}));
        rem.addActionListener(e -> { int r = table.getSelectedRow(); if (r >= 0) pool.removeRow(r); });
        apply.addActionListener(e -> apply());
        JPanel btns = BcuTheme.panel(new FlowLayout(FlowLayout.LEFT, 15, 0)); btns.add(add); btns.add(rem); btns.add(apply);

        JPanel right = BcuTheme.panel(new BorderLayout(0, 12));
        right.add(fields, BorderLayout.NORTH); right.add(new JScrollPane(table), BorderLayout.CENTER); right.add(btns, BorderLayout.SOUTH);
        add(left, BorderLayout.WEST); add(right, BorderLayout.CENTER);
        refresh(0);
    }

    /** Fila de la lista: nombre del banner y debajo una tira con los iconos de sus gatos (hasta 5, con "+n" si hay más). */
    private final class BannerCell implements ListCellRenderer<String> {
        private final JPanel box = BcuTheme.panel(new BorderLayout(0, 2));
        private final JLabel title = new JLabel();
        private final JPanel strip = BcuTheme.panel(new FlowLayout(FlowLayout.LEFT, 2, 0));
        BannerCell() { box.setBorder(BorderFactory.createEmptyBorder(3, 4, 3, 4)); box.add(title, BorderLayout.NORTH); box.add(strip, BorderLayout.CENTER); }

        @Override public Component getListCellRendererComponent(JList<? extends String> l, String v, int i, boolean sel, boolean foc) {
            Color bg = sel ? l.getSelectionBackground() : Color.WHITE;
            box.setBackground(bg); strip.setBackground(bg);
            title.setText(v); title.setForeground(sel ? l.getSelectionForeground() : Color.BLACK);
            strip.removeAll();
            if (i >= 0 && i < ctx.banners.size()) {
                Set<String> keys = new LinkedHashSet<>();
                for (Banner.Entry e : ctx.banners.get(i).pool) { try { keys.add(CatRef.parse(e.ref).key()); } catch (RuntimeException ignored) { } }
                int n = 0;
                for (String k : keys) {
                    if (n++ == 5) { strip.add(new JLabel("+" + (keys.size() - 5))); break; }
                    ImageIcon ic = ctx.icons.icon(k, 0, 36, 28);
                    if (ic != null) strip.add(new JLabel(ic));
                }
            }
            return box;
        }
    }

    private void refresh(int sel) {
        listModel.clear();
        for (Banner b : ctx.banners) listModel.addElement(b.name);
        list.setSelectedIndex(Math.min(sel, ctx.banners.size() - 1));
    }

    private void load() {
        int i = list.getSelectedIndex(); if (i < 0) return;
        Banner b = ctx.banners.get(i);
        name.setText(b.name); cost.setText("" + b.cost); rolls.setText("" + b.rolls); dup.setText("" + b.dupXp);
        pool.setRowCount(0);
        for (Banner.Entry e : b.pool) pool.addRow(new Object[]{e.ref, e.weight});
    }

    private void apply() {
        int i = list.getSelectedIndex(); if (i < 0) return;
        if (table.isEditing()) table.getCellEditor().stopCellEditing();
        try {
            Banner b = ctx.banners.get(i);
            b.name = name.getText(); b.cost = Integer.parseInt(cost.getText().trim());
            b.rolls = Integer.parseInt(rolls.getText().trim()); b.dupXp = Integer.parseInt(dup.getText().trim());
            b.pool.clear();
            for (int r = 0; r < pool.getRowCount(); r++) {
                String ref = String.valueOf(pool.getValueAt(r, 0)).trim();
                companion.model.CatRef.parse(ref);   // valida el formato
                b.pool.add(new Banner.Entry(ref, Integer.parseInt(String.valueOf(pool.getValueAt(r, 1)).trim())));
            }
            ctx.changed(); refresh(i);
        } catch (Exception ex) { JOptionPane.showMessageDialog(this, "Datos inválidos: " + ex.getMessage()); }
    }
}
