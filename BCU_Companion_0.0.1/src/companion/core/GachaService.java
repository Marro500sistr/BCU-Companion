package companion.core;

import companion.model.*;
import java.util.*;

/** Gacha por banners editables. Tirada multi = banner.cost Cat Food (1500 por defecto). */
public final class GachaService {
    private GachaService() {}

    public static class Pull {
        public final CatRef ref; public final boolean isNew;
        Pull(CatRef r, boolean n) { ref = r; isNew = n; }
    }

    public static List<Pull> multi(PlayerSave s, Banner b, Random rnd) {
        if (b.pool.isEmpty() || s.catFood < b.cost) return null;
        s.catFood -= b.cost;
        List<Pull> out = new ArrayList<>();
        for (int i = 0; i < b.rolls; i++) {
            CatRef r = CatRef.parse(pick(b, rnd).ref);
            boolean isNew = !s.cats.containsKey(r.key());
            if (isNew) s.cats.put(r.key(), new CatState(r.key())); else s.xp += b.dupXp;
            out.add(new Pull(r, isNew));
        }
        return out;
    }

    private static Banner.Entry pick(Banner b, Random rnd) {
        int total = 0;
        for (Banner.Entry e : b.pool) total += Math.max(0, e.weight);
        if (total <= 0) return b.pool.get(rnd.nextInt(b.pool.size()));
        int x = rnd.nextInt(total);
        for (Banner.Entry e : b.pool) { x -= Math.max(0, e.weight); if (x < 0) return e; }
        return b.pool.get(0);
    }
}
