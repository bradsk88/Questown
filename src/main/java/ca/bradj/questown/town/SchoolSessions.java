package ca.bradj.questown.town;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Players who opened the town's villagers from a school's lectern: their change-profession tab offers
 * the school's profession instead of the three starter ones. Server only; not saved.
 */
public final class SchoolSessions {

    private SchoolSessions() {
    }

    /** How long a lectern visit lasts: enough to pick a villager and insert a Block of Progress. */
    static final long LASTS = 1200;

    private static final Map<UUID, Long> until = new HashMap<>();

    public static void start(UUID player, long now) {
        until.put(player, now + LASTS);
    }

    public static void end(UUID player) {
        until.remove(player);
    }

    public static boolean active(UUID player, long now) {
        Long u = until.get(player);
        return u != null && now < u;
    }
}
