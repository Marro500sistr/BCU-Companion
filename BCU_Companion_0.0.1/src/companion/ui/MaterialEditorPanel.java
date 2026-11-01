package companion.ui;

import companion.core.AppContext;
import companion.model.Material;
import java.awt.*;
import java.io.File;
import java.nio.file.*;
import java.util.*;
import java.util.List;
import javax.swing.*;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;

/** Editor de materiales de evolución: imagen + recompensa de intercambio (XP y/o Cat Food). Sirve para añadir frutas custom. */
class MaterialEditorPanel extends JPanel {
    private final AppContext ctx;
    private final DefaultTableModel model = new DefaultTableModel(
            new Object[]{"Imagen", "id", "Nombre", "Archivo (game_data/catfruits)", "XP al intercambiar", "Cat Food al intercambiar", "bc_id (juego)", "Semilla de (id fruta)"}, 0) {
        @Override public boolean isCellEditable(int r, int c) { return c != 0; }
        @Override public Class<?> getColumnClass(int c) { return c >= 4 && c <= 6 ? Integer.class : String.class; }
    };
    private final JTable table = new JTable(model);

    MaterialEditorPanel(AppContext ctx) {
        super(new BorderLayout(0, 12)); this.ctx = ctx; setBackground(Color.WHITE);
        setBorder(BorderFactory.createEmptyBorder(20, 10, 20, 20));
        BcuButton add = new BcuButton("New material"), rem = new BcuButton("Remove"), img = new BcuButton("Image..."),
                open = new BcuButton("Open folder"), apply = new BcuButton("Apply");
        add.addActionListener(e -> model.addRow(new Object[]{"", "nuevo_material", "Nuevo material", "White_actinidia.png", 0, 0, 0, ""}));
        rem.addActionListener(e -> { if (table.isEditing()) table.getCellEditor().stopCellEditing(); int r = table.getSelectedRow(); if (r >= 0) model.removeRow(r); });
        img.addActionListener(e -> pickImage());
        open.addActionListener(e -> { try { Desktop.getDesktop().open(ctx.materials.dir); } catch (Exception ex) { JOptionPane.showMessageDialog(this, ctx.materials.dir.getAbsolutePath()); } });
        apply.addActionListener(e -> apply());
        JPanel btns = BcuTheme.panel(new FlowLayout(FlowLayout.LEFT, 15, 0));
        btns.add(add); btns.add(rem); btns.add(img); btns.add(open); btns.add(apply);
        JLabel hint = new JLabel("<html>Imágenes en <b>" + ctx.materials.dir.getAbsolutePath() + "</b>. Sin imagen se usa White_actinidia.png. "
                + "Una semilla funde 5 → 1 de la fruta indicada en la última columna. En Cats / Shop pon los materiales de cada evolución como id:cantidad.</html>");
        JPanel south = BcuTheme.panel(new GridLayout(0, 1, 0, 6)); south.add(btns); south.add(hint);
        add(new JScrollPane(table), BorderLayout.CENTER); add(south, BorderLayout.SOUTH);
        table.setRowHeight(46);
        table.getColumnModel().getColumn(0).setCellRenderer(new DefaultTableCellRenderer() {
            @Override public Component getTableCellRendererComponent(JTable t, Object v, boolean sel, boolean foc, int row, int c) {
                JLabel l = (JLabel) super.getTableCellRendererComponent(t, "", sel, foc, row, c);
                String id = String.valueOf(model.getValueAt(t.convertRowIndexToModel(row), 1));
                Material m = ctx.materials.get(id);
                l.setIcon(m == null ? ctx.materials.icon("", 40) : ctx.materials.icon(id, 40));
                l.setHorizontalAlignment(SwingConstants.CENTER);
                return l;
            }
        });
        table.getColumnModel().getColumn(0).setPreferredWidth(70);
        fill();
    }

    private void fill() {
        model.setRowCount(0);
        for (Material m : ctx.materials.all()) model.addRow(new Object[]{"", m.id, m.name, m.image, m.xp, m.catFood, m.bcId, m.fuseTo});
    }

    /** Elige una imagen, la copia a game_data/catfruits y la asigna a la fila elegida. */
    private void pickImage() {
        int r = table.getSelectedRow();
        if (r < 0) { JOptionPane.showMessageDialog(this, "Selecciona un material."); return; }
        JFileChooser fc = new JFileChooser();
        fc.setFileFilter(new javax.swing.filechooser.FileNameExtensionFilter("Imágenes (png, jpg)", "png", "jpg", "jpeg"));
        if (fc.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return;
        File src = fc.getSelectedFile();
        try {
            Files.copy(src.toPath(), new File(ctx.materials.dir, src.getName()).toPath(), StandardCopyOption.REPLACE_EXISTING);
            model.setValueAt(src.getName(), r, 3);
            ctx.materials.reloadImages();
            table.repaint();
        } catch (Exception ex) { JOptionPane.showMessageDialog(this, "No se pudo copiar: " + ex.getMessage()); }
    }

    private void apply() {
        if (table.isEditing()) table.getCellEditor().stopCellEditing();
        List<Material> l = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (int r = 0; r < model.getRowCount(); r++) {
            String id = String.valueOf(model.getValueAt(r, 1)).trim().replaceAll("[\\s:,]", "_");
            if (id.isEmpty() || !seen.add(id)) { JOptionPane.showMessageDialog(this, "id vacío o repetido en la fila " + (r + 1)); return; }
            String img = String.valueOf(model.getValueAt(r, 3)).trim();
            l.add(new Material(id, String.valueOf(model.getValueAt(r, 2)).trim(), img.isEmpty() ? "White_actinidia.png" : img,
                    Math.max(0, num(r, 4)), Math.max(0, num(r, 5)), Math.max(0, num(r, 6)), String.valueOf(model.getValueAt(r, 7)).trim()));
        }
        ctx.materials.replaceAll(l);
        ctx.changed();
        fill();
    }

    private int num(int r, int c) { Object o = model.getValueAt(r, c); return o instanceof Number ? ((Number) o).intValue() : 0; }
}
