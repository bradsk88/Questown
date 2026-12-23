package ca.bradj.questown.town.entity;

import ca.bradj.questown.QT;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public class TownFlags {

    private static final Map<UUID, TownFlagBlockEntity> flags = new HashMap<>();

    static void register(
            UUID uuid,
            TownFlagBlockEntity entity
    ) {
        flags.put(uuid, entity);
        QT.FLAG_LOGGER.dev(
                "[findflag] flag {} registered at {}",
                uuid,
                entity.getBlockPos()
        );
    }

    /**
     * Removes this exact instance; another instance under the same UUID (a
     * relocated town's new flag) stays. A flag's UUID is new each load, so a
     * reloaded town registers again under another key and its old instance
     * must not stay behind.
     */
    static void unregister(TownFlagBlockEntity entity) {
        flags.remove(entity.getUUID(), entity);
    }

    public static java.util.Collection<TownFlagBlockEntity> all() {
        return java.util.Collections.unmodifiableCollection(flags.values());
    }

    /** The nearest loaded flag in {@code level} within {@code radius} blocks of {@code pos}, other than one at {@code pos}. */
    public static Optional<TownFlagBlockEntity> nearestOther(
            Level level,
            BlockPos pos,
            int radius
    ) {
        return flags.values().stream()
                .filter(f -> f.getLevel() == level && !f.getBlockPos().equals(pos))
                .filter(f -> f.getBlockPos().distSqr(pos) <= (double) radius * radius)
                .min(Comparator.comparingDouble(f -> f.getBlockPos().distSqr(pos)));
    }

    /** The loaded flag that owns the welcome mat at {@code pos}. */
    public static Optional<TownFlagBlockEntity> ownerOfWelcomeMat(BlockPos pos) {
        return flags.values().stream().filter(f -> f.getWelcomeMats().contains(pos)).findFirst();
    }

    /** Whether a loaded flag owns the welcome mat at {@code pos}. */
    public static boolean ownsWelcomeMat(BlockPos pos) {
        return flags.values().stream().anyMatch(f -> f.getWelcomeMats().contains(pos));
    }

    /** The morning after a sleep. {@code newTime} is only logged: the morning runs on game time. */
    public static void onSleepFinished(long newTime) {
        // Dev diagnostics: confirms the morning came.
        QT.JOB_LOGGER.dev(
                "[campfire-sleep] SleepFinishedTimeEvent (morning) newTime={}",
                newTime
        );
        for (TownFlagBlockEntity e : flags.values()) {
            e.ticker.runSleptMorning(TownFlagTicker.TickData.fromFlag(e));
        }
    }

}
