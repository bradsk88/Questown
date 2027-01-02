package ca.bradj.questown.town.econ;

import com.google.common.collect.ImmutableSet;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * The items an open quest is waiting on that no villager can make yet: a
 * quest's item with no unlocked producer, and each input of a quest item's
 * unlocked producer that has no unlocked producer of its own. Supplies are
 * not checked, so a producer short of inputs still counts as a producer.
 */
public final class NeededForQuest {

    private NeededForQuest() {
    }

    public static <ITEM, JOB> ImmutableSet<ITEM> items(
            Collection<ITEM> questItems,
            Function<ITEM, Collection<JOB>> producersOf,
            Predicate<JOB> isUnlocked,
            Function<JOB, Collection<ITEM>> inputsOf
    ) {
        Predicate<ITEM> noUnlockedProducer = item -> producersOf
                .apply(item).stream().noneMatch(isUnlocked);
        Set<ITEM> needed = new LinkedHashSet<>();
        for (ITEM questItem : questItems) {
            List<JOB> producers = producersOf.apply(questItem).stream()
                                             .filter(isUnlocked)
                                             .toList();
            if (producers.isEmpty()) {
                needed.add(questItem);
            }
            producers.stream()
                     .flatMap(job -> inputsOf.apply(job).stream())
                     .filter(noUnlockedProducer)
                     .forEach(needed::add);
        }
        return ImmutableSet.copyOf(needed);
    }
}
