package ca.bradj.questown.jobs;

import com.google.common.collect.ImmutableList;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.function.Predicate;

/**
 * The jobs an item's jobs screen lists: the jobs known to make the item, then
 * the town villagers' skills, locked or not, that list it under Produces.
 */
public final class ItemProducerJobs {

    private ItemProducerJobs() {
    }

    public static <JOB> ImmutableList<JOB> toShow(
            Collection<JOB> knownProducers,
            Collection<JOB> villagerSkills,
            Predicate<JOB> skillProducesItem
    ) {
        Set<JOB> shown = new LinkedHashSet<>(knownProducers);
        villagerSkills.stream()
                      .filter(skillProducesItem)
                      .forEach(shown::add);
        return ImmutableList.copyOf(shown);
    }
}
