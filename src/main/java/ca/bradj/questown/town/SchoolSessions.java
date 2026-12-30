package ca.bradj.questown.town;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Players who opened a town's villagers from its school's lectern: their
 * change-profession tab for that town offers the school's profession instead
 * of the three starter ones. Server only; not saved.
 */
public final class SchoolSessions {

    private SchoolSessions() {
    }

    /** How long a lectern visit lasts: enough to pick a villager and insert a Block of Progress. */
    static final long LASTS = 1200;

    private record Session(UUID town, long until) {
    }

    private static final Map<UUID, Session> sessions = new HashMap<>();

    public static void start(
            UUID player,
            UUID town,
            long now
    ) {
        sessions.put(player, new Session(town, now + LASTS));
    }

    public static void end(UUID player) {
        sessions.remove(player);
    }

    /** True while the player's last lectern visit, at this town, lasts. */
    static boolean active(
            UUID player,
            UUID town,
            long now
    ) {
        Session s = sessions.get(player);
        return s != null && s.town().equals(town) && now < s.until();
    }
}
