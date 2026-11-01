package companion.core;

import companion.model.PlayerSave;

/** Armado de equipo: 10 ranuras (2 filas x 5, igual que BCU). */
public final class LineupService {
    private LineupService() {}

    public static boolean isEquipped(PlayerSave s, String key) {
        for (String k : s.lineup) if (key.equals(k)) return true;
        return false;
    }

    /** Equipa en la ranura dada (o en la primera libre si slot < 0). */
    public static boolean equip(PlayerSave s, String key, int slot) {
        if (!s.cats.containsKey(key) || isEquipped(s, key)) return false;
        if (slot < 0) for (int i = 0; i < PlayerSave.SLOTS; i++) if (s.lineup[i] == null) { slot = i; break; }
        if (slot < 0 || slot >= PlayerSave.SLOTS) return false;
        s.lineup[slot] = key;
        return true;
    }

    public static void unequip(PlayerSave s, int slot) { if (slot >= 0 && slot < PlayerSave.SLOTS) s.lineup[slot] = null; }
}
