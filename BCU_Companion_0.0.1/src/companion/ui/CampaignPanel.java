package companion.ui;

import companion.core.*;
import companion.core.compat.CompatException;
import java.awt.*;
import java.util.*;
import java.util.List;
import javax.swing.*;

/** Jugar: campaña → categoría → subcapítulo → mapa de niveles → Attack! (gasta energía, da recompensas). */
class CampaignPanel extends JPanel {
    private final AppContext ctx;
    private final JComboBox<String> campCb = new JComboBox<>(), catCb = new JComboBox<>(), subCb = new JComboBox<>();
    private final JPanel mapHolder = BcuTheme.panel(new BorderLayout());
    private final JLabel info = new JLabel(" ");
    private final BcuButton attack = new BcuButton("Attack!");
    private final List<String> catIds = new ArrayList<>();
    private MapPanel map;
    private boolean filling;

    CampaignPanel(AppContext ctx) {
        super(new BorderLayout(0, 10)); this.ctx = ctx; setBackground(Color.WHITE);
        setBorder(BorderFactory.createEmptyBorder(15, 10, 15, 15));
        JPanel top = BcuTheme.panel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        top.add(new JLabel("Campaña")); top.add(campCb); top.add(new JLabel("Categoría")); top.add(catCb);
        top.add(new JLabel("Subcapítulo")); top.add(subCb);
        campCb.addActionListener(e -> { if (!filling) fillCats(); });
        catCb.addActionListener(e -> { if (!filling) fillSubs(); });
        subCb.addActionListener(e -> { if (!filling) showMap(); });
        attack.addActionListener(e -> attack());
        JPanel bottom = BcuTheme.panel(new BorderLayout(15, 0));
        bottom.add(info, BorderLayout.CENTER); bottom.add(attack, BorderLayout.EAST);
        add(top, BorderLayout.NORTH); add(mapHolder, BorderLayout.CENTER); add(bottom, BorderLayout.SOUTH);
        ctx.onChange(this::refresh);
        fillCampaigns();
    }

    /** Tras un cambio: repinta y actualiza textos sin perder la selección. */
    private void refresh() {
        List<Map<String, Object>> camps = ctx.store.campaignList();
        boolean namesChanged = campCb.getItemCount() != camps.size();
        for (int i = 0; !namesChanged && i < camps.size(); i++)
            if (!Json.str(camps.get(i), "name", "Campaña").equals(campCb.getItemAt(i))) namesChanged = true;
        if (namesChanged) { fillCampaigns(); return; }
        if (!currentCatIds().equals(catIds)) { fillCats(); return; }   // se añadieron/quitaron categorías de la campaña
        if (map != null) map.repaint(); updateSubLabels(); refreshInfo();
    }

    private void fillCampaigns() {
        filling = true;
        int keep = Math.max(0, campCb.getSelectedIndex());
        campCb.removeAllItems();
        for (Map<String, Object> c : ctx.store.campaignList()) campCb.addItem(Json.str(c, "name", "Campaña"));
        if (keep < campCb.getItemCount()) campCb.setSelectedIndex(keep);
        filling = false;
        fillCats();
    }

    /** Ids de categoría que debería mostrar la campaña seleccionada ahora mismo. */
    private List<String> currentCatIds() {
        List<String> l = new ArrayList<>();
        int ci = campCb.getSelectedIndex();
        List<Map<String, Object>> camps = ctx.store.campaignList();
        if (ci >= 0 && ci < camps.size())
            for (Object id : Json.list(camps.get(ci).get("categories")))
                if (ctx.store.cats.containsKey(String.valueOf(id))) l.add(String.valueOf(id));
        return l;
    }

    private void fillCats() {
        filling = true;
        String keepCat = catId();
        catCb.removeAllItems(); catIds.clear();
        int ci = campCb.getSelectedIndex();
        List<Map<String, Object>> camps = ctx.store.campaignList();
        if (ci >= 0 && ci < camps.size())
            for (Object id : Json.list(camps.get(ci).get("categories")))
                if (ctx.store.cats.containsKey(String.valueOf(id))) {
                    catIds.add(String.valueOf(id));
                    catCb.addItem(Json.str(ctx.store.cats.get(String.valueOf(id)), "name", String.valueOf(id)));
                }
        int ki = keepCat == null ? -1 : catIds.indexOf(keepCat);
        if (ki >= 0) catCb.setSelectedIndex(ki); else if (catCb.getItemCount() > 0) catCb.setSelectedIndex(0);
        filling = false;
        fillSubs();
    }

