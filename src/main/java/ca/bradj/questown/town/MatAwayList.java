package ca.bradj.questown.town;

import java.util.Collection;
import java.util.List;
import java.util.function.Function;
import java.util.function.Predicate;

/** Who a welcome mat lists on right-click: villagers away on a trip whose job leaves through the mat. */
public final class MatAwayList {

    private MatAwayList() {
    }

    /** One "Name (Job)" entry per villager away through the mat, sorted. Miners and other room jobs are left out. */
    public static <V> List<String> entries(
            Collection<V> villagers,
            Predicate<V> awayOnTrip,
            Predicate<V> jobLeavesByMat,
            Function<V, String> entry
    ) {
        return villagers.stream()
                .filter(awayOnTrip)
                .filter(jobLeavesByMat)
                .map(entry)
                .sorted()
                .toList();
    }
}
