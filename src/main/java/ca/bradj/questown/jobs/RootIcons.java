package ca.bradj.questown.jobs;

import ca.bradj.questown.town.quests.VillagerLevelQuests;
import ca.bradj.questown.town.special.SpecialQuests;
import net.minecraft.resources.ResourceLocation;

import java.util.Optional;

/**
 * The icon of a job root, shared by its level quest cards and its
 * change-profession button: the first block of the room its starting job
 * works in, or the starting job's own icon when that room is a special
 * quest or has no known recipe block.
 */
public final class RootIcons {

    private RootIcons() {
    }

    /** Empty for a root with no jobs. */
    public static <I> Optional<I> of(
            String root,
            RootIconSources<I> sources
    ) {
        return VillagerLevelQuests.startingJob(
                root, sources.jobs(), sources.parentOf()
        ).map(job -> roomBlock(job, sources).orElseGet(
                () -> sources.jobIcon().apply(job)
        ));
    }

    private static <I> Optional<I> roomBlock(
            JobID job,
            RootIconSources<I> sources
    ) {
        ResourceLocation room = sources.roomOf().apply(job);
        if (SpecialQuests.isSpecialQuestId(room)) {
            return Optional.empty();
        }
        return sources.firstRoomBlock().apply(room);
    }
}
