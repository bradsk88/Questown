package ca.bradj.questown.town.recreation;

import java.util.List;

/** What a town offers a villager on downtime: the seats in its rooms. */
public record RecreationSites(List<Seat> restSeats) {
    public static final RecreationSites NONE = new RecreationSites(List.of());
}
