package companion.ui;

import companion.core.*;
import companion.model.*;
import java.awt.*;
import java.awt.datatransfer.StringSelection;
import java.awt.datatransfer.Transferable;
import java.io.File;
import java.nio.file.*;
import java.text.ParseException;
import java.util.*;
import java.util.List;
import javax.swing.*;
import javax.swing.event.*;
import javax.swing.table.DefaultTableModel;
import javax.swing.text.JTextComponent;
import javax.swing.tree.*;

/**
 * Editor del mapa: categorías → subcapítulos → niveles (premios, desbloqueos, posición en el mapa).
 * Autoguardado: cada cambio en un campo se vuelca al JSON tras una breve pausa (AutoSaver); no hay botón "Aplicar".
 */
class CampaignEditorPanel extends JPanel {
    /** Nodo del árbol. */
    static class TN {
        final String kind, catId; final Map<String, Object> data; final int si, li; final String label;
        TN(String kind, String catId, Map<String, Object> data, int si, int li, String label) {
            this.kind = kind; this.catId = catId; this.data = data; this.si = si; this.li = li; this.label = label;
        }
        @Override public String toString() { return label; }
    }

    private final AppContext ctx;
    private final CampaignStore st;
    private final DefaultMutableTreeNode root = new DefaultMutableTreeNode("Categorías");
    private final DefaultTreeModel tm = new DefaultTreeModel(root);
    private final JTree tree = new JTree(tm);
    private final JPanel form = new FormPanel();

    /** Panel del formulario dentro del JScrollPane: ocupa todo el alto/ancho visible si sobra espacio; si falta, aparece el scroll. */
    private static final class FormPanel extends JPanel implements Scrollable {
        FormPanel() { super(new BorderLayout()); setBackground(Color.WHITE); }
        @Override public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
        @Override public int getScrollableUnitIncrement(Rectangle r, int o, int d) { return 16; }
        @Override public int getScrollableBlockIncrement(Rectangle r, int o, int d) { return Math.max(16, (o == SwingConstants.VERTICAL ? r.height : r.width) - 16); }
        @Override public boolean getScrollableTracksViewportWidth() { Container c = getParent(); return c instanceof JViewport && c.getWidth() > getPreferredSize().width; }
        @Override public boolean getScrollableTracksViewportHeight() { Container c = getParent(); return c instanceof JViewport && c.getHeight() > getPreferredSize().height; }
    }

    // autoguardado del formulario abierto
    private final AutoSaver autosave = new AutoSaver(350, this::commit);
    private Runnable pending;                 // vuelca el formulario abierto a su JSON
    private DefaultMutableTreeNode pendingNode;
    private TN pendingTn;
    private boolean loading;                  // true mientras se rellena un formulario (no cuenta como cambio)

    CampaignEditorPanel(AppContext ctx) {
        super(new BorderLayout(10, 0)); this.ctx = ctx; this.st = ctx.store; setBackground(Color.WHITE);
        setBorder(BorderFactory.createEmptyBorder(15, 10, 15, 15));
        BcuButton addCat = new BcuButton("+ Categoría"), addSub = new BcuButton("+ Subcapítulo"), addLv = new BcuButton("+ Nivel"),
                del = new BcuButton("Eliminar"), camps = new BcuButton("Campañas…"), folder = new BcuButton("Ver carpeta"),
                link = new BcuButton("Vincular pack…");
        addCat.addActionListener(e -> addCat()); addSub.addActionListener(e -> addSub()); addLv.addActionListener(e -> addLevel());
        del.addActionListener(e -> del()); camps.addActionListener(e -> editCampaigns()); link.addActionListener(e -> linkPack());
        folder.addActionListener(e -> { try { Desktop.getDesktop().open(st.packs); } catch (Exception ex) { JOptionPane.showMessageDialog(this, st.packs.getAbsolutePath()); } });
        JPanel btns = BcuTheme.panel(new GridLayout(0, 2, 8, 8));
        for (BcuButton b : new BcuButton[]{addCat, addSub, addLv, del, camps, folder, link}) { b.setPreferredSize(new Dimension(130, 36)); btns.add(b); }
        JPanel left = BcuTheme.panel(new BorderLayout(0, 8));
        JScrollPane sp = new JScrollPane(tree); sp.setPreferredSize(new Dimension(290, 0));
        left.add(sp, BorderLayout.CENTER); left.add(btns, BorderLayout.SOUTH);
        tree.addTreeSelectionListener(e -> showForm());
        installDnD();
        add(left, BorderLayout.WEST); add(new JScrollPane(form), BorderLayout.CENTER);
        ctx.onFlush(autosave::flush);          // cerrar ventana / cambiar de modo / Attack guardan lo pendiente
        rebuild(null);
        showForm();
    }

    // ---- autoguardado ----

