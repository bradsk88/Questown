package ca.bradj.questown.jobs;

import net.minecraft.resources.ResourceLocation;

import java.util.Collection;
import java.util.Optional;
import java.util.function.Function;

/**
 * What a {@link RootIcons} icon is drawn from.
 *
 * @param jobs           every known job
 * @param parentOf       a job's parent, or null for a top-level job
 * @param roomOf         the room a job works in
 * @param firstRoomBlock the first block of a room's recipe, if it has one
 * @param jobIcon        a job's own icon
 */
public record RootIconSources<I>(
        Collection<JobID> jobs,
        Function<JobID, JobID> parentOf,
        Function<JobID, ResourceLocation> roomOf,
        Function<ResourceLocation, Optional<I>> firstRoomBlock,
        Function<JobID, I> jobIcon
) {
}
