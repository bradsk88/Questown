package ca.bradj.questown.gui;

import com.google.common.collect.ImmutableList;

import java.util.Collection;
import java.util.Comparator;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Orders the economics cards, most needed first. Items needed for a quest
 * come ahead of all others, with a card even when no villager has needed
 * them yet.
 */
public final class EconomicsCardOrder {

    private EconomicsCardOrder() {
    }

    public static ImmutableList<ItemEconomicsData> order(
            ImmutableList<ItemEconomicsData> ranked,
            Collection<String> neededForQuest
    ) {
        ImmutableList<ItemEconomicsData> rest =
                withoutQuestItems(ranked, neededForQuest);
        return ImmutableList.<ItemEconomicsData>builder()
                            .addAll(questCards(ranked, neededForQuest))
                            .addAll(rest)
                            .build();
    }

    /**
     * A card per quest item, count 0 if none was recorded, most needed
     * first.
     */
    private static ImmutableList<ItemEconomicsData> questCards(
            ImmutableList<ItemEconomicsData> ranked,
            Collection<String> neededForQuest
    ) {
        Map<String, ItemEconomicsData> byKey = ranked.stream().collect(
                Collectors.toMap(
                        ItemEconomicsData::ingredientKey,
                        Function.identity(),
                        (first, second) -> first
                )
        );
        return neededForQuest.stream()
                             .map(key -> byKey.getOrDefault(
                                     key, new ItemEconomicsData(key, 0)
                             ))
                             .sorted(Comparator.comparingInt(
                                     ItemEconomicsData::timesNeeded
                             ).reversed())
                             .collect(ImmutableList.toImmutableList());
    }

    private static ImmutableList<ItemEconomicsData> withoutQuestItems(
            ImmutableList<ItemEconomicsData> ranked,
            Collection<String> neededForQuest
    ) {
        return ranked.stream()
                     .filter(d -> !neededForQuest.contains(d.ingredientKey()))
                     .collect(ImmutableList.toImmutableList());
    }
}
