package ca.bradj.questown.town.recreation;

import ca.bradj.questown.integration.jobs.UnsafeVillagerData;

import java.util.Optional;

/** The seat a villager sits on or is walking to, kept in its data. */
public final class SeatClaim {

    private SeatClaim() {
    }

    private static final String KEY = "questown:recreation_seat";

    public static Optional<Seat> read(UnsafeVillagerData data) {
        return Seat.parse(data.get(KEY));
    }

    public static void write(UnsafeVillagerData data, Seat seat) {
        data.write(KEY, seat.serialize());
    }

    public static void clear(UnsafeVillagerData data) {
        data.clear(KEY);
    }
}