    private String catId() { int i = catCb.getSelectedIndex(); return i < 0 || i >= catIds.size() ? null : catIds.get(i); }

    private void fillSubs() {
        filling = true;
        subCb.removeAllItems();
        String cat = catId();
        if (cat != null) for (int i = 0; i < ctx.store.subs(cat).size(); i++) subCb.addItem(subLabel(cat, i));
        filling = false;
        showMap();
    }

    private String subLabel(String cat, int i) {
        Map<String, Object> s = ctx.store.subs(cat).get(i);
        String tag = !CampaignService.subUnlocked(ctx.store, ctx.save, cat, i) ? "[bloqueado] " : CampaignService.subDone(ctx.store, ctx.save, s) ? "[completo] " : "";
        return tag + Json.str(s, "name", "?") + " (" + CampaignService.clearedCount(ctx.store, ctx.save, s) + "/" + ctx.store.levels(s).size() + ")";
    }

    private void updateSubLabels() {
        String cat = catId(); if (cat == null) return;
        filling = true;
        int sel = subCb.getSelectedIndex();
        subCb.removeAllItems();
        for (int i = 0; i < ctx.store.subs(cat).size(); i++) subCb.addItem(subLabel(cat, i));
        if (sel >= 0 && sel < subCb.getItemCount()) subCb.setSelectedIndex(sel);
        filling = false;
    }

    private void showMap() {
        mapHolder.removeAll(); map = null;
        String cat = catId(); int si = subCb.getSelectedIndex();
        if (cat == null || si < 0) {
            mapHolder.add(new JLabel("Esta campaña no tiene categorías. Agrégalas desde el Editor.", SwingConstants.CENTER));
        } else if (ctx.store.levels(ctx.store.subs(cat).get(si)).isEmpty()) {
            mapHolder.add(new JLabel("Este subcapítulo no tiene niveles.", SwingConstants.CENTER));
        } else {
            map = new MapPanel(ctx, cat, si);
            map.onSelect = this::refreshInfo;
            mapHolder.add(map);
        }
        mapHolder.revalidate(); mapHolder.repaint();
        refreshInfo();
    }

    private Map<String, Object> level() {
        String cat = catId(); int si = subCb.getSelectedIndex();
        if (map == null || cat == null || si < 0) return null;
        List<Map<String, Object>> l = ctx.store.levels(ctx.store.subs(cat).get(si));
        return map.sel < l.size() ? l.get(map.sel) : null;
    }

    private void refreshInfo() {
        Map<String, Object> lv = level();
        attack.setEnabled(lv != null);
        if (lv == null) { info.setText(" "); return; }
        String why = CampaignService.lockedReason(ctx.store, ctx.save, catId(), subCb.getSelectedIndex(), map.sel);
        boolean done = CampaignService.cleared(ctx.save, Json.str(lv, "stage_id", ""));
        EnergyService.regen(ctx.save);
        info.setText("<html><b>" + Json.str(lv, "stage_name", "?") + "</b>" + (done ? " (completado)" : "") + " — energía " + (long) Json.num(lv, "energy", 0)
                + " (tienes " + ctx.save.energy + "/" + ctx.save.maxEnergy + ") — ref BCU: " + Json.str(lv, "bcu_ref", "-")
                + (why != null ? "<br><font color='#AA0000'>" + why + "</font>" : "") + "</html>");
    }

