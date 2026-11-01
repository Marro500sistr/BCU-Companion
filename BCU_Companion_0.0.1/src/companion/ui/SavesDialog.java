package companion.ui;

import companion.core.*;
import java.awt.*;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import javax.swing.*;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;

/** Ventana de saves = PROGRESO DEL JUGADOR: varias ranuras (cargar, nueva, duplicar, renombrar, borrar). Los backups de las campañas están en la ventana Backups. */
final class SavesDialog extends JDialog {
    private final AppContext ctx;
    private final DefaultTableModel model = new DefaultTableModel(
            new Object[]{"Save", "Jugador", "Rango", "Gatos", "XP", "Cat Food", "Stages", "Guardado"}, 0) {
        @Override public boolean isCellEditable(int r, int c) { return false; }
    };
    private final JTable table = new JTable(model);
    private final JLabel info = new JLabel(" ");
    private final SimpleDateFormat fmt = new SimpleDateFormat("dd/MM/yyyy HH:mm");

    SavesDialog(Frame owner, AppContext ctx) {
        super(owner, "Saves", true);
        this.ctx = ctx;
        ctx.saveNow();                                           // lo que se ve en la lista es lo último guardado
        JPanel root = BcuTheme.panel(new BorderLayout(0, 12));
        root.setBorder(BorderFactory.createEmptyBorder(15, 15, 15, 15));

        table.setRowHeight(26);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setDefaultRenderer(Object.class, new DefaultTableCellRenderer() {
            @Override public Component getTableCellRendererComponent(JTable t, Object v, boolean sel, boolean foc, int row, int col) {
                Component c = super.getTableCellRendererComponent(t, v, sel, foc, row, col);
                boolean act = String.valueOf(model.getValueAt(row, 0)).startsWith("▶ ");
                c.setFont(BcuTheme.FONT.deriveFont(act ? Font.BOLD : Font.PLAIN));
                return c;
            }
        });
        table.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override public void mouseClicked(java.awt.event.MouseEvent e) { if (e.getClickCount() == 2) load(); }
        });

        BcuButton load = new BcuButton("Load"), neu = new BcuButton("New"), dup = new BcuButton("Duplicate"),
                ren = new BcuButton("Rename"), del = new BcuButton("Delete"), close = new BcuButton("Close");
        for (BcuButton b : new BcuButton[]{load, neu, dup, ren, del, close}) b.setPreferredSize(new Dimension(115, 38));
        load.addActionListener(e -> load());
        neu.addActionListener(e -> create());
        dup.addActionListener(e -> duplicate());
        ren.addActionListener(e -> rename());
        del.addActionListener(e -> delete());
        close.addActionListener(e -> dispose());
        JPanel btns = BcuTheme.panel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        btns.add(load); btns.add(neu); btns.add(dup); btns.add(ren); btns.add(del); btns.add(close);

        JPanel south = BcuTheme.panel(new BorderLayout(0, 6));
        south.add(btns, BorderLayout.NORTH); south.add(info, BorderLayout.SOUTH);
        root.add(new JLabel("<html><body style='width:820px'>Aquí está el progreso del jugador: cada save guarda gatos, XP, Cat Food, equipo, stages y energía. "
                + "Las campañas, niveles, banners y catálogo del Editor se respaldan aparte, en el botón Backups.</body></html>"), BorderLayout.NORTH);
        root.add(new JScrollPane(table), BorderLayout.CENTER);
        root.add(south, BorderLayout.SOUTH);
        setContentPane(root);
        refresh(ctx.slot());
        setSize(900, 420);
        setLocationRelativeTo(owner);
    }

    private void refresh(String select) {
        model.setRowCount(0);
        String act = ctx.slot();
        int sel = -1;
        List<SaveRepository.SlotInfo> l = ctx.repo.slotInfos();
        for (int i = 0; i < l.size(); i++) {
            SaveRepository.SlotInfo s = l.get(i);
            boolean a = s.name.equalsIgnoreCase(act);
            model.addRow(new Object[]{(a ? "▶ " : "") + s.name, s.player, s.rank, s.cats, s.xp, s.catFood, s.cleared, fmt.format(new Date(s.modified))});
            if (select != null && s.name.equalsIgnoreCase(select)) sel = i;
        }
        if (sel >= 0) table.setRowSelectionInterval(sel, sel);
        int[] w = {200, 150, 60, 60, 80, 80, 60, 140};
        for (int i = 0; i < w.length; i++) table.getColumnModel().getColumn(i).setPreferredWidth(w[i]);
    }

    /** Nombre real de la ranura seleccionada (sin la marca ▶) o null. */
    private String selected() {
        int r = table.getSelectedRow();
        if (r < 0) { info.setText("Elige un save de la lista."); return null; }
        return String.valueOf(model.getValueAt(r, 0)).replaceFirst("^▶ ", "");
    }

    private void load() {
        String n = selected(); if (n == null) return;
        if (n.equalsIgnoreCase(ctx.slot())) { info.setText("«" + n + "» ya es el save activo."); return; }
        ctx.useSlot(n);
        refresh(n);
        info.setText("Cargado «" + n + "».");
    }

    private void create() {
        String n = JOptionPane.showInputDialog(this, "Nombre del save nuevo (empieza con los gatos iniciales del Editor):", "Save " + (ctx.repo.slotNames().size() + 1));
        if (n == null || n.trim().isEmpty()) return;
        String real = ctx.createSlot(n);
        refresh(real);
        info.setText("Creado y cargado «" + real + "».");
    }

    private void duplicate() {
        String n = selected(); if (n == null) return;
        String copy = ctx.duplicateSlot(n, n + " (copia)");
        refresh(copy == null ? n : copy);
        info.setText(copy == null ? "No se pudo duplicar." : "Copia creada: «" + copy + "».");
    }

    private void rename() {
        String n = selected(); if (n == null) return;
        String to = JOptionPane.showInputDialog(this, "Nuevo nombre para «" + n + "»:", n);
        if (to == null || to.trim().isEmpty() || SaveRepository.clean(to).equals(n)) return;
        if (ctx.repo.exists(to) && !SaveRepository.clean(to).equalsIgnoreCase(n)) { info.setText("Ya existe un save llamado «" + SaveRepository.clean(to) + "»."); return; }
        boolean ok = ctx.renameSlot(n, to);
        refresh(ok ? SaveRepository.clean(to) : n);
        info.setText(ok ? "Renombrado a «" + SaveRepository.clean(to) + "»." : "No se pudo renombrar.");
    }

    private void delete() {
        String n = selected(); if (n == null) return;
        boolean act = n.equalsIgnoreCase(ctx.slot());
        Object[] opts = {"Backup y borrar", "Borrar", "Cancelar"};
        int r = JOptionPane.showOptionDialog(this, "¿Borrar el save «" + n + "»?"
                + (act ? "\nEs el save activo: se cargará otro (o se creará uno nuevo si no queda ninguno)." : "")
                + "\n\n\"Backup y borrar\" guarda antes una copia de este save (y de las campañas) en Backups; si no, no se puede deshacer.",
                "Borrar save", JOptionPane.DEFAULT_OPTION, JOptionPane.WARNING_MESSAGE, null, opts, opts[0]);
        if (r < 0 || r > 1) return;
        if (r == 0) {
            ctx.saveNow();
            if (ctx.backup.create("antes-de-borrar-save", ctx.repo.slotFile(n)) == null
                    && JOptionPane.showConfirmDialog(this, "No se creó el backup (ya existe uno idéntico o hubo un error).\n¿Borrar el save igualmente?",
                    "Borrar save", JOptionPane.OK_CANCEL_OPTION, JOptionPane.WARNING_MESSAGE) != JOptionPane.OK_OPTION) return;
        }
        ctx.deleteSlot(n);
        refresh(ctx.slot());
        info.setText("Borrado «" + n + "».");
    }
}
