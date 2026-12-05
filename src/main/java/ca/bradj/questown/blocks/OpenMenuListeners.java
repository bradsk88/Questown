package ca.bradj.questown.blocks;

import net.minecraft.core.BlockPos;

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

    /** Only the town that owns the clicked board answers, not every loaded town. */
    void forOwnersOf(BlockPos board, Consumer<OpenMenuListener> action) {
        List.copyOf(listeners).stream().filter(l -> l.ownsBoard(board)).forEach(action);
    }
}
