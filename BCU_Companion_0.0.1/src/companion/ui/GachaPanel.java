package companion.ui;

import companion.core.*;
import companion.model.*;
import java.awt.*;
import java.util.List;
import java.util.Random;
import javax.swing.*;

/** Tirada multi del banner seleccionado. */
class GachaPanel extends JPanel {
    private final AppContext ctx;
    private final JComboBox<String> banners = new JComboBox<>();
    private final JLabel info = new JLabel();
    private final DefaultListModel<String[]> outModel = new DefaultListModel<>();   // {key, texto}
    private final JList<String[]> out = new JList<>(outModel);
    private final Random rnd = new Random();

    GachaPanel(AppContext ctx) {
        super(new BorderLayout(0, 12)); this.ctx = ctx; setBackground(Color.WHITE);
        setBorder(BorderFactory.createEmptyBorder(20, 10, 20, 20));
        BcuButton roll = new BcuButton("Rare capsule (multi)");
        roll.setPreferredSize(new Dimension(200, 40));
        roll.addActionListener(e -> roll());
        banners.addActionListener(e -> updateInfo());
        JPanel top = BcuTheme.panel(new FlowLayout(FlowLayout.LEFT, 15, 0));
        top.add(banners); top.add(roll); top.add(info);
        out.setFixedCellHeight(54);
        out.setCellRenderer(new DefaultListCellRenderer() {
            @Override public Component getListCellRendererComponent(JList<?> l, Object v, int i, boolean sel, boolean foc) {
                String[] row = (String[]) v;
                JLabel lb = (JLabel) super.getListCellRendererComponent(l, row[1], i, sel, foc);
                lb.setIcon(row[0] == null ? null : ctx.icons.icon(row[0], 0, 64, 50));
                lb.setIconTextGap(10);
                return lb;
            }
        });
        add(top, BorderLayout.NORTH); add(new JScrollPane(out), BorderLayout.CENTER);
        ctx.onChange(this::fill);
        fill();
    }

    private void fill() {
        int sel = Math.max(0, banners.getSelectedIndex());
        banners.removeAllItems();
        for (Banner b : ctx.banners) banners.addItem(b.name);
        if (sel < banners.getItemCount()) banners.setSelectedIndex(sel);
        updateInfo();
    }

    private Banner current() { int i = banners.getSelectedIndex(); return i < 0 ? null : ctx.banners.get(i); }

    private void updateInfo() {
        Banner b = current();
        info.setText(b == null ? "" : "Coste: " + b.cost + " Cat Food  |  Tienes: " + ctx.save.catFood);
    }

    private void roll() {
        Banner b = current(); if (b == null) return;
        List<GachaService.Pull> res = GachaService.multi(ctx.save, b, rnd);
        outModel.clear();
        if (res == null) { outModel.addElement(new String[]{null, b.pool.isEmpty() ? "El banner no tiene gatos." : "Cat Food insuficiente (" + b.cost + ")."}); return; }
        for (GachaService.Pull p : res)
            outModel.addElement(new String[]{p.ref.key(), ctx.catalog.info(p.ref.key()).name + "  (" + p.ref.key() + ")" + (p.isNew ? "  ¡NUEVO!" : "  +" + b.dupXp + " XP")});
        ctx.changed();
    }
}
