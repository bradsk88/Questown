package ca.bradj.questown.jobs;

import com.google.common.collect.ImmutableList;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.function.Predicate;

/**
 * The jobs that make an item: the known producers first, then each villager
 * skill, locked or not, that produces the item. Each job appears once.
 */
public final class ItemProducers {

    private ItemProducers() {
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