    /** Vuelca el formulario abierto, guarda el JSON y avisa al resto de la app (mapa de prueba, HUD…). */
    private void commit() {
        if (pending == null || pendingTn == null) return;
        pending.run();
        st.saveCat(pendingTn.catId);
        ctx.changed();
        refreshLabel();
    }

    /** Cambia el texto del nodo sin reconstruir el árbol (así no se pierde el foco al escribir). */
    private void refreshLabel() {
        if (pendingNode == null) return;
        TN t = pendingTn;
        String label = Json.str(t.data, t.kind.equals("level") ? "stage_name" : "name", "?");
        if (label.equals(t.label)) return;
        pendingTn = new TN(t.kind, t.catId, t.data, t.si, t.li, label);
        pendingNode.setUserObject(pendingTn);
        tm.nodeChanged(pendingNode);
    }

    private void touch() { if (!loading) autosave.touch(); }

    /** Conecta los campos al autoguardado. Llamar DESPUÉS de rellenarlos. */
    private void watch(JComponent... cs) {
        DocumentListener dl = new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { touch(); }
            public void removeUpdate(DocumentEvent e) { touch(); }
            public void changedUpdate(DocumentEvent e) { touch(); }
        };
        for (JComponent c : cs) {
            if (c instanceof JTextComponent) ((JTextComponent) c).getDocument().addDocumentListener(dl);
            else if (c instanceof JSpinner) {
                JSpinner sp = (JSpinner) c;
                sp.addChangeListener(e -> touch());
                if (sp.getEditor() instanceof JSpinner.DefaultEditor) ((JSpinner.DefaultEditor) sp.getEditor()).getTextField().getDocument().addDocumentListener(dl);
            } else if (c instanceof JComboBox) ((JComboBox<?>) c).addActionListener(e -> touch());
            else if (c instanceof JTable) ((JTable) c).getModel().addTableModelListener(e -> touch());
        }
    }

    private static int intVal(JSpinner s) {
        try { s.commitEdit(); } catch (ParseException ignored) { }
        return ((Number) s.getValue()).intValue();
    }

    // ---- árbol ----
    private void rebuild(String keepId) {
        root.removeAllChildren();
        DefaultMutableTreeNode keep = null;
        for (String cid : st.cats.keySet()) {
            Map<String, Object> c = st.cats.get(cid);
            DefaultMutableTreeNode cn = new DefaultMutableTreeNode(new TN("cat", cid, c, -1, -1, Json.str(c, "name", cid)));
            List<Map<String, Object>> subs = st.subs(cid);
            for (int i = 0; i < subs.size(); i++) {
                DefaultMutableTreeNode sn = new DefaultMutableTreeNode(new TN("sub", cid, subs.get(i), i, -1, Json.str(subs.get(i), "name", "?")));
                List<Map<String, Object>> lvs = st.levels(subs.get(i));
                for (int j = 0; j < lvs.size(); j++) {
                    DefaultMutableTreeNode ln = new DefaultMutableTreeNode(new TN("level", cid, lvs.get(j), i, j, Json.str(lvs.get(j), "stage_name", "?")));
                    sn.add(ln);
                    if (keepId != null && keepId.equals(Json.str(lvs.get(j), "stage_id", ""))) keep = ln;
                }
                cn.add(sn);
            }
            root.add(cn);
        }
        tm.reload();
        for (int i = 0; i < tree.getRowCount(); i++) tree.expandRow(i);
        if (keep != null) tree.setSelectionPath(new TreePath(keep.getPath()));
    }

    // ---- arrastrar y soltar ----
    private TN dragged;

    /**
     * Arrastra con el mouse: un subcapítulo hasta otra categoría (o sobre otro subcapítulo para ordenarlo ahí),
     * y un nivel hasta otro subcapítulo (o sobre otro nivel para ponerlo antes). Los stage_id no cambian, así que las referencias se mantienen.
     */
    private void installDnD() {
        if (!GraphicsEnvironment.isHeadless()) tree.setDragEnabled(true);
        tree.setDropMode(DropMode.ON);
        tree.setTransferHandler(new TransferHandler() {
            @Override public int getSourceActions(JComponent c) { return MOVE; }

            @Override protected Transferable createTransferable(JComponent c) {
                TN t = selected();
                if (t == null || t.kind.equals("cat")) { dragged = null; return null; }
                dragged = t;
                return new StringSelection(t.label);
            }

            @Override public boolean canImport(TransferSupport s) {
                if (!s.isDrop() || dragged == null) return false;
                TN to = dropTarget(s);
                return to != null && validMove(dragged, to);
            }

            @Override public boolean importData(TransferSupport s) {
                TN to = dropTarget(s);
                TN from = dragged;
                dragged = null;
                if (to == null || from == null || !validMove(from, to)) return false;
                SwingUtilities.invokeLater(() -> move(from, to));     // el árbol se reconstruye fuera del evento de arrastre
                return true;
            }
        });
    }

    private TN dropTarget(TransferHandler.TransferSupport s) {
        TreePath p = ((JTree.DropLocation) s.getDropLocation()).getPath();
        if (p == null) return null;
        Object n = ((DefaultMutableTreeNode) p.getLastPathComponent()).getUserObject();
        return n instanceof TN ? (TN) n : null;
    }

    private static boolean validMove(TN from, TN to) {
        boolean same = from.kind.equals(to.kind) && from.catId.equals(to.catId) && from.si == to.si && from.li == to.li;
        if (same) return false;
        if (from.kind.equals("sub")) return to.kind.equals("cat") || to.kind.equals("sub");
        return to.kind.equals("sub") || to.kind.equals("level");
    }

    @SuppressWarnings("unchecked")
    private void move(TN from, TN to) {
        autosave.flush();
        pending = null;
        String keepId = null;
        if (from.kind.equals("sub")) {
            List<Object> src = Json.jl(st.cats.get(from.catId), "subchapters"), dst = Json.jl(st.cats.get(to.catId), "subchapters");
            Object sub = src.remove(from.si);
            int at = to.kind.equals("cat") ? dst.size() : to.si;
            if (src == dst && from.si < at) at--;                          // al quitar el origen se corren los índices
            Map<String, Object> m = Json.map(sub);
            String id = Json.str(m, "subchapter_id", "x"), base = id;      // el id del subcapítulo es único dentro de su categoría
            for (int n = 2; ids(dst).contains(id); n++) id = base + "-" + n;
            m.put("subchapter_id", id);
            dst.add(Math.max(0, Math.min(at, dst.size())), sub);
        } else {
            Map<String, Object> srcSub = st.subs(from.catId).get(from.si), dstSub = st.subs(to.catId).get(to.si);
            List<Object> src = Json.jl(srcSub, "levels"), dst = Json.jl(dstSub, "levels");
            Object lv = src.remove(from.li);
            int at = to.kind.equals("sub") ? dst.size() : to.li;
            if (src == dst && from.li < at) at--;
            dst.add(Math.max(0, Math.min(at, dst.size())), lv);
            keepId = Json.str(Json.map(lv), "stage_id", "");
        }
        st.saveCat(from.catId);
        if (!to.catId.equals(from.catId)) st.saveCat(to.catId);
        ctx.changed();
        rebuild(keepId);
    }

    private static Set<String> ids(List<Object> subs) {
        Set<String> s = new HashSet<>();
        for (Object o : subs) s.add(Json.str(Json.map(o), "subchapter_id", ""));
        return s;
    }

    private DefaultMutableTreeNode selectedNode() {
        Object o = tree.getLastSelectedPathComponent();
        return o instanceof DefaultMutableTreeNode ? (DefaultMutableTreeNode) o : null;
    }

    private TN selected() {
        DefaultMutableTreeNode n = selectedNode();
        return n != null && n.getUserObject() instanceof TN ? (TN) n.getUserObject() : null;
    }

    private String ask(String msg) {
        String s = JOptionPane.showInputDialog(this, msg);
        return s == null || s.trim().isEmpty() ? null : s.trim();
    }

    /** Operación estructural: guarda, reconstruye el árbol y avisa a la app. */
    private void saved(String cat, String keepId) { st.saveCat(cat); ctx.changed(); rebuild(keepId); }

    private void addCat() {
        autosave.flush();
        String name = ask("Nombre de la categoría (ej. Impractical Lie):"); if (name == null) return;
        String id = CampaignStore.unique(CampaignStore.slug(name), st.cats.keySet());
        st.cats.put(id, Json.mk("category_id", id, "name", name, "subchapters", Json.lst()));
        saved(id, null);
    }

    private void addSub() {
        autosave.flush();
        TN t = selected();
        if (t == null) { JOptionPane.showMessageDialog(this, "Selecciona una categoría."); return; }
        String name = ask("Nombre del subcapítulo (ej. False Canopy):"); if (name == null) return;
        Json.jl(st.cats.get(t.catId), "subchapters").add(Json.mk("subchapter_id", CampaignStore.slug(name), "name", name, "background", "", "levels", Json.lst()));
        saved(t.catId, null);
    }

    private void addLevel() {
        autosave.flush();
        TN t = selected();
        if (t == null || t.si < 0) { JOptionPane.showMessageDialog(this, "Selecciona un subcapítulo."); return; }
        String name = ask("Nombre del nivel (ej. Ouroboros Forest):"); if (name == null) return;
        String id = CampaignStore.unique(CampaignStore.slug(name), st.allStageIds());
        List<Object> lvs = Json.jl(st.subs(t.catId).get(t.si), "levels");
        lvs.add(CampaignStore.level(id, name, "", Math.min(0.9, 0.12 + 0.16 * lvs.size()), 0.5, Json.lst(), Json.lst()));
        saved(t.catId, id);
    }

    private void del() {
        autosave.flush();
        TN t = selected(); if (t == null) return;
        Object[] opts = {"Backup y eliminar", "Eliminar", "Cancelar"};
        int ch = JOptionPane.showOptionDialog(this, "¿Eliminar \"" + t.label + "\"?\n\"Backup y eliminar\" guarda antes una copia de todas las campañas (se restaura desde Backups).",
                "Confirmar", JOptionPane.DEFAULT_OPTION, JOptionPane.WARNING_MESSAGE, null, opts, opts[0]);
        if (ch < 0 || ch > 1) return;
        pending = null;
        if (ch == 0) { ctx.saveNow(); ctx.backup.create("antes-de-borrar"); }     // solo si el jugador lo pide
        if (t.kind.equals("cat")) {
            st.cats.remove(t.catId);
            File f = new File(new File(st.packs, t.catId), "category.json");
            f.delete(); f.getParentFile().delete();
            ctx.changed(); rebuild(null);
        } else if (t.kind.equals("sub")) {
            Json.jl(st.cats.get(t.catId), "subchapters").remove(t.si); saved(t.catId, null);
        } else {
            Json.jl(st.subs(t.catId).get(t.si), "levels").remove(t.li); saved(t.catId, null);
        }
    }

    /** Lee un pack de BCU y genera/actualiza categoría, subcapítulos y niveles con sus referencias pack/mapa-stage. */
    private void linkPack() {
        autosave.flush();
        ctx.rescanPacks();
        List<PackInfo> ps = ctx.packs();
        if (ps.isEmpty()) {
            JOptionPane.showMessageDialog(this, "No se encontraron packs en " + ctx.bcu.workspace().getPath() + " ni en " + ctx.bcu.packs().getPath() + ".");
            return;
        }
        PackInfo pre = ps.get(0);
        TN t = selected();
        if (t != null && t.kind.equals("level")) {
            String ref = Json.str(t.data, "bcu_ref", "");
            for (PackInfo p : ps) if (ref.startsWith(p.id + "/")) pre = p;
        }
        Object r = JOptionPane.showInputDialog(this, "Pack de BCU a vincular (se crean/actualizan sus mapas y stages):", "Vincular pack",
                JOptionPane.PLAIN_MESSAGE, null, ps.toArray(), pre);
        if (r == null) return;
        PackLinker.Result res = PackLinker.link(ctx, (PackInfo) r);
        if (res.error != null) { JOptionPane.showMessageDialog(this, res.error); return; }
        ctx.changed();
        rebuild(null);
        JOptionPane.showMessageDialog(this, res.summary());
    }

    private void editCampaigns() {
        autosave.flush();
        DefaultTableModel m = new DefaultTableModel(new Object[]{"Nombre del botón", "IDs de categorías (separados por coma)"}, 0);
        for (Map<String, Object> c : st.campaignList()) {
            StringBuilder ids = new StringBuilder();
            for (Object o : Json.list(c.get("categories"))) ids.append(ids.length() > 0 ? "," : "").append(o);
            m.addRow(new Object[]{Json.str(c, "name", ""), ids.toString()});
        }
        JTable table = new JTable(m);
        BcuButton add = new BcuButton("+ Campaña"), rem = new BcuButton("Quitar");
        BcuButton pickCats = new BcuButton("Elegir categorías…");
        add.addActionListener(e -> m.addRow(new Object[]{"Nueva campaña", ""}));
        rem.addActionListener(e -> { if (table.getSelectedRow() >= 0) m.removeRow(table.getSelectedRow()); });
        pickCats.addActionListener(e -> {
            int r = table.getSelectedRow();
            if (r < 0) { JOptionPane.showMessageDialog(this, "Selecciona primero una campaña de la tabla."); return; }
            if (table.isEditing()) table.getCellEditor().stopCellEditing();
            Set<String> have = new HashSet<>(resolveCatIds(String.valueOf(m.getValueAt(r, 1)), null));
            JPanel box = new JPanel(new GridLayout(0, 1, 0, 2));
            Map<String, JCheckBox> cbs = new LinkedHashMap<>();
            for (String cid : st.cats.keySet()) {
                JCheckBox cb = new JCheckBox(Json.str(st.cats.get(cid), "name", cid) + "  [" + cid + "]", have.contains(cid));
                cbs.put(cid, cb); box.add(cb);
            }
            if (cbs.isEmpty()) { JOptionPane.showMessageDialog(this, "Aún no hay categorías. Crea una con \"+ Categoría\"."); return; }
            if (JOptionPane.showConfirmDialog(this, new JScrollPane(box), "Categorías de la campaña", JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return;
            StringBuilder ids = new StringBuilder();
            for (Map.Entry<String, JCheckBox> en : cbs.entrySet()) if (en.getValue().isSelected()) ids.append(ids.length() > 0 ? "," : "").append(en.getKey());
            m.setValueAt(ids.toString(), r, 1);
        });
        JPanel p = BcuTheme.panel(new BorderLayout(0, 8));
        p.add(new JLabel("Campañas (botones tras pulsar Play)"), BorderLayout.NORTH);
        p.add(new JScrollPane(table), BorderLayout.CENTER);
        JPanel b = BcuTheme.panel(new FlowLayout(FlowLayout.LEFT)); b.add(add); b.add(rem); b.add(pickCats); p.add(b, BorderLayout.SOUTH);
        p.setPreferredSize(new Dimension(560, 300));
        if (JOptionPane.showConfirmDialog(this, p, "Campañas", JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return;
        if (table.isEditing()) table.getCellEditor().stopCellEditing();
        List<Object> out = new ArrayList<>();
        for (int r = 0; r < m.getRowCount(); r++) {
            List<String> unknown = new ArrayList<>();
            List<Object> ids = new ArrayList<>(resolveCatIds(String.valueOf(m.getValueAt(r, 1)), unknown));
            if (!unknown.isEmpty()) JOptionPane.showMessageDialog(this, "En \"" + m.getValueAt(r, 0) + "\" no existe la categoría: " + String.join(", ", unknown)
                    + "\nIDs disponibles: " + String.join(", ", st.cats.keySet()));
            out.add(Json.mk("name", String.valueOf(m.getValueAt(r, 0)).trim(), "categories", ids));
        }
        st.campaigns.put("campaigns", out);
        st.saveCampaigns(); ctx.changed();
    }

    /** Convierte "id, Nombre, id2" en ids válidos de categoría (acepta el id o el nombre; lo desconocido va a unknown). */
    private List<String> resolveCatIds(String text, List<String> unknown) {
        List<String> out = new ArrayList<>();
        for (String tok : text.split(",")) {
            String t = tok.trim(); if (t.isEmpty() || t.equals("null")) continue;
            String found = null;
            for (String cid : st.cats.keySet())
                if (cid.equalsIgnoreCase(t) || Json.str(st.cats.get(cid), "name", cid).equalsIgnoreCase(t)) { found = cid; break; }
            if (found == null) { if (unknown != null) unknown.add(t); }
            else if (!out.contains(found)) out.add(found);
        }
        return out;
    }

    // ---- formularios ----
    private void showForm() {
        autosave.flush();                     // guarda el formulario anterior antes de reemplazarlo
        pending = null; pendingNode = null; pendingTn = null;
        form.removeAll();
        TN t = selected();
        JPanel p;
        loading = true;
        try {
            if (t == null) p = msg("Selecciona o crea una categoría, subcapítulo o nivel.");
            else if (t.kind.equals("cat")) p = catForm(t);
            else if (t.kind.equals("sub")) p = subForm(t);
            else p = levelForm(t);
        } finally { loading = false; }
        form.add(p, t != null && t.kind.equals("level") ? BorderLayout.CENTER : BorderLayout.NORTH);   // el nivel estira su mapa a todo el espacio libre
        form.revalidate(); form.repaint();
    }

    /** Registra qué volcar y a quién avisar cuando cambie algo del formulario abierto. */
    private void bind(TN t, Runnable apply) { pending = apply; pendingTn = t; pendingNode = selectedNode(); }

    private JPanel msg(String s) { JPanel p = BcuTheme.panel(new BorderLayout()); p.add(new JLabel(s), BorderLayout.NORTH); return p; }

    private int row;
    private void row(JPanel p, String label, JComponent c) {
        GridBagConstraints g = new GridBagConstraints();
        g.gridy = row++; g.insets = new Insets(4, 4, 4, 4); g.anchor = GridBagConstraints.WEST;
        g.gridx = 0; p.add(new JLabel(label), g);
        g.gridx = 1; g.weightx = 1; g.fill = GridBagConstraints.HORIZONTAL; p.add(c, g);
    }

    /** Como row(), pero el componente se estira también en vertical y se lleva todo el espacio libre (el mapa del stage). */
    private void rowFill(JPanel p, String label, JComponent c) {
        GridBagConstraints g = new GridBagConstraints();
        g.gridy = row++; g.insets = new Insets(4, 4, 4, 4); g.anchor = GridBagConstraints.NORTHWEST;
        g.gridx = 0; p.add(new JLabel(label), g);
        g.gridx = 1; g.weightx = 1; g.weighty = 1; g.fill = GridBagConstraints.BOTH; p.add(c, g);
    }

    private JPanel grid() { row = 0; return BcuTheme.panel(new GridBagLayout()); }

    private JPanel catForm(TN t) {
        JPanel p = grid();
        JTextField name = new JTextField(Json.str(t.data, "name", ""), 24);
        row(p, "ID (carpeta del pack)", new JLabel(t.catId));
        row(p, "Nombre de categoría", name);
        bind(t, () -> t.data.put("name", name.getText().trim()));
        watch(name);
        return p;
    }

    private JPanel subForm(TN t) {
        JPanel p = grid();
        JTextField name = new JTextField(Json.str(t.data, "name", ""), 24);
        JComboBox<String> bg = new JComboBox<>();
        fillBackgrounds(bg, Json.str(t.data, "background", ""));
        BcuButton imp = new BcuButton("Importar imagen…");
        imp.addActionListener(e -> {
            JFileChooser fc = new JFileChooser();
            fc.setFileFilter(new javax.swing.filechooser.FileNameExtensionFilter("Imágenes", "png", "jpg", "jpeg", "gif"));
            if (fc.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return;
            try {
                File dst = new File(st.back, fc.getSelectedFile().getName());
                Files.copy(fc.getSelectedFile().toPath(), dst.toPath(), StandardCopyOption.REPLACE_EXISTING);
                st.clearImageCache(); fillBackgrounds(bg, dst.getName());
                autosave.touch();
            } catch (Exception ex) { JOptionPane.showMessageDialog(this, ex.getMessage()); }
        });
        JPanel bgRow = BcuTheme.panel(new BorderLayout(8, 0)); bgRow.add(bg, BorderLayout.CENTER); bgRow.add(imp, BorderLayout.EAST);
        row(p, "ID", new JLabel(Json.str(t.data, "subchapter_id", "")));
        row(p, "Nombre de subcapítulo", name);
        row(p, "Fondo (backstages/)", bgRow);
        bind(t, () -> {
            t.data.put("name", name.getText().trim());
            Object b = bg.getSelectedItem();
            t.data.put("background", b == null ? "" : b.toString());
        });
        watch(name, bg);
        return p;
    }

    /** Rellena el desplegable de fondos sin que cuente como un cambio del usuario. */
    private void fillBackgrounds(JComboBox<String> cb, String select) {
        boolean was = loading; loading = true;
        try {
            cb.removeAllItems(); cb.addItem("");
            File[] fs = st.back.listFiles((d, n) -> n.matches("(?i).*\\.(png|jpg|jpeg|gif)"));
            if (fs != null) { Arrays.sort(fs); for (File f : fs) cb.addItem(f.getName()); }
            cb.setSelectedItem(select);
        } finally { loading = was; }
    }

    private JPanel levelForm(TN t) {
        Map<String, Object> lv = t.data, cond = Json.sub(lv, "unlock_conditions"), rw = Json.sub(lv, "completion_rewards");
        JPanel p = grid();
        JTextField id = new JTextField(Json.str(lv, "stage_id", ""), 24), name = new JTextField(Json.str(lv, "stage_name", ""), 24),
                ref = new JTextField(Json.str(lv, "bcu_ref", ""), 24), req = new JTextField(Json.str(cond, "required_stage_cleared", ""), 24);
        JSpinner energy = new JSpinner(new SpinnerNumberModel((int) Json.num(lv, "energy", 0), 0, 9999, 1)),
                rank = new JSpinner(new SpinnerNumberModel((int) Json.num(cond, "required_user_rank", 0), 0, 9999, 1));

        // referencia de BCU: texto + selector de pack/mapa/stage + estado en vivo
        JLabel refStatus = new JLabel(" ");
        Runnable checkRef = () -> {
            String why = PackLinker.check(ctx, ref.getText().trim());
            refStatus.setText(why == null ? "✔ Referencia válida" : why);
            refStatus.setForeground(why == null ? new Color(0x2E7D32) : new Color(0xAA0000));
        };
        ref.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { checkRef.run(); }
            public void removeUpdate(DocumentEvent e) { checkRef.run(); }
            public void changedUpdate(DocumentEvent e) { checkRef.run(); }
        });
        checkRef.run();
        BcuButton pick = new BcuButton("Elegir stage…");
        pick.addActionListener(e -> pickStage(ref));
        JPanel refRow = BcuTheme.panel(new BorderLayout(8, 0)); refRow.add(ref, BorderLayout.CENTER); refRow.add(pick, BorderLayout.EAST);
        JPanel refBox = BcuTheme.panel(new BorderLayout(0, 2)); refBox.add(refRow, BorderLayout.CENTER); refBox.add(refStatus, BorderLayout.SOUTH);

        JTable first = rewardTable(Json.jl(rw, "first_time_drops")), rep = rewardTable(Json.jl(rw, "repeatable_drops"));

        MapPanel mp = new MapPanel(ctx, t.catId, t.si);
        mp.sel = t.li;
        mp.onPlace = pt -> { lv.put("map_x", Math.round(pt[0] * 1000) / 1000.0); lv.put("map_y", Math.round(pt[1] * 1000) / 1000.0); touch(); };

        row(p, "stage_id", id); row(p, "stage_name", name);
        row(p, "Referencia en BCU (pack/mapa-stage)", refBox);
        row(p, "Costo de energía", energy);
        row(p, "unlock: required_stage_cleared", req);
        row(p, "unlock: required_user_rank", rank);
        row(p, "Premios (1ª victoria)", rewardPanel(first));
        row(p, "Premios (repetibles)", rewardPanel(rep));
        rowFill(p, "Posición en mapa (clic)", mp);

        bind(t, () -> {
            String oldId = Json.str(lv, "stage_id", ""), newId = id.getText().trim();
            if (!newId.isEmpty() && !newId.equals(oldId) && !st.allStageIds().contains(newId)) renameStage(oldId, newId);
            lv.put("stage_name", name.getText().trim()); lv.put("bcu_ref", ref.getText().trim());
            lv.put("energy", (long) intVal(energy));
            cond.put("required_stage_cleared", req.getText().trim()); cond.put("required_user_rank", (long) intVal(rank));
            rw.put("first_time_drops", readRewards(first)); rw.put("repeatable_drops", readRewards(rep));
        });
        watch(id, name, ref, req, energy, rank, first, rep);
        return p;
    }

    /** Cambia un stage_id y mantiene coherentes los desbloqueos y el progreso que lo mencionan. */
    private void renameStage(String oldId, String newId) {
        for (String c : st.cats.keySet())
            for (Map<String, Object> s : st.subs(c))
                for (Map<String, Object> l : st.levels(s)) {
                    if (Json.str(l, "stage_id", "").equals(oldId)) l.put("stage_id", newId);
                    Map<String, Object> cond = Json.sub(l, "unlock_conditions");
                    if (Json.str(cond, "required_stage_cleared", "").equals(oldId)) cond.put("required_stage_cleared", newId);
                    st.saveCat(c);
                }
        if (ctx.save.clearedStages.remove(oldId)) ctx.save.clearedStages.add(newId);
    }

    /** Elige pack → mapa → stage leyendo los packs de BCU y escribe la referencia pack/mapa-stage. */
    private void pickStage(JTextField ref) {
        ctx.rescanPacks();
        List<PackInfo> ps = new ArrayList<>();
        for (PackInfo p : ctx.packs()) if (p.readable && !p.maps.isEmpty()) ps.add(p);
        if (ps.isEmpty()) {
            JOptionPane.showMessageDialog(this, "No se encontraron packs legibles en workspace/ de BCU.\n"
                    + "(Los .pack.bcuzip cifrados no se pueden listar: escribe la referencia a mano.)");
            return;
        }
        JComboBox<PackInfo> pc = new JComboBox<>(ps.toArray(new PackInfo[0]));
        JComboBox<PackInfo.Map> mc = new JComboBox<>();
        JComboBox<PackInfo.Stage> sc = new JComboBox<>();
        pc.addActionListener(e -> {
            mc.removeAllItems();
            PackInfo p = (PackInfo) pc.getSelectedItem();
            if (p != null) for (PackInfo.Map m : p.maps) mc.addItem(m);
        });
        mc.addActionListener(e -> {
            sc.removeAllItems();
            PackInfo.Map m = (PackInfo.Map) mc.getSelectedItem();
            if (m != null) for (PackInfo.Stage s : m.stages) sc.addItem(s);
        });
        pc.setSelectedIndex(-1);
        String cur = ref.getText().trim();
        int slash = cur.indexOf('/');
        for (int i = 0; i < ps.size(); i++) if (slash > 0 && ps.get(i).id.equals(cur.substring(0, slash))) pc.setSelectedIndex(i);
        if (pc.getSelectedIndex() < 0) pc.setSelectedIndex(0);
        JPanel box = BcuTheme.panel(new GridLayout(0, 1, 0, 6));
        box.add(new JLabel("Pack")); box.add(pc); box.add(new JLabel("Mapa")); box.add(mc); box.add(new JLabel("Stage")); box.add(sc);
        if (JOptionPane.showConfirmDialog(this, box, "Elegir stage de BCU", JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return;
        PackInfo p = (PackInfo) pc.getSelectedItem(); PackInfo.Map m = (PackInfo.Map) mc.getSelectedItem(); PackInfo.Stage s = (PackInfo.Stage) sc.getSelectedItem();
        if (p != null && m != null && s != null) ref.setText(PackInfo.ref(p.id, m.index, s.index));   // el documento dispara el autoguardado
    }

    // ---- premios ----

    /** Tabla de premios: la primera columna es el desplegable (XP / Cat Food / …); el id se autocompleta para XP y Cat Food. */
    private static final class RewardModel extends DefaultTableModel {
        RewardModel() { super(new Object[]{"Premio", "reward_id", "amount", "probability_percentage"}, 0); }
        @Override public boolean isCellEditable(int r, int c) {
            return !(c == 1 && RewardKind.byLabel(String.valueOf(getValueAt(r, 0))).hasFixedId());
        }
    }

    private JTable rewardTable(List<Object> drops) {
        RewardModel m = new RewardModel();
        for (Object o : drops) {
            Map<String, Object> d = Json.map(o);
            String type = Json.str(d, "reward_type", "currency"), rid = Json.str(d, "reward_id", "");
            RewardKind k = RewardKind.of(type, rid);
            m.addRow(new Object[]{k.label, k.hasFixedId() ? k.fixedId : rid, (long) Json.num(d, "amount", 1), Json.num(d, "probability_percentage", 100)});
        }
        final boolean[] fixing = {false};
        m.addTableModelListener(e -> {          // al cambiar el tipo, XP/Cat Food ponen su id; el resto lo deja libre
            if (fixing[0] || e.getType() != TableModelEvent.UPDATE || e.getColumn() == 1) return;
            fixing[0] = true;
            try {
                for (int r = Math.max(0, e.getFirstRow()); r <= e.getLastRow() && r < m.getRowCount(); r++) {
                    RewardKind k = RewardKind.byLabel(String.valueOf(m.getValueAt(r, 0)));
                    String id = String.valueOf(m.getValueAt(r, 1));
                    if (k.hasFixedId() && !k.fixedId.equals(id)) m.setValueAt(k.fixedId, r, 1);
                    else if (!k.hasFixedId() && (id.equals("xp") || id.equals("cat_food"))) m.setValueAt("", r, 1);
                }
            } finally { fixing[0] = false; }
        });
        final JComboBox<String> matBox = new JComboBox<>(); matBox.setEditable(true);
        final DefaultCellEditor matEd = new DefaultCellEditor(matBox);
        JTable t = new JTable(m) {            // premio "Material de evolución": el reward_id se elige de la lista de materiales
            @Override public javax.swing.table.TableCellEditor getCellEditor(int row, int col) {
                if (col == 1 && RewardKind.byLabel(String.valueOf(getValueAt(row, 0))) == RewardKind.MATERIAL) {
                    matBox.removeAllItems();
                    for (String id : ctx.materials.ids()) matBox.addItem(id);
                    return matEd;
                }
                return super.getCellEditor(row, col);
            }
        };
        t.putClientProperty("terminateEditOnFocusLost", Boolean.TRUE);   // confirma la celda al salir → dispara el autoguardado
        t.getColumnModel().getColumn(0).setCellEditor(new DefaultCellEditor(new JComboBox<>(RewardKind.labels())));
        t.getColumnModel().getColumn(0).setPreferredWidth(140);
        t.setRowHeight(22);
        return t;
    }

    private JPanel rewardPanel(JTable t) {
        BcuButton plus = new BcuButton("+"), minus = new BcuButton("−");
        plus.setPreferredSize(new Dimension(50, 30)); minus.setPreferredSize(new Dimension(50, 30));
        plus.addActionListener(e -> ((DefaultTableModel) t.getModel()).addRow(new Object[]{RewardKind.XP.label, "xp", 100L, 100.0}));
        minus.addActionListener(e -> { if (t.getSelectedRow() >= 0) ((DefaultTableModel) t.getModel()).removeRow(t.getSelectedRow()); });
        JScrollPane sp = new JScrollPane(t); sp.setPreferredSize(new Dimension(460, 100));
        JPanel b = BcuTheme.panel(new GridLayout(0, 1, 0, 4)); b.add(plus); b.add(minus);
        JPanel p = BcuTheme.panel(new BorderLayout(6, 0)); p.add(sp, BorderLayout.CENTER); p.add(b, BorderLayout.EAST);
        return p;
    }

    private List<Object> readRewards(JTable t) {
        if (t.isEditing()) t.getCellEditor().stopCellEditing();
        List<Object> out = new ArrayList<>();
        for (int r = 0; r < t.getRowCount(); r++) {
            RewardKind k = RewardKind.byLabel(String.valueOf(t.getValueAt(r, 0)));
            double amount = 1, prob = 100;
            try { amount = Double.parseDouble(String.valueOf(t.getValueAt(r, 2))); } catch (Exception ignored) { }
            try { prob = Double.parseDouble(String.valueOf(t.getValueAt(r, 3))); } catch (Exception ignored) { }
            String rid = k.hasFixedId() ? k.fixedId : String.valueOf(t.getValueAt(r, 1)).trim();
            out.add(Json.mk("reward_type", k.type, "reward_id", rid,
                    "amount", (long) amount, "probability_percentage", prob == Math.floor(prob) ? (Object) (long) prob : (Object) prob));
        }
        return out;
    }
}
