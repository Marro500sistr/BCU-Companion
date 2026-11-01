package companion.ui;

import companion.core.AppContext;
import companion.model.*;
import java.awt.*;
import javax.swing.*;

/** 10 ranuras (2×5). Clic en una ranura ocupada = desequipar. */
class LineupPanel extends JPanel {
    private final AppContext ctx;
    private final BcuButton[] slots = new BcuButton[PlayerSave.SLOTS];

    LineupPanel(AppContext ctx) {
        super(new GridLayout(2, 5, 20, 20)); this.ctx = ctx; setBackground(Color.WHITE);
        setBorder(BorderFactory.createEmptyBorder(40, 20, 40, 20));
        for (int i = 0; i < slots.length; i++) {
            final int n = i;
            slots[i] = new BcuButton("");
            slots[i].setPreferredSize(new Dimension(150, 110));
            slots[i].addActionListener(e -> { companion.core.LineupService.unequip(ctx.save, n); ctx.changed(); });
            add(slots[i]);
        }
        ctx.onChange(this::refresh);
        refresh();
    }

    private void refresh() {
        for (int i = 0; i < slots.length; i++) {
            String k = ctx.save.lineup[i];
            if (k == null) { slots[i].setIcon(null); slots[i].setText("(vacío)"); continue; }
            CatState c = ctx.save.cats.get(k);
            slots[i].setIcon(ctx.icons.icon(k, c.form, 64, 50));
            slots[i].setText(ctx.catalog.info(k).name + " Lv" + c.level);
        }
    }
}
