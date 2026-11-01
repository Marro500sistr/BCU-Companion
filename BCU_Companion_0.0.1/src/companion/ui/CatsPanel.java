package companion.ui;

import companion.core.*;
import companion.model.*;
import java.awt.*;
import javax.swing.*;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;

/** Colección: subir de nivel con XP, evolucionar, equipar. */
class CatsPanel extends JPanel {
    private final AppContext ctx;
    private final DefaultTableModel model = new DefaultTableModel(
            new Object[]{"ID", "Nombre", "Nivel", "Forma", "Coste XP", "Evolución", "Equipado"}, 0) {
        @Override public boolean isCellEditable(int r, int c) { return false; }
    };
    private final JTable table = new JTable(model);
    private final JLabel xp = new JLabel();
    private final JLabel msg = new JLabel(" ");
    private final JPanel costStrip = BcuTheme.panel(new FlowLayout(FlowLayout.LEFT, 14, 0));   // coste de la próxima evolución del gato elegido      // resultado de la última acción (cuánto XP se gastó, por qué no se pudo...)

    CatsPanel(AppContext ctx) {
        super(new BorderLayout(0, 12)); this.ctx = ctx; setBackground(Color.WHITE);
        setBorder(BorderFactory.createEmptyBorder(20, 10, 20, 20));
        BcuButton up = new BcuButton("Level up"), evo = new BcuButton("Evolve"), eq = new BcuButton("Equip / Unequip");
        up.addActionListener(e -> act(0)); evo.addActionListener(e -> act(1)); eq.addActionListener(e -> act(2));
        JPanel btns = BcuTheme.panel(new FlowLayout(FlowLayout.LEFT, 15, 0));
        btns.add(up); btns.add(evo); btns.add(eq);
        JPanel south = BcuTheme.panel(new GridLayout(0, 1, 0, 6));
        south.add(btns); south.add(xp); south.add(costStrip); south.add(msg);
        add(new JScrollPane(table), BorderLayout.CENTER); add(south, BorderLayout.SOUTH);
        iconColumn(table, model, 1, true);
        int[] widths = {90, 230, 70, 60, 120, 200, 80};
        for (int i = 0; i < widths.length; i++) table.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
        table.getSelectionModel().addListSelectionListener(e -> { if (!e.getValueIsAdjusting()) updateBalance(); });
        ctx.onChange(this::refresh);
        refresh();
    }

    /** Columna de nombre con el icono de la unidad a la izquierda (la clave está en la columna 0 del modelo). */
    private void iconColumn(JTable table, DefaultTableModel model, int col, boolean useForm) {
        table.setRowHeight(54);
        table.getColumnModel().getColumn(col).setCellRenderer(new DefaultTableCellRenderer() {
            @Override public Component getTableCellRendererComponent(JTable t, Object v, boolean sel, boolean foc, int row, int c) {
                JLabel l = (JLabel) super.getTableCellRendererComponent(t, v, sel, foc, row, c);
                String key = (String) model.getValueAt(t.convertRowIndexToModel(row), 0);
                CatState cs = useForm ? ctx.save.cats.get(key) : null;
                l.setIcon(ctx.icons.icon(key, cs == null ? 0 : cs.form, 64, 50));
                l.setIconTextGap(8);
                return l;
            }
        });
    }


    private void refresh() {
        model.setRowCount(0);
        PlayerSave s = ctx.save;
        for (CatState c : s.cats.values()) {
            EvolutionRule r = EvolutionService.available(s, ctx.catalog, c.key);
            model.addRow(new Object[]{c.key, ctx.catalog.info(c.key).name, c.level + "/" + ctx.catalog.info(c.key).maxLevel, c.form,
                    costText(s, c),
                    r != null ? "LISTA -> forma " + r.toForm : missingText(c),
                    LineupService.isEquipped(s, c.key) ? "sí" : ""});
        }
        updateBalance();
    }

    /** Coste del siguiente nivel; "—" si el gato está bloqueado (evolución pendiente o nivel máximo): ahí no se cobra nada. */
    private String costText(PlayerSave s, CatState c) {
        if (LevelService.evolutionGate(s, ctx.catalog, c.key) != null) return "— (evoluciona)";
        if (c.level >= ctx.catalog.info(c.key).maxLevel) return "— (máx.)";
        return String.valueOf(LevelService.cost(s, ctx.catalog, c.key));
    }

