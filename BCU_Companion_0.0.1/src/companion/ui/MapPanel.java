package companion.ui;

import companion.core.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.image.BufferedImage;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import javax.swing.JPanel;

/** Mapa de un subcapítulo: fondo, ruta punteada y nodos de nivel (verde = completado, dorado = libre, gris = bloqueado). */
public class MapPanel extends JPanel {
    private final AppContext ctx;
    private final String catId;
    private final int si;
    public int sel = 0;
    public Runnable onSelect;
    public Consumer<double[]> onPlace;    // si no es null, el clic coloca el nivel (Editor)

    public MapPanel(AppContext ctx, String catId, int si) {
        this.ctx = ctx; this.catId = catId; this.si = si;
        setPreferredSize(new Dimension(520, 300));
        addMouseListener(new MouseAdapter() {
            @Override public void mousePressed(MouseEvent e) {
                if (onPlace != null) { onPlace.accept(new double[]{(double) e.getX() / getWidth(), (double) e.getY() / getHeight()}); repaint(); return; }
                List<Map<String, Object>> lv = levels();
                int best = -1; double bd = 28;
                for (int i = 0; i < lv.size(); i++) {
                    double[] p = pos(lv.get(i), i, lv.size());
                    double d = Math.hypot(p[0] * getWidth() - e.getX(), p[1] * getHeight() - e.getY());
                    if (d < bd) { bd = d; best = i; }
                }
                if (best >= 0) { sel = best; if (onSelect != null) onSelect.run(); repaint(); }
            }
        });
    }

    private Map<String, Object> sub() { return ctx.store.subs(catId).get(si); }
    private List<Map<String, Object>> levels() { return ctx.store.levels(sub()); }

    double[] pos(Map<String, Object> lv, int i, int n) {
        return new double[]{Json.num(lv, "map_x", (i + 1.0) / (n + 1)), Json.num(lv, "map_y", 0.5)};
    }

    @Override protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0;
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        int w = getWidth(), h = getHeight();
        BufferedImage bg = ctx.store.bg(Json.str(sub(), "background", ""));
        if (bg != null) g.drawImage(bg, 0, 0, w, h, null);
        else { g.setPaint(new GradientPaint(0, 0, new Color(236, 222, 186), 0, h, new Color(205, 185, 140))); g.fillRect(0, 0, w, h); }
        List<Map<String, Object>> lv = levels();
        g.setStroke(new BasicStroke(3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 8f, new float[]{8f}, 0f));
        g.setColor(new Color(90, 55, 25, 170));
        for (int i = 1; i < lv.size(); i++) {
            double[] a = pos(lv.get(i - 1), i - 1, lv.size()), b = pos(lv.get(i), i, lv.size());
            g.drawLine((int) (a[0] * w), (int) (a[1] * h), (int) (b[0] * w), (int) (b[1] * h));
        }
        g.setStroke(new BasicStroke(1f));
        for (int i = 0; i < lv.size(); i++) {
            double[] p = pos(lv.get(i), i, lv.size());
            int x = (int) (p[0] * w), y = (int) (p[1] * h);
            boolean done = CampaignService.cleared(ctx.save, Json.str(lv.get(i), "stage_id", ""));
            boolean locked = CampaignService.lockedReason(ctx.store, ctx.save, catId, si, i) != null;
            g.setColor(done ? new Color(60, 170, 70) : locked ? new Color(130, 130, 130) : new Color(0xE8B923));
            g.fillOval(x - 13, y - 13, 26, 26);
            g.setColor(Color.BLACK); g.drawOval(x - 13, y - 13, 26, 26);
            if (i == sel) {
                g.setColor(Color.WHITE); g.fillOval(x - 12, y - 12, 24, 24);
                g.setColor(Color.BLACK); g.drawOval(x - 12, y - 12, 24, 24); g.fillOval(x - 3, y - 3, 6, 6);
            }
            g.setColor(Color.BLACK);
            String n = String.valueOf(i + 1);
            g.drawString(n, x - g.getFontMetrics().stringWidth(n) / 2, y - 18);
        }
    }
}
