package companion.ui;

import companion.core.AppContext;
import companion.model.*;
import java.awt.*;
import java.util.Set;
import java.util.TreeSet;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;

/**
 * Editor por gato (con los iconos de sus formas arriba): nombre, nivel máximo, curva de XP, gato inicial, precio en la tienda (XP / Cat Food, con stage
 * opcional que lo desbloquea) y reglas de evolución (nivel y/o stage custom). Escribir un pack/id nuevo crea el gato.
 */
class CatEditorPanel extends JPanel {
    private static final String[] CURRENCY = {"No se vende", "XP", "Cat Food"};

    private final AppContext ctx;
    private final JComboBox<String> cat = new JComboBox<>();
    private final JTextField name = new JTextField(), maxLv = new JTextField(), xpBase = new JTextField(), xpCurve = new JTextField(), price = new JTextField();
    private final JCheckBox start = new JCheckBox("Gato inicial (se entrega en un save nuevo / Reset)");
    private final JComboBox<String> currency = new JComboBox<>(CURRENCY);
    private final JComboBox<String> shopStage = new JComboBox<>();
    private final DefaultTableModel rules = new DefaultTableModel(
            new Object[]{"De forma", "A forma", "Nivel mín (0=ninguno)", "Stage custom (stage_id de la campaña)", "Stage Y nivel (ambos)",
                    "XP (coste)", "Cat Food (coste)", "Materiales (id:cantidad, ...)"}, 0) {
        @Override public Class<?> getColumnClass(int c) { return c == 4 ? Boolean.class : c == 3 || c == 7 ? String.class : Integer.class; }
    };
    private final JTable table = new JTable(rules);
    private boolean filling;
    private final JPanel iconStrip = BcuTheme.panel(new FlowLayout(FlowLayout.LEFT, 14, 0));   // icono de cada forma del gato elegido

