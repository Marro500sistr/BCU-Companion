package companion.core.compat;

import companion.core.BcuLocator;
import companion.model.CoreVersion;
import companion.model.PackInfo;
import java.util.*;

/**
 * Decide con qué BCU abrir un pack: el más nuevo cuyo core sea >= al core del pack.
 * Evita el aviso "Pack X core version (a) is higher than BCU core version (b)" y los NoSuchMethodError
 * por mezclar versiones: si ningún BCU sirve, se informa ANTES de lanzar nada.
 */
public final class CompatResolver {
    public static final class Decision {
        public final BcuInstall install;      // BCU elegido (o el más nuevo disponible si hay problema); null si no hay BCU
        public final CoreVersion packCore;
        public final String problem;          // null = compatible
        public final List<String> notes = new ArrayList<>();

        Decision(BcuInstall install, CoreVersion packCore, String problem) {
            this.install = install; this.packCore = packCore; this.problem = problem;
        }
        public boolean ok() { return install != null && problem == null; }
    }

    private final BcuLocator bcu;
    public CompatResolver(BcuLocator bcu) { this.bcu = bcu; }

    /** @param pack pack del stage; null para los stages originales de BCU (000000) o si no se conoce. */
    public Decision resolve(PackInfo pack) {
        CoreVersion req = pack == null ? CoreVersion.UNKNOWN : pack.core;
        List<BcuInstall> all = bcu.installs();             // del más nuevo al más antiguo
        if (all.isEmpty())
            return new Decision(null, req, "No se encontró ningún BCU-*.jar junto a la carpeta del Companion.");

        BcuInstall pick = null;
        for (BcuInstall i : all) if (i.covers(req)) { pick = i; break; }

        if (pick == null) {
            BcuInstall newest = all.get(0);
            return new Decision(newest, req, "El pack \"" + pack.id + "\" fue creado con el core " + req
                    + " y el BCU más nuevo instalado (" + newest.label() + ") es más antiguo.\n"
                    + "Abre BCU normal (Progress → Open BCU) y acepta la actualización, o copia un BCU-*.jar más nuevo junto a esta carpeta.");
        }

        Decision d = new Decision(pick, req, null);
        if (pack != null && !req.isKnown()) d.notes.add("No se pudo leer el core del pack \"" + pack.id + "\"; se usa " + pick.label() + " sin verificar.");
        if (!pick.core.isKnown()) d.notes.add("No se pudo leer el core de " + pick.jar.getName() + "; no se verificó la compatibilidad.");
        if (!BcuLocator.atLeast(pick.jar, BcuLocator.HOOK_MIN))
            d.notes.add(pick.jar.getName() + " es anterior a BCU-0-5-8-8: el hook intentará abrir el stage igualmente (API por reflexión).");
        return d;
    }
}
