package ca.bradj.questown.blocks;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** The towns listening for job board clicks: one entry per listener, however many boards it has. */
final class OpenMenuListeners {

    private final List<OpenMenuListener> listeners = new ArrayList<>();

    void add(OpenMenuListener l) {
        if (!listeners.contains(l)) {
            listeners.add(l);
        }
    }

    void remove(OpenMenuListener l) {
        listeners.remove(l);
    }

    void forEach(Consumer<OpenMenuListener> action) {
        List.copyOf(listeners).forEach(action);
    }
}