    CatEditorPanel(AppContext ctx) {
        super(new BorderLayout(0, 12)); this.ctx = ctx; setBackground(Color.WHITE);
        setBorder(BorderFactory.createEmptyBorder(20, 10, 20, 20));
        cat.setEditable(true); shopStage.setEditable(true);
        cat.addActionListener(e -> { if (!filling) load(); });
        cat.setRenderer(new DefaultListCellRenderer() {      // la lista desplegable muestra icono, pack/id y nombre
            @Override public Component getListCellRendererComponent(JList<?> l, Object v, int i, boolean sel, boolean foc) {
                JLabel c = (JLabel) super.getListCellRendererComponent(l, v, i, sel, foc);
                String key = keyOf(v);
                if (key != null) {
                    Catalog.CatInfo ci = ctx.catalog.cats.get(key);
                    c.setText(key + (ci != null ? "  —  " + ci.name : ""));
                    c.setIcon(ctx.icons.icon(key, 0, 48, 38));
                    c.setIconTextGap(8);
                }
                return c;
            }
        });
        iconStrip.setPreferredSize(new Dimension(0, 110));

        JPanel top = BcuTheme.panel(new GridLayout(0, 2, 8, 8));
        top.add(new JLabel("Gato (pack/id, ej. 000000/14)")); top.add(cat);
        top.add(new JLabel("Nombre")); top.add(name);
        top.add(new JLabel("Nivel máximo")); top.add(maxLv);
        top.add(new JLabel("XP base (coste = base × nivel)")); top.add(xpBase);
        top.add(new JLabel("Curva de XP: 10 valores; coste = valor[nivel mod 10] × (nivel ÷ 10 + 1) (vacío = XP base)")); top.add(xpCurve);
        top.add(new JLabel("Inicial")); top.add(start);
        top.add(new JLabel("Tienda: pagar con")); top.add(currency);
        top.add(new JLabel("Tienda: precio")); top.add(price);
        top.add(new JLabel("Tienda: aparece al completar stage (vacío = siempre)")); top.add(shopStage);

        BcuButton newCat = new BcuButton("New cat"), add = new BcuButton("Add rule"), rem = new BcuButton("Remove rule"),
                give = new BcuButton("Give now"), addMat = new BcuButton("Add material"), auto = new BcuButton("Vincular"), all = new BcuButton("Vincular todos"), del = new BcuButton("Delete cat"), apply = new BcuButton("Apply"), only = new BcuButton("Solo este inicial");
        newCat.addActionListener(e -> newCat());
        add.addActionListener(e -> rules.addRow(new Object[]{0, 1, 10, "", Boolean.TRUE, 0, 0, ""}));
        rem.addActionListener(e -> { int r = table.getSelectedRow(); if (r >= 0) rules.removeRow(r); });
        give.addActionListener(e -> give());
        addMat.addActionListener(e -> addMaterial());
        auto.addActionListener(e -> autoFill()); all.addActionListener(e -> linkAll()); del.addActionListener(e -> deleteCat());
        apply.addActionListener(e -> apply());
        only.addActionListener(e -> onlyStarter());
        JPanel btns = BcuTheme.panel(new GridLayout(0, 5, 12, 8));      // los botones pasan a otra fila si no caben
        btns.add(newCat); btns.add(add); btns.add(rem); btns.add(addMat); btns.add(auto); btns.add(all); btns.add(del); btns.add(give); btns.add(only); btns.add(apply);
        JPanel head = BcuTheme.panel(new BorderLayout(0, 8)); head.add(iconStrip, BorderLayout.NORTH); head.add(top, BorderLayout.CENTER);
        JScrollPane ts = new JScrollPane(table); ts.setPreferredSize(new Dimension(0, 180));
        JPanel content = BcuTheme.panel(new BorderLayout(0, 12));
        content.add(head, BorderLayout.NORTH); content.add(ts, BorderLayout.CENTER); content.add(btns, BorderLayout.SOUTH);
        JScrollPane page = new JScrollPane(content);            // pantalla pequeña: toda la página se desplaza
        page.setBorder(null); page.getVerticalScrollBar().setUnitIncrement(18);
        add(page, BorderLayout.CENTER);

        // columnas "De forma" / "A forma": icono de esa forma del gato elegido (solo si la forma tiene icono propio)
        table.setRowHeight(46);
        javax.swing.table.DefaultTableCellRenderer formCell = new javax.swing.table.DefaultTableCellRenderer() {
            @Override public Component getTableCellRendererComponent(JTable t, Object v, boolean sel, boolean foc, int row, int c) {
                JLabel l = (JLabel) super.getTableCellRendererComponent(t, v, sel, foc, row, c);
                String key = keyOf(cat.getSelectedItem());
                int f = v instanceof Integer ? (Integer) v : -1;
                l.setIcon(key != null && ctx.icons.hasForm(key, f) ? ctx.icons.icon(key, f, 48, 38) : null);
                l.setIconTextGap(8); l.setHorizontalAlignment(SwingConstants.LEFT);
                return l;
            }
        };
        table.getColumnModel().getColumn(0).setCellRenderer(formCell);
        table.getColumnModel().getColumn(1).setCellRenderer(formCell);

        table.getColumnModel().getColumn(7).setCellRenderer((t, v, sel, foc, row, c) -> {     // iconos de los materiales con su cantidad
            JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 2));
            p.setBackground(sel ? t.getSelectionBackground() : Color.WHITE);
            for (java.util.Map.Entry<String, Integer> e : EvolutionRule.decode(String.valueOf(v)).entrySet())
                p.add(new JLabel("x" + e.getValue(), ctx.materials.icon(e.getKey(), 34), SwingConstants.LEFT));
            return p;
        });
        table.getColumnModel().getColumn(7).setPreferredWidth(260);

        JComboBox<String> stages = new JComboBox<>(); stages.setEditable(true);
        table.getColumnModel().getColumn(3).setCellEditor(new DefaultCellEditor(stages));
        table.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override public void mousePressed(java.awt.event.MouseEvent e) {
                stages.removeAllItems(); stages.addItem("");
                for (String id : ctx.store.allStageIds()) stages.addItem(id);
            }
        });
        ctx.onChange(this::fill);
        fill();
    }

    /** pack/id normalizado ("000000/014-0" → "000000/14") o null si no es válido. */
    private static String keyOf(Object o) {
        try { return o == null || o.toString().trim().isEmpty() ? null : CatRef.parse(o.toString()).key(); }
        catch (RuntimeException e) { return null; }
    }

    private void fill() {
        filling = true;
        Object sel = cat.getSelectedItem(), st = shopStage.getSelectedItem();
        Set<String> keys = new TreeSet<>();
        for (String k : ctx.catalog.cats.keySet()) keys.add(CatRef.norm(k));
        for (String k : ctx.save.cats.keySet()) keys.add(CatRef.norm(k));
        for (Banner b : ctx.banners) for (Banner.Entry e : b.pool) keys.add(CatRef.parse(e.ref).key());
        cat.removeAllItems();
        for (String k : keys) cat.addItem(k);
        if (sel != null) cat.setSelectedItem(sel);
        shopStage.removeAllItems(); shopStage.addItem("");
        for (String id : ctx.store.allStageIds()) shopStage.addItem(id);
        if (st != null) shopStage.setSelectedItem(st);
        filling = false;
        refreshIcons();
    }

    /** Rehace la tira de iconos: una imagen por cada forma que el gato tiene (normal, evolucionada, verdadera, definitiva). */
    private void refreshIcons() {
        iconStrip.removeAll();
        String key = keyOf(cat.getSelectedItem());
        if (key != null) for (int f = 0; f < 4; f++) {
            if (!ctx.icons.hasForm(key, f)) continue;
            ImageIcon ic = ctx.icons.icon(key, f, 96, 75);
            if (ic == null) continue;
            JLabel l = new JLabel("Forma " + f, ic, SwingConstants.CENTER);
            l.setVerticalTextPosition(SwingConstants.BOTTOM); l.setHorizontalTextPosition(SwingConstants.CENTER);
            iconStrip.add(l);
        }
        if (iconStrip.getComponentCount() == 0)
            iconStrip.add(new JLabel(key == null ? " " : "Sin icono para " + key + " (puedes poner el tuyo en game_data/icons/" + key.replace('/', '_') + "-0.png)"));
        iconStrip.revalidate(); iconStrip.repaint(); table.repaint();
    }

    private void load() {
        String key = keyOf(cat.getSelectedItem()); if (key == null) return;
        refreshIcons();
        Catalog.CatInfo i = ctx.catalog.cats.get(key);
        if (i == null) { i = new Catalog.CatInfo(); i.name = "Cat " + key; ctx.evoImport.fill(key, i); }   // aún no existe: se crea con Apply (gato original => ya viene con sus requisitos)
        name.setText(i.name); maxLv.setText("" + i.maxLevel); xpBase.setText("" + i.xpBase);
        StringBuilder cs = new StringBuilder();
        if (i.xpCurve != null) for (int v : i.xpCurve) cs.append(cs.length() > 0 ? ", " : "").append(v);
        xpCurve.setText(cs.toString());
        start.setSelected(i.start);
        currency.setSelectedIndex(ShopCur.index(i.shopCurrency));
        price.setText(i.shopPrice > 0 ? "" + i.shopPrice : "");
        shopStage.setSelectedItem(i.shopStage);
        rules.setRowCount(0);
        for (EvolutionRule r : i.evolutions) rules.addRow(new Object[]{r.fromForm, r.toForm, r.minLevel, r.stageRef, r.requireAll, r.xp, r.catFood, EvolutionRule.encode(r.materials)});
    }

    /** Añade un material (con su imagen) al coste de la regla seleccionada. */
    private void addMaterial() {
        int r = table.getSelectedRow();
        if (r < 0) { JOptionPane.showMessageDialog(this, "Selecciona una regla de evolución."); return; }
        if (table.isEditing()) table.getCellEditor().stopCellEditing();
        JComboBox<String> cb = new JComboBox<>(ctx.materials.ids().toArray(new String[0]));
        cb.setRenderer(new DefaultListCellRenderer() {
            @Override public Component getListCellRendererComponent(JList<?> l, Object v, int i, boolean sel, boolean foc) {
                JLabel c = (JLabel) super.getListCellRendererComponent(l, v, i, sel, foc);
                c.setText(ctx.materials.name(String.valueOf(v))); c.setIcon(ctx.materials.icon(String.valueOf(v), 28));
                return c;
            }
        });
        JTextField q = new JTextField("1");
        if (JOptionPane.showConfirmDialog(this, new Object[]{"Material", cb, "Cantidad", q}, "Add material", JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return;
        try {
            java.util.Map<String, Integer> m = EvolutionRule.decode(String.valueOf(rules.getValueAt(r, 7)));
            m.put(String.valueOf(cb.getSelectedItem()), Math.max(1, Integer.parseInt(q.getText().trim())));
            rules.setValueAt(EvolutionRule.encode(m), r, 7);
        } catch (NumberFormatException ex) { JOptionPane.showMessageDialog(this, "Cantidad inválida."); }
    }

    /** Vincula este gato a unitbuy.csv: niveles y materiales de evolución del juego original (solo pack 000000). */
    private void autoFill() {
        String key = keyOf(cat.getSelectedItem()); if (key == null) return;
        if (!ctx.evoImport.fill(key, ctx.catalog.info(key))) {
            JOptionPane.showMessageDialog(this, "Solo los gatos originales (000000/id) existen en unitbuy.csv; los custom se editan a mano.");
            return;
        }
        ctx.changed(); load();
    }

    /** Vincula todos los gatos originales del catálogo y de tu save. */
    private void linkAll() {
        if (JOptionPane.showConfirmDialog(this, "Se reemplazan las reglas de evolución de todos los gatos originales por las de unitbuy.csv\n(se conserva el stage custom de cada regla). ¿Continuar?", "Vincular todos", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;
        Set<String> keys = new TreeSet<>(ctx.catalog.cats.keySet());
        keys.addAll(ctx.save.cats.keySet());
        int n = 0;
        for (String k : keys) if (ctx.evoImport.fill(k, ctx.catalog.info(k))) n++;
        ctx.changed(); load();
        JOptionPane.showMessageDialog(this, n + " gatos vinculados (" + ctx.evoImport.source() + ").");
    }

    /** Borra el gato del catálogo, de tu save y del equipo. */
    private void deleteCat() {
        String key = keyOf(cat.getSelectedItem()); if (key == null) return;
        if (JOptionPane.showConfirmDialog(this, "¿Borrar " + key + " del catálogo, de tu save y del equipo?", "Delete cat", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;
        ctx.catalog.cats.remove(key);
        ctx.save.cats.remove(key);
        for (int i = 0; i < PlayerSave.SLOTS; i++) if (key.equals(ctx.save.lineup[i])) ctx.save.lineup[i] = null;
        ctx.changed();
        cat.setSelectedItem(null);
        name.setText(""); rules.setRowCount(0);
        refreshIcons();
    }

    private void newCat() {
        String s = JOptionPane.showInputDialog(this, "Referencia del gato en BCU (pack/id, ej. 000000/14):");
        String key = keyOf(s);
        if (key == null) { if (s != null) JOptionPane.showMessageDialog(this, "Referencia inválida: " + s); return; }
        ctx.catalog.info(key);
        ctx.changed();
        cat.setSelectedItem(key);
        load();
    }

    private void give() {
        String key = keyOf(cat.getSelectedItem()); if (key == null) return;
        if (!ctx.save.cats.containsKey(key)) { ctx.save.cats.put(key, new CatState(key)); ctx.changed(); }
    }

    /** Deja este gato como único inicial (los demás pierden la marca) y guarda. El Reset entregará solo este gato. */
    private void onlyStarter() {
        String key = keyOf(cat.getSelectedItem());
        if (key == null) { JOptionPane.showMessageDialog(this, "Escribe un gato válido (pack/id)."); return; }
        for (Catalog.CatInfo ci : ctx.catalog.cats.values()) ci.start = false;
        ctx.catalog.info(key).start = true;
        start.setSelected(true);
        ctx.changed();
    }

    private void apply() {
        String key = keyOf(cat.getSelectedItem());
        if (key == null) { JOptionPane.showMessageDialog(this, "Escribe un gato válido (pack/id)."); return; }
        if (table.isEditing()) table.getCellEditor().stopCellEditing();
        try {
            int max = Integer.parseInt(maxLv.getText().trim()), xp = Integer.parseInt(xpBase.getText().trim());
            int cur = currency.getSelectedIndex();
            int pr = price.getText().trim().isEmpty() ? 0 : Integer.parseInt(price.getText().trim());
            if (cur > 0 && pr <= 0) { JOptionPane.showMessageDialog(this, "Indica un precio mayor que 0 para venderlo en la tienda."); return; }
            java.util.List<EvolutionRule> list = new java.util.ArrayList<>();
            for (int r = 0; r < rules.getRowCount(); r++) {
                EvolutionRule er = new EvolutionRule((Integer) rules.getValueAt(r, 0), (Integer) rules.getValueAt(r, 1),
                        (Integer) rules.getValueAt(r, 2), String.valueOf(rules.getValueAt(r, 3)).trim(), Boolean.TRUE.equals(rules.getValueAt(r, 4)));
                er.xp = Math.max(0, (Integer) rules.getValueAt(r, 5)); er.catFood = Math.max(0, (Integer) rules.getValueAt(r, 6));
                er.materials.putAll(EvolutionRule.decode(String.valueOf(rules.getValueAt(r, 7))));
                list.add(er);
            }
            for (EvolutionRule r : list)
                if (r.minLevel > max) { JOptionPane.showMessageDialog(this, "El nivel mínimo (" + r.minLevel + ") supera el nivel máximo (" + max + "): nunca podría evolucionar."); return; }

            Catalog.CatInfo i = ctx.catalog.info(key);
            i.name = name.getText().trim().isEmpty() ? "Cat " + key : name.getText().trim();
            i.maxLevel = max; i.xpBase = xp; i.start = start.isSelected();
            i.xpCurve = parseCurve(xpCurve.getText());
            i.shopCurrency = cur == 1 ? "xp" : cur == 2 ? "cat_food" : ""; i.shopPrice = cur == 0 ? 0 : pr;
            Object st = shopStage.getSelectedItem(); i.shopStage = cur == 0 || st == null ? "" : st.toString().trim();
            i.evolutions.clear(); i.evolutions.addAll(list);
            ctx.changed();
            cat.setSelectedItem(key);
        } catch (NumberFormatException ex) { JOptionPane.showMessageDialog(this, "Datos inválidos: " + ex.getMessage()); }
    }

    /** "200, 400, ..." -> int[]; vacío = null (usa XP base). Debe tener 1 a 10 valores positivos. */
    private static int[] parseCurve(String t) {
        if (t.trim().isEmpty()) return null;
        String[] p = t.split(",");
        if (p.length > 10) throw new NumberFormatException("la curva de XP admite hasta 10 valores");
        int[] c = new int[p.length];
        for (int k = 0; k < p.length; k++) { c[k] = Integer.parseInt(p[k].trim()); if (c[k] <= 0) throw new NumberFormatException("los valores de la curva deben ser mayores que 0"); }
        return c;
    }

    /** Índice del combo de moneda para el valor guardado. */
    private static final class ShopCur {
        static int index(String c) { return "xp".equals(c) ? 1 : "cat_food".equals(c) ? 2 : 0; }
    }
}
