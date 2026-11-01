package companion.ui;

import java.awt.*;
import javax.swing.*;

/** Estética BCU: fondo blanco, Arial, botones con degradado azul-blanco y borde gris-azulado. */
public final class BcuTheme {
    private BcuTheme() {}

    public static final Color TOP = new Color(0xDCE7F4), MID = Color.WHITE, BOTTOM = new Color(0xB8CCE3);
    public static final Color BORDER = new Color(0x7F94AB), TEXT = new Color(0x222222);
    public static final Color DIS_BG = new Color(0xEFEFEF), DIS_BORDER = new Color(0xAAAAAA), DIS_TEXT = new Color(0x888888);
    public static final Font FONT = new Font("Arial", Font.PLAIN, 14);

    public static void install() {
        for (Object k : UIManager.getLookAndFeelDefaults().keySet().toArray())
            if (k.toString().endsWith(".font")) UIManager.put(k, FONT);
        UIManager.put("Panel.background", Color.WHITE);
        UIManager.put("TableHeader.background", TOP);
        UIManager.put("Table.gridColor", new Color(0xD0D8E2));
    }

    public static JPanel panel(LayoutManager l) { JPanel p = new JPanel(l); p.setBackground(Color.WHITE); return p; }
}
