package companion.ui;

import companion.core.AppContext;
import java.awt.*;
import javax.swing.*;

/** Modo Prueba: imita el progreso del juego (gacha, gatos, equipo, stages). */
public class TestPanel extends JPanel {
    public TestPanel(AppContext ctx) {
        super(new BorderLayout()); setBackground(Color.WHITE);
        CardLayout cl = new CardLayout();
        JPanel center = BcuTheme.panel(cl);
        String[][] views = {{"Campaign", "campaign"}, {"Gacha", "gacha"}, {"Shop", "shop"}, {"Storage", "storage"}, {"Cats", "cats"}, {"Lineup", "lineup"}, {"Progress", "progress"}};
        center.add(new CampaignPanel(ctx), "campaign");
        center.add(new GachaPanel(ctx), "gacha");
        center.add(new ShopPanel(ctx), "shop");
        center.add(new StoragePanel(ctx), "storage");
        center.add(new CatsPanel(ctx), "cats");
        center.add(new LineupPanel(ctx), "lineup");
        center.add(new ProgressPanel(ctx), "progress");

        JPanel menu = BcuTheme.panel(new GridLayout(0, 1, 0, 15));
        menu.setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));
        for (String[] v : views) { BcuButton b = new BcuButton(v[0]); b.addActionListener(e -> cl.show(center, v[1])); menu.add(b); }
        JPanel west = BcuTheme.panel(new BorderLayout()); west.add(menu, BorderLayout.NORTH);
        add(west, BorderLayout.WEST); add(center, BorderLayout.CENTER);
    }
}
