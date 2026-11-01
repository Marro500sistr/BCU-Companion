package companion.ui;

import javax.swing.Timer;

/** Guardado automático con antirrebote: cada cambio llama a touch(); se guarda una vez que el usuario deja de escribir. */
final class AutoSaver {
    private final Timer timer;
    private final Runnable action;
    private boolean dirty;

    AutoSaver(int delayMs, Runnable action) {
        this.action = action;
        timer = new Timer(delayMs, e -> flush());
        timer.setRepeats(false);
    }

    /** Marca que hay cambios y reinicia la cuenta atrás. */
    void touch() { dirty = true; timer.restart(); }

    /** Guarda ya si hay cambios pendientes (al cambiar de nodo, cerrar la ventana, pulsar Attack…). */
    void flush() {
        timer.stop();
        if (!dirty) return;
        dirty = false;
        action.run();
    }
}
