package companion.core;

import companion.model.PlayerSave;

/** Energía: +1 por minuto hasta max_energy; cada stage cuesta su campo "energy". */
public final class EnergyService {
    private EnergyService() {}

    public static void regen(PlayerSave s) {
        long now = System.currentTimeMillis();
        long mins = (now - s.energyTs) / 60000L;
        if (mins > 0) { s.energy = Math.min(s.maxEnergy, s.energy + mins); s.energyTs += mins * 60000L; }
        if (s.energy >= s.maxEnergy) s.energyTs = now;
    }

    public static boolean spend(PlayerSave s, long cost) {
        regen(s);
        if (s.energy < cost) return false;
        if (s.energy >= s.maxEnergy) s.energyTs = System.currentTimeMillis();   // el reloj empieza al gastar
        s.energy -= cost;
        return true;
    }
}
