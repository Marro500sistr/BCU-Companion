package companion.ui;

import companion.core.AppContext;
import java.awt.*;
import javax.swing.*;

/** Modo Editor: campañas, banners y gatos (nivel, evoluciones, inicial, tienda). */
public class EditorPanel extends JPanel {
    public EditorPanel(AppContext ctx) {
        super(new BorderLayout()); setBackground(Color.WHITE);
        CardLayout cl = new CardLayout();
        JPanel center = BcuTheme.panel(cl);
        center.add(new BannerEditorPanel(ctx), "banners");
        center.add(new CatEditorPanel(ctx), "cats");
        center.add(new CampaignEditorPanel(ctx), "campaigns");
        center.add(new MaterialEditorPanel(ctx), "materials");

        JPanel menu = BcuTheme.panel(new GridLayout(0, 1, 0, 15));
        menu.setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));
        BcuButton b1 = new BcuButton("Banners"), b2 = new BcuButton("Cats / Shop"), b3 = new BcuButton("Campaigns"), b4 = new BcuButton("Materials");
        b1.addActionListener(e -> cl.show(center, "banners")); b2.addActionListener(e -> cl.show(center, "cats"));
        b3.addActionListener(e -> cl.show(center, "campaigns")); b4.addActionListener(e -> cl.show(center, "materials"));
        menu.add(b3); menu.add(b1); menu.add(b2); menu.add(b4);
        JPanel west = BcuTheme.panel(new BorderLayout()); west.add(menu, BorderLayout.NORTH);
        add(west, BorderLayout.WEST); add(center, BorderLayout.CENTER);
    }
}
