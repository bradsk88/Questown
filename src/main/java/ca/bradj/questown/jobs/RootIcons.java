package ca.bradj.questown.jobs;

import ca.bradj.questown.town.quests.VillagerLevelQuests;
import ca.bradj.questown.town.special.SpecialQuests;
import net.minecraft.resources.ResourceLocation;

import java.util.Collection;
import java.util.Optional;
import java.util.function.Function;

/**
 * The picture of a job root, shared by its level quest cards and its
 * change-profession button: the first block of the room its starting job
 * works in (cook: furnace). A starting job that works at a town place
 * instead of a room (the gate, the farm) shows its own job icon (hunter:
 * iron sword).
 */
public final class RootIcons {

    /**
     * What a root's picture is drawn from.
     *
     * @param roomOf         the room a job works in
     * @param firstRoomBlock the first block of a room's recipe, if it has one
     * @param jobIcon        a job's own icon
     */
    public record Sources<I>(
            Collection<JobID> jobs,
            Function<JobID, JobID> parentOf,
            Function<JobID, ResourceLocation> roomOf,
            Function<ResourceLocation, Optional<I>> firstRoomBlock,
            Function<JobID, I> jobIcon
    ) {
    }

    private RootIcons() {
    }

    /** Empty for a root with no jobs. */
    public static <I> Optional<I> of(
            String root,
            Sources<I> sources
    ) {
        return VillagerLevelQuests.startingJob(
                root, sources.jobs(), sources.parentOf()
        ).map(job -> roomBlock(job, sources).orElseGet(
                () -> sources.jobIcon().apply(job)
        ));
    }

    private static <I> Optional<I> roomBlock(
            JobID job,
            Sources<I> sources
    ) {
        ResourceLocation room = sources.roomOf().apply(job);
        if (SpecialQuests.isSpecialQuestId(room)) {
            return Optional.empty();
        }
        return sources.firstRoomBlock().apply(room);
    }
}
