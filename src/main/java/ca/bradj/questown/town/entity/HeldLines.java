package ca.bradj.questown.town.entity;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;

/** Holds a chat line per key for a while; the line goes out only if nothing cancels it first. */
final class HeldLines<K, T> {

    private record Held<T>(T line, long since) {
    }

    private final long holdTicks;
    private final Map<K, Held<T>> held = new LinkedHashMap<>();

    HeldLines(long holdTicks) {
        this.holdTicks = holdTicks;
    }

    /** Holds {@code line} for {@code key}; a line already held for the key keeps its place. */
    void hold(K key, T line, long now) {
        held.putIfAbsent(key, new Held<>(line, now));
    }

    /** Drops the line held for {@code key}, if any. */
    Optional<T> cancel(K key) {
        return Optional.ofNullable(held.remove(key)).map(Held::line);
    }

    /** Sends every line held for the full hold. */
    void release(long now, Consumer<T> send) {
        for (Iterator<Held<T>> it = held.values().iterator(); it.hasNext(); ) {
            Held<T> h = it.next();
            if (now - h.since() >= holdTicks) {
                it.remove();
                send.accept(h.line());
            }
        }
    }

    void clear() {
        held.clear();
    }
}
