package ca.bradj.questown.jobs.special;

import ca.bradj.questown.QT;
import ca.bradj.questown.integration.jobs.JobPhaseModifier;
import ca.bradj.questown.integration.jobs.TripResultsEvent;
import ca.bradj.questown.integration.minecraft.MCHeldItem;
import ca.bradj.questown.jobs.declarative.RequestedLootPreference;
import ca.bradj.questown.jobs.requests.WorkRequest;
import com.google.common.collect.ImmutableList;

import java.util.List;

/** A trip rolls twice and keeps the second roll's items that are on the job board. */
public class PreferRequestedLootRule extends JobPhaseModifier {

    /** A trip brings back at most this many items. */
    private static final int LEAVER_CAPACITY = 6;

    @Override
    public Iterable<MCHeldItem> adjustTripResults(
            Iterable<MCHeldItem> results,
            TripResultsEvent event
    ) {
        if (event.flag() == null) {
            return results;
        }
        ImmutableList<WorkRequest> requests = event.flag().getWorkHandle().getBoardRequests().toWork();
        if (requests.isEmpty()) {
            return results;
        }
        List<MCHeldItem> out = RequestedLootPreference.prefer(
                ImmutableList.copyOf(results),
                ImmutableList.copyOf(event.reroll().get()),
                item -> isRequested(requests, item),
                LEAVER_CAPACITY,
                event.level().random::nextInt
        );
        QT.JOB_LOGGER.debug("Requested-loot preference: {} -> {}", results, out);
        return out;
    }

    private static boolean isRequested(ImmutableList<WorkRequest> requests, MCHeldItem item) {
        if (item == null || item.isEmpty()) {
            return false;
        }
        return requests.stream().anyMatch(r -> r.asIngredient().test(item.get().toMCItemStack()));
    }
}
