package companion.core;

import companion.model.*;
import java.util.*;

/** Tienda: gatos con precio en XP o Cat Food (se define por gato en Editor → Cats / Shop). */
public final class ShopService {
    private ShopService() {}

    public static final String XP = "xp", FOOD = "cat_food";

    public static final class Offer {
        public final String key, name, currency, stage;
        public final int price;
        public final boolean owned, locked;
        Offer(String key, Catalog.CatInfo i, boolean owned, boolean locked) {
            this.key = key; this.name = i.name; this.currency = i.shopCurrency; this.price = i.shopPrice;
            this.stage = i.shopStage; this.owned = owned; this.locked = locked;
        }
        public String priceLabel() { return price + (XP.equals(currency) ? " XP" : " Cat Food"); }
    }

    public static List<Offer> offers(PlayerSave s, Catalog c) {
        List<Offer> out = new ArrayList<>();
        for (Map.Entry<String, Catalog.CatInfo> e : c.cats.entrySet()) {
            Catalog.CatInfo i = e.getValue();
            if (!i.sells()) continue;
            boolean locked = !i.shopStage.isEmpty() && !s.clearedStages.contains(i.shopStage);
            out.add(new Offer(e.getKey(), i, s.cats.containsKey(e.getKey()), locked));
        }
        return out;
    }

    /** Compra un gato. Devuelve null si salió bien, o el motivo del fallo. */
    public static String buy(PlayerSave s, Catalog c, String key) {
        Catalog.CatInfo i = c.cats.get(key);
        if (i == null || !i.sells()) return "Este gato no está en la tienda.";
        if (s.cats.containsKey(key)) return "Ya tienes este gato.";
        if (!i.shopStage.isEmpty() && !s.clearedStages.contains(i.shopStage)) return "Completa antes el stage " + i.shopStage + ".";
        boolean xp = XP.equals(i.shopCurrency);
        if ((xp ? s.xp : s.catFood) < i.shopPrice) return (xp ? "XP" : "Cat Food") + " insuficiente (" + i.shopPrice + ").";
        if (xp) s.xp -= i.shopPrice; else s.catFood -= i.shopPrice;
        s.cats.put(key, new CatState(key));
        return null;
    }
}
