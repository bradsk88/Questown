package ca.bradj.questown.town.recreation;

import net.minecraft.core.BlockPos;

import java.util.Set;

/**
 * A villager's town as its downtime sees it: the seats on offer, who holds
 * which, the clock and dice, and the pose requests that sit it down and
 * stand it up.
 */
public interface RecreationContext {

    RecreationSites sites();

    long now();

    /** A random int in [0, bound). */
    int random(int bound);

    /** Seats other villagers sit on or are walking to. */
    Set<BlockPos> claimedSeats();

    boolean isStillASeat(BlockPos pos);

    void sit(Seat seat);

    void standUp();

    /** No town: nothing to sit on, so the villager wanders. */
    RecreationContext NONE = new RecreationContext() {
        @Override
        public RecreationSites sites() {
            return RecreationSites.NONE;
        }

        @Override
        public long now() {
            return 0;
        }

        @Override
        public int random(int bound) {
            return 0;
        }

        @Override
        public Set<BlockPos> claimedSeats() {
            return Set.of();
        }

        @Override
        public boolean isStillASeat(BlockPos pos) {
            return false;
        }

        @Override
        public void sit(Seat seat) {
        }

        @Override
        public void standUp() {
        }
    };
}
