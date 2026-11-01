package companion.core.compat;

import companion.core.BcuLocator;
import companion.model.CoreVersion;
import java.io.File;

/** Un BCU-*.jar instalado junto con el core que trae por dentro. */
public final class BcuInstall {
    public final File jar;
    public final int[] jarVersion;     // del nombre del archivo (0-5-8-8)
    public final CoreVersion core;     // de AssetLoader.CORE_VER

    public BcuInstall(File jar) {
        this.jar = jar;
        this.jarVersion = BcuLocator.version(jar);
        this.core = JarInspector.coreOf(jar);
    }

    /** true si este BCU puede cargar un pack creado con el core indicado (si algo se desconoce, no se bloquea). */
    public boolean covers(CoreVersion required) {
        return !required.isKnown() || !core.isKnown() || core.compareTo(required) >= 0;
    }

    public String label() { return BcuLocator.versionLabel(jar) + " (core " + core + ")"; }
    @Override public String toString() { return label(); }
}
