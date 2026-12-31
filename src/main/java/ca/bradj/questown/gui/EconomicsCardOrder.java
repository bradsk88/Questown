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
 * them yet. While the free food is unclaimed, its card leads the rest.
 */
public final class EconomicsCardOrder {

    private EconomicsCardOrder() {
    }

    public static ImmutableList<ItemEconomicsData> order(
            ImmutableList<ItemEconomicsData> ranked,
            Collection<String> neededForQuest,
            boolean pinFood,
            String foodKey
    ) {
        Map<String, ItemEconomicsData> byKey = ranked.stream().collect(
                Collectors.toMap(
                        ItemEconomicsData::ingredientKey,
                        Function.identity(),
                        (first, second) -> first
                )
        );
        ImmutableList.Builder<ItemEconomicsData> b = ImmutableList.builder();
        neededForQuest.stream()
                      .map(key -> byKey.getOrDefault(
                              key, new ItemEconomicsData(key, 0)
                      ))
                      .sorted(Comparator.comparingInt(
                              ItemEconomicsData::timesNeeded
                      ).reversed())
                      .forEach(b::add);
        ImmutableList<ItemEconomicsData> rest = ranked
                .stream()
                .filter(d -> !neededForQuest.contains(d.ingredientKey()))
                .collect(ImmutableList.toImmutableList());
        return b.addAll(pinFood ? foodFirst(rest, foodKey) : rest).build();
    }

    private static ImmutableList<ItemEconomicsData> foodFirst(
            ImmutableList<ItemEconomicsData> ranked,
            String foodKey
    ) {
        ImmutableList.Builder<ItemEconomicsData> b = ImmutableList.builder();
        ranked.stream().filter(d -> foodKey.equals(d.ingredientKey())).forEach(b::add);
        ranked.stream().filter(d -> !foodKey.equals(d.ingredientKey())).forEach(b::add);
        return b.build();
    }
}
