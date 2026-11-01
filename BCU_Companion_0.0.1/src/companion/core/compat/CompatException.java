package companion.core.compat;

/** Lanzada antes de abrir BCU cuando pack y BCU no son compatibles; lleva la decisión completa para que la UI ofrezca una salida. */
public class CompatException extends Exception {
    public final CompatResolver.Decision decision;
    public CompatException(CompatResolver.Decision d) { super(d.problem); this.decision = d; }
}
