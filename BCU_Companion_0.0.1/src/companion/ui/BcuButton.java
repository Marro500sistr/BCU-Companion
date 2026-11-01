package companion.ui;

import java.awt.*;
import javax.swing.*;

/** Botón con el degradado característico de BCU. Deshabilitado = gris (como "Current"). */
public class BcuButton extends JButton {
    public BcuButton(String text) {
        super(text);
        setContentAreaFilled(false); setBorderPainted(false); setFocusPainted(false);
        setFont(BcuTheme.FONT); setPreferredSize(new Dimension(165, 40));
    }

    @Override protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        int w = getWidth(), h = getHeight();
        if (isEnabled()) {
            Color t = BcuTheme.TOP, b = BcuTheme.BOTTOM;
            if (getModel().isPressed()) { t = t.darker(); b = b.darker(); }
            g2.setPaint(new LinearGradientPaint(0, 0, 0, h, new float[]{0f, .45f, 1f}, new Color[]{t, BcuTheme.MID, b}));
        } else g2.setColor(BcuTheme.DIS_BG);
        g2.fillRect(0, 0, w - 1, h - 1);
        g2.setColor(isEnabled() ? BcuTheme.BORDER : BcuTheme.DIS_BORDER);
        g2.drawRect(0, 0, w - 1, h - 1);
        g2.setColor(isEnabled() ? BcuTheme.TEXT : BcuTheme.DIS_TEXT);
        FontMetrics fm = g2.getFontMetrics();
        Icon ic = getIcon();
        if (ic != null) {                                   // icono arriba, texto abajo
            ic.paintIcon(this, g2, (w - ic.getIconWidth()) / 2, 4);
            g2.drawString(getText(), Math.max(2, (w - fm.stringWidth(getText())) / 2), h - 7);
        } else g2.drawString(getText(), (w - fm.stringWidth(getText())) / 2, (h + fm.getAscent() - fm.getDescent()) / 2);
        g2.dispose();
    }
}
