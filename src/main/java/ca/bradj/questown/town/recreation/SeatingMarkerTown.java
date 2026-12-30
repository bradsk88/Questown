package ca.bradj.questown.town.recreation;

import ca.bradj.questown.QT;
import ca.bradj.questown.blocks.TownFlagBlock;
import ca.bradj.questown.core.Config;
import ca.bradj.questown.town.entity.TownFlagBlockEntity;
import ca.bradj.questown.town.entity.TownFlags;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;

import java.util.Collection;
import java.util.Comparator;
import java.util.Optional;
import java.util.function.Function;

/**
 * Picks the town a placed seating marker seats villagers for: the flag it
 * was crafted at, else the nearest flag within
 * {@link Config#DOOR_SEARCH_RADIUS}; empty if neither.
 */
public final class SeatingMarkerTown {

    private SeatingMarkerTown() {
    }

    public static Optional<TownFlagBlockEntity> forPlacement(
            ServerLevel sl,
            ItemStack item,
            BlockPos pos
    ) {
        Optional<TownFlagBlockEntity> parent = craftedAt(sl, item, pos);
        if (parent.isPresent()) {
            return parent;
        }
        return nearestWithin(
                TownFlags.all(),
                TownFlagBlockEntity::getBlockPos,
                pos,
                Config.DOOR_SEARCH_RADIUS.get()
        );
    }

    /**
     * A /give or re-placed marker has no stamp; that is normal here, so
     * {@link TownFlagBlock#GetParentFromNBT}, which logs an error for a
     * missing stamp, is skipped.
     */
    private static Optional<TownFlagBlockEntity> craftedAt(
            ServerLevel sl,
            ItemStack item,
            BlockPos pos
    ) {
        if (!TownFlagBlock.HasParentStamp(item)) {
            return Optional.empty();
        }
        Optional<TownFlagBlockEntity> parent = Optional.ofNullable(
                TownFlagBlock.GetParentFromNBT(sl, item)
        );
        if (parent.isEmpty()) {
            QT.BLOCK_LOGGER.warn(
                    "Seating marker at {} was crafted at a flag that is "
                            + "gone ({}); joining the nearest town instead",
                    pos, TownFlagBlock.GetParentPosFromNBT(item)
            );
        }
        return parent;
    }

    static <F> Optional<F> nearestWithin(
            Collection<F> flags,
            Function<F, BlockPos> flagPos,
            BlockPos pos,
            int radius
    ) {
        double maxDistSqr = (double) radius * radius;
        return flags.stream()
                .filter(f -> horizontalDistSqr(flagPos.apply(f), pos)
                        <= maxDistSqr)
                .min(Comparator.comparingDouble(
                        f -> horizontalDistSqr(flagPos.apply(f), pos)
                ));
    }

    private static double horizontalDistSqr(BlockPos a, BlockPos b) {
        double dx = a.getX() - b.getX();
        double dz = a.getZ() - b.getZ();
        return dx * dx + dz * dz;
    }
}
