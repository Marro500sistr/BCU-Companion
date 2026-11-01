package companion.ui;

import companion.core.*;
import java.awt.*;
import java.util.List;
import javax.swing.*;
import companion.model.*;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;

/** Tienda: compra gatos con XP o Cat Food. */
class ShopPanel extends JPanel {
    private final AppContext ctx;
    private final DefaultTableModel model = new DefaultTableModel(new Object[]{"ID", "Nombre", "Precio", "Estado"}, 0) {
        @Override public boolean isCellEditable(int r, int c) { return false; }
    };
    private final JTable table = new JTable(model);
    private final JLabel balance = new JLabel();
    private List<ShopService.Offer> offers;

    ShopPanel(AppContext ctx) {
        super(new BorderLayout(0, 12)); this.ctx = ctx; setBackground(Color.WHITE);
        setBorder(BorderFactory.createEmptyBorder(20, 10, 20, 20));
        BcuButton buy = new BcuButton("Buy");
        buy.addActionListener(e -> buy());
        JPanel btns = BcuTheme.panel(new FlowLayout(FlowLayout.LEFT, 15, 0));
        btns.add(buy); btns.add(balance);
        add(new JScrollPane(table), BorderLayout.CENTER); add(btns, BorderLayout.SOUTH);
        iconColumn(table, model, 1, false);
        ctx.onChange(this::refresh);
        refresh();
    }

    /** Columna de nombre con el icono de la unidad a la izquierda (la clave está en la columna 0 del modelo). */
    private void iconColumn(JTable table, DefaultTableModel model, int col, boolean useForm) {
        table.setRowHeight(48);
        table.getColumnModel().getColumn(col).setCellRenderer(new DefaultTableCellRenderer() {
            @Override public Component getTableCellRendererComponent(JTable t, Object v, boolean sel, boolean foc, int row, int c) {
                JLabel l = (JLabel) super.getTableCellRendererComponent(t, v, sel, foc, row, c);
                String key = (String) model.getValueAt(t.convertRowIndexToModel(row), 0);
                CatState cs = useForm ? ctx.save.cats.get(key) : null;
                l.setIcon(ctx.icons.icon(key, cs == null ? 0 : cs.form, 56, 44));
                l.setIconTextGap(8);
                return l;
            }
        });
    }


    private void refresh() {
        offers = ShopService.offers(ctx.save, ctx.catalog);
        model.setRowCount(0);
        for (ShopService.Offer o : offers)
            model.addRow(new Object[]{o.key, o.name, o.priceLabel(),
                    o.owned ? "Comprado" : o.locked ? "Bloqueado: completa " + o.stage : "Disponible"});
        balance.setText("XP: " + ctx.save.xp + "  |  Cat Food: " + ctx.save.catFood);
    }

    private void buy() {
        int row = table.getSelectedRow(); if (row < 0) return;
        String err = ShopService.buy(ctx.save, ctx.catalog, (String) model.getValueAt(row, 0));
        if (err != null) { JOptionPane.showMessageDialog(this, err); return; }
        ctx.changed();
        if (row < table.getRowCount()) table.setRowSelectionInterval(row, row);
    }
}
