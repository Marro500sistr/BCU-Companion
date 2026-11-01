package companion.ui;

import companion.core.*;
import java.awt.*;
import java.io.File;
import java.util.List;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;

/**
 * Backups = datos del programa (campañas, niveles, banners, catálogo). El progreso del jugador va en Saves.
 * Todo es manual: crear, restaurar, borrar uno o varios, borrar todos y abrir la carpeta.
 */
final class BackupsDialog extends JDialog {
    private final AppContext ctx;
    private final DefaultTableModel model = new DefaultTableModel(new Object[]{"Fecha", "Motivo", "Contenido", "Peso"}, 0) {
        @Override public boolean isCellEditable(int r, int c) { return false; }
    };
    private final JTable table = new JTable(model);
    private final JLabel info = new JLabel(" "), total = new JLabel(" ");
    private List<BackupService.Info> items;

    BackupsDialog(Window owner, AppContext ctx) {
        super(owner, "Backups", ModalityType.APPLICATION_MODAL);
        this.ctx = ctx;
        ctx.saveNow();                                           // lo último del Editor ya está en disco antes de copiar
        JPanel root = BcuTheme.panel(new BorderLayout(0, 12));
        root.setBorder(BorderFactory.createEmptyBorder(15, 15, 15, 15));
        table.setRowHeight(26);
        table.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);   // varios a la vez para poder borrarlos
        BcuButton now = new BcuButton("Backup now"), res = new BcuButton("Restore..."), del = new BcuButton("Delete"),
                delAll = new BcuButton("Delete all"), open = new BcuButton("Open folder"), close = new BcuButton("Close");
        for (BcuButton b : new BcuButton[]{now, res, del, delAll, open, close}) b.setPreferredSize(new Dimension(115, 38));
        now.addActionListener(e -> create());
        res.addActionListener(e -> restore());
        del.addActionListener(e -> delete());
        delAll.addActionListener(e -> deleteAll());
        open.addActionListener(e -> { try { ctx.backup.dir().mkdirs(); Desktop.getDesktop().open(ctx.backup.dir()); } catch (Exception ex) { info.setText(ctx.backup.dir().getAbsolutePath()); } });
        close.addActionListener(e -> dispose());
        JPanel btns = BcuTheme.panel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        btns.add(now); btns.add(res); btns.add(del); btns.add(delAll); btns.add(open); btns.add(close);
        JPanel south = BcuTheme.panel(new BorderLayout(0, 6));
        JPanel lines = BcuTheme.panel(new GridLayout(2, 1));
        lines.add(total); lines.add(info);
        south.add(btns, BorderLayout.NORTH); south.add(lines, BorderLayout.SOUTH);
        root.add(new JLabel("<html><body style='width:780px'>Aquí se guardan los datos del programa: campañas, mapas, niveles, banners y catálogo (gatos, tienda y evoluciones). "
                + "El progreso del jugador va en <b>Saves</b>. Los backups solo se crean cuando tú lo pides y nunca se borran solos.</body></html>"), BorderLayout.NORTH);
        root.add(new JScrollPane(table), BorderLayout.CENTER);
        root.add(south, BorderLayout.SOUTH);
        setContentPane(root);
        refresh();
        int[] w = {140, 130, 450, 80};
        for (int i = 0; i < w.length; i++) table.getColumnModel().getColumn(i).setPreferredWidth(w[i]);
        setSize(860, 460);
        setLocationRelativeTo(owner);
    }

    private void refresh() {
        items = ctx.backup.list();
        model.setRowCount(0);
        for (BackupService.Info i : items) model.addRow(new Object[]{i.when, i.reason, i.summary, size(i.size)});
        total.setText(items.size() + " backups — " + size(ctx.backup.totalSize()) + " en total");
    }

    private static String size(long b) {
        if (b < 1024) return b + " B";
        if (b < 1024 * 1024) return String.format("%.1f KB", b / 1024.0);
        return String.format("%.1f MB", b / 1048576.0);
    }

    private void create() {
        File f = ctx.backup.create("manual");
        info.setText(f == null ? "Ya existe un backup idéntico a lo actual." : "Backup creado: " + f.getName());
        refresh();
    }

    private void restore() {
        int[] rows = table.getSelectedRows();
        if (rows.length != 1) { info.setText("Elige un solo backup de la lista para restaurar."); return; }
        BackupService.Info it = items.get(rows[0]);
        Object[] opts = {"Backup actual y restaurar", "Restaurar", "Cancelar"};
        int c = JOptionPane.showOptionDialog(this, "Restaurar el backup del " + it.when + " (" + it.reason + "):\n" + it.summary
                + "\n\nSustituye las campañas, niveles, banners y catálogo actuales. Tus Saves no se pisan\n(si el backup trae un save borrado, solo se recupera ese).\n"
                + "\"Backup actual y restaurar\" guarda antes una copia de lo actual para poder volver atrás.\n"
                + "El Companion se cerrará; ábrelo de nuevo.",
                "Restaurar", JOptionPane.DEFAULT_OPTION, JOptionPane.WARNING_MESSAGE, null, opts, opts[0]);
        if (c < 0 || c > 1) return;
        try {
            if (c == 0) ctx.backup.create("antes-de-restaurar");
            ctx.backup.restore(it.file);
        } catch (Exception ex) { ex.printStackTrace(); JOptionPane.showMessageDialog(this, "No se pudo restaurar: " + ex.getMessage()); return; }
        JOptionPane.showMessageDialog(this, "Restaurado. El Companion se cierra ahora; ábrelo de nuevo para ver los datos.");
        Runtime.getRuntime().halt(0);        // sin guardar de nuevo: los editores abiertos aún tienen los datos viejos en memoria
    }

    private void delete() {
        int[] rows = table.getSelectedRows();
        if (rows.length == 0) { info.setText("Elige uno o varios backups de la lista."); return; }
        long bytes = 0;
        for (int r : rows) bytes += items.get(r).size;
        if (JOptionPane.showConfirmDialog(this, "¿Borrar " + rows.length + " backup(s) (" + size(bytes) + ")? No se puede deshacer.",
                "Borrar backups", JOptionPane.OK_CANCEL_OPTION, JOptionPane.WARNING_MESSAGE) != JOptionPane.OK_OPTION) return;
        int n = 0;
        for (int r : rows) if (ctx.backup.delete(items.get(r).file)) n++;
        refresh();
        info.setText("Borrados " + n + " backup(s).");
    }

    private void deleteAll() {
        if (items.isEmpty()) { info.setText("No hay backups."); return; }
        if (JOptionPane.showConfirmDialog(this, "¿Borrar TODOS los backups (" + items.size() + ", " + size(ctx.backup.totalSize()) + ")? No se puede deshacer.\n"
                + "Tus Saves y los datos actuales del Editor no se tocan.",
                "Borrar todos los backups", JOptionPane.OK_CANCEL_OPTION, JOptionPane.WARNING_MESSAGE) != JOptionPane.OK_OPTION) return;
        int n = ctx.backup.deleteAll();
        refresh();
        info.setText("Borrados " + n + " backup(s).");
    }
}