    private void attack() {
        ctx.flush();                                   // guarda lo que haya pendiente en el editor antes de lanzar
        Map<String, Object> lv = level(); if (lv == null) return;
        String why = CampaignService.lockedReason(ctx.store, ctx.save, catId(), subCb.getSelectedIndex(), map.sel);
        if (why != null) { JOptionPane.showMessageDialog(this, why); return; }
        final long cost = (long) Json.num(lv, "energy", 0);
        EnergyService.regen(ctx.save);
        if (ctx.save.energy < cost) {
            JOptionPane.showMessageDialog(this, "Energía insuficiente (" + ctx.save.energy + "/" + cost + ")."); return;
        }
        // La energía solo se gasta cuando BCU ya se abrió (o cuando confirmas un resultado manual).
        final boolean[] paid = {false};
        Runnable pay = () -> { if (!paid[0]) { paid[0] = true; EnergyService.spend(ctx.save, cost); ctx.changed(); } };

        String ref = Json.str(lv, "bcu_ref", "");
        String res;
        if (ref.isEmpty()) res = askManual(lv, "(este nivel no tiene referencia de BCU)");
        else {
            try { res = runHooked(lv, ref, pay); }
            catch (CompatException ex) { res = onIncompatible(lv, ex); if (res == CANCEL) return; }
            catch (Exception ex) { res = askManual(lv, "(no se pudo abrir BCU)\n" + ex.getMessage()); }
            if ("error".equals(res)) res = askManual(lv, "(BCU no pudo informar el resultado de la batalla)");
        }
        if (res != null) pay.run();
        if ("victory".equals(res)) {
            List<String> r = CampaignService.claim(ctx.save, lv, new Random());
            r.addAll(EvolutionService.unlockedByStage(ctx.save, ctx.catalog, Json.str(lv, "stage_id", "")));
            ctx.changed();
            JOptionPane.showMessageDialog(this, "¡Victoria!\n" + (r.isEmpty() ? "Sin recompensas." : String.join("\n", r)));
        } else if ("defeat".equals(res) || "abandoned".equals(res))
            JOptionPane.showMessageDialog(this, ("abandoned".equals(res) ? "Saliste del stage: cuenta como derrota." : "Derrota.") + " La energía gastada no se devuelve.");
        else JOptionPane.showMessageDialog(this, "Batalla abandonada o sin resultado. " + (paid[0] ? "La energía gastada no se devuelve." : "No se gastó energía."));
    }

    private static final String CANCEL = new String("cancel");   // sentinela por identidad: no abrir nada más

    /** Pack más nuevo que el BCU instalado: se avisa antes de abrir y se ofrece actualizar BCU, resultado manual o cancelar. */
    private String onIncompatible(Map<String, Object> lv, CompatException ex) {
        Object[] o = {"Abrir BCU para actualizar", "Resultado manual", "Cancelar"};
        int r = JOptionPane.showOptionDialog(this, ex.getMessage(), "BCU y pack incompatibles",
                JOptionPane.DEFAULT_OPTION, JOptionPane.WARNING_MESSAGE, null, o, o[0]);
        if (r == 0) {
            try { BattleBridge.openBcu(ctx); }
            catch (Exception e) { JOptionPane.showMessageDialog(this, e.getMessage()); }
            return CANCEL;
        }
        return r == 1 ? askManual(lv, "(sin abrir BCU)") : CANCEL;
    }

    private String askManual(Map<String, Object> lv, String note) {
        Object[] o = {"Victoria", "Derrota"};
        int r = JOptionPane.showOptionDialog(this, Json.str(lv, "stage_name", "") + " " + note + "\nJuega en BCU y marca el resultado:",
                "Resultado manual", JOptionPane.DEFAULT_OPTION, JOptionPane.QUESTION_MESSAGE, null, o, o[0]);
        return r == 0 ? "victory" : r == 1 ? "defeat" : null;
    }

    /** Lanza BCU en el stage y espera result.json (o a que cierres BCU / pulses Abandonar). */
    private String runHooked(Map<String, Object> lv, String ref, Runnable onLaunched) throws Exception {
        final Process p = BattleBridge.launchHooked(ctx, ref);
        onLaunched.run();
        final String[] out = {null};
        final JDialog d = new JDialog(SwingUtilities.getWindowAncestor(this), "Batalla en curso", Dialog.ModalityType.APPLICATION_MODAL);
        BcuButton giveUp = new BcuButton("Abandonar");
        final javax.swing.Timer[] t = new javax.swing.Timer[1];
        giveUp.addActionListener(e -> { out[0] = "abandoned"; p.destroy(); t[0].stop(); d.dispose(); });
        t[0] = new javax.swing.Timer(700, e -> {
            String r = BattleBridge.readResult(ctx);
            if (r == null && !p.isAlive()) r = BattleBridge.readResult(ctx);
            if (r != null || !p.isAlive()) { out[0] = r != null ? r : "abandoned"; t[0].stop(); d.dispose(); }   // BCU cerrado sin resultado = nivel perdido
        });
        JPanel c = BcuTheme.panel(new BorderLayout(0, 15));
        c.setBorder(BorderFactory.createEmptyBorder(20, 30, 20, 30));
        c.add(new JLabel("Batalla en curso: " + Json.str(lv, "stage_name", "") + "  (BCU " + BattleBridge.decide(ctx, ref).install.label() + ")"), BorderLayout.CENTER);
        c.add(giveUp, BorderLayout.SOUTH);
        d.setContentPane(c); d.pack(); d.setLocationRelativeTo(this);
        t[0].start(); d.setVisible(true);
        return out[0];
    }
}