    /** "XP: 1500 | Subir Cat a Lv 4 cuesta 300" o el motivo por el que ahora no se puede subir. */
    private void updateBalance() {
        PlayerSave s = ctx.save;
        String t = "XP: " + s.xp;
        int row = table.getSelectedRow();
        if (row >= 0 && row < model.getRowCount()) {
            String key = (String) model.getValueAt(row, 0);
            CatState c = s.cats.get(key);
            if (c != null) {
                String why = LevelService.blockReason(s, ctx.catalog, key);
                String name = ctx.catalog.info(key).name;
                if (LevelService.evolutionGate(s, ctx.catalog, key) != null) t += "   |   " + name + ": evoluciona para seguir (sin coste)";
                else if (c.level >= ctx.catalog.info(key).maxLevel) t += "   |   " + name + ": nivel máximo";
                else t += "   |   " + name + " Lv " + c.level + " → " + (c.level + 1) + " cuesta " + LevelService.cost(s, ctx.catalog, key) + " XP" + (why == null ? "" : " (te faltan " + (LevelService.cost(s, ctx.catalog, key) - s.xp) + ")");
            }
        }
        xp.setText(t);
        showCost(row >= 0 && row < model.getRowCount() ? (String) model.getValueAt(row, 0) : null);
    }

    /** Coste de la próxima evolución con la imagen de cada material (tengo/necesito). */
    private void showCost(String key) {
        costStrip.removeAll();
        CatState c = key == null ? null : ctx.save.cats.get(key);
        EvolutionRule r = c == null ? null : ctx.catalog.info(key).ruleFrom(c.form);
        if (r != null && r.hasCost()) {
            costStrip.add(new JLabel("Evolución → forma " + r.toForm + ":"));
            if (r.xp > 0) costStrip.add(chip("xp", "XP ", ctx.save.xp, r.xp));
            if (r.catFood > 0) costStrip.add(chip("cat_food", "Cat Food ", ctx.save.catFood, r.catFood));
            for (java.util.Map.Entry<String, Integer> e : r.materials.entrySet())
                costStrip.add(chip(e.getKey(), "", ctx.materials.count(ctx.save, e.getKey()), e.getValue()));
        }
        costStrip.setPreferredSize(new Dimension(0, 42));
        costStrip.revalidate(); costStrip.repaint();
    }

    private JLabel chip(String id, String prefix, int have, int need) {
        JLabel l = new JLabel(prefix + have + "/" + need, ctx.materials.icon(id, 36), SwingConstants.LEFT);
        if (have < need) l.setForeground(new Color(0xB00020));
        return l;
    }

    /** Mensaje de la última acción, con salto de línea automático. */
    private void say(String t) {
        msg.setText("<html><body style='width:600px'>" + t.replace("&", "&amp;").replace("<", "&lt;") + "</body></html>");
    }

    private String missingText(CatState c) {
        String m = EvolutionService.missing(ctx.save, ctx.catalog, c);
        return m.isEmpty() ? "-" : "Falta: " + m;
    }

    private void act(int what) {
        int row = table.getSelectedRow(); if (row < 0) return;
        String key = (String) model.getValueAt(row, 0);
        PlayerSave s = ctx.save;
        CatState cs = s.cats.get(key);
        String name = ctx.catalog.info(key).name;
        if (what == 0) {
            int from = cs.level;
            String why = LevelService.blockReason(s, ctx.catalog, key);
            if (why != null) {                       // no se cobra nada
                say(why);
                if (LevelService.evolutionGate(s, ctx.catalog, key) != null) JOptionPane.showMessageDialog(this, why, "Evolución pendiente", JOptionPane.INFORMATION_MESSAGE);
                return;
            }
            int spent = LevelService.levelUp(s, ctx.catalog, key);
            String done = name + ": Lv " + from + " → " + cs.level + "   (-" + spent + " XP, quedan " + s.xp + ")";
            EvolutionRule gate = LevelService.evolutionGate(s, ctx.catalog, key);
            if (gate != null) done += EvolutionService.missing(s, ctx.catalog, cs).isEmpty()
                    ? "   ¡Listo para evolucionar a la forma " + gate.toForm + "! Pulsa Evolve (ya no se gastará más XP hasta entonces)."
                    : "   Nivel de evolución alcanzado; falta: " + EvolutionService.missing(s, ctx.catalog, cs);
            say(done);
        } else if (what == 1) {
            int from = cs.form;
            if (EvolutionService.evolve(s, ctx.catalog, key)) say(name + " evolucionó: forma " + from + " → " + cs.form + ". Ya puede seguir subiendo de nivel.");
            else say(name + " todavía no puede evolucionar: " + (EvolutionService.missing(s, ctx.catalog, cs).isEmpty() ? "no hay más formas" : EvolutionService.missing(s, ctx.catalog, cs)));
        }
        else if (LineupService.isEquipped(s, key)) { for (int i = 0; i < PlayerSave.SLOTS; i++) if (key.equals(s.lineup[i])) LineupService.unequip(s, i); }
        else if (!LineupService.equip(s, key, -1)) JOptionPane.showMessageDialog(this, "Equipo lleno (10).");
        ctx.changed();
        if (row < table.getRowCount()) table.setRowSelectionInterval(row, row);
    }
}
