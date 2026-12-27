package ca.bradj.questown.gui;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

class BopEarnedByTest {

    @Test
    void untaggedBlocksAreCountedAsQuestRewards_soTheLineAddsUpToTheHeader() {
        // Playtest 2026-12-22: header said 6, "Earned by" listed Hunter x2, Cook x2, Miner x1.
        List<String> roots = List.of("hunter", "cook", "", "hunter", "cook", "miner");
        Map<String, Integer> counts = BopEarnedBy.count(roots);
        Assertions.assertEquals(
                List.of("hunter", "cook", "miner", BopEarnedBy.QUEST_REWARDS),
                List.copyOf(counts.keySet())
        );
        Assertions.assertEquals(1, counts.get(BopEarnedBy.QUEST_REWARDS));
        Assertions.assertEquals(roots.size(), counts.values().stream().mapToInt(Integer::intValue).sum());
    }

    @Test
    void noQuestRewardsEntry_whenEveryBlockHasAJob() {
        Assertions.assertFalse(BopEarnedBy.count(List.of("cook", "cook")).containsKey(BopEarnedBy.QUEST_REWARDS));
    }

    @Test
    void onlyQuestRewards_stillListed() {
        Assertions.assertEquals(Map.of(BopEarnedBy.QUEST_REWARDS, 2), BopEarnedBy.count(List.of("", "")));
    }
}
