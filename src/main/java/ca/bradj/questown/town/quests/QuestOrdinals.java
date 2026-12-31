package ca.bradj.questown.town.quests;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Numbers identical quests in the order they were added, so the second
 * "Bedroom" shows as "Bedroom #2". A completed upgrade also counts for the
 * quest it was converted from.
 */
public class QuestOrdinals {

    private record Key(Quest.QuestType type, Object wantedId, int count) {
    }

    /** Each quest's 1-based position among the quests in {@code inOrder} that would show the same name. */
    public static <Q extends Quest<?, ?>> Map<Q, Integer> of(List<? extends Q> inOrder) {
        Map<Key, Integer> seen = countsOfConvertedFromRecipes(inOrder);
        Map<Q, Integer> out = new HashMap<>();
        for (Q q : inOrder) {
            out.put(q, seen.merge(keyOf(q, q.getWantedId()), 1, Integer::sum));
        }
        return out;
    }

    /**
     * The quest an upgrade was converted from came before every quest the
     * list still holds, so its count goes in ahead of them all.
     */
    private static Map<Key, Integer> countsOfConvertedFromRecipes(
            List<? extends Quest<?, ?>> quests
    ) {
        Map<Key, Integer> counts = new HashMap<>();
        for (Quest<?, ?> q : quests) {
            q.convertedFromRecipe().ifPresent(from ->
                    counts.merge(keyOf(q, from), 1, Integer::sum));
        }
        return counts;
    }

    private static Key keyOf(Quest<?, ?> q, Object wantedId) {
        return new Key(q.getType(), wantedId, q.getCountNeeded());
    }
}
