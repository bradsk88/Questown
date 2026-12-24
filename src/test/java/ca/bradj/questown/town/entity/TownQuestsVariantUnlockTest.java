package ca.bradj.questown.town.entity;

import ca.bradj.questown.jobs.JobID;
import org.junit.jupiter.api.Test;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/** A wanted item posts the skill unlock of a variant no villager has, whose parent a villager has. */
class TownQuestsVariantUnlockTest {

    private static final JobID HUNTER = new JobID("hunter", "sword");
    private static final JobID HUNTER_HALF = new JobID("hunter", "sword_half_day");
    private static final JobID HUNTER_FULL = new JobID("hunter", "sword_full_day");
    private static final JobID MINER = new JobID("miner", "pickaxe");

    private static final Map<JobID, JobID> PARENTS = Map.of(
            HUNTER_HALF, HUNTER,
            HUNTER_FULL, HUNTER_HALF
    );

    private static Function<String, Collection<JobID>> producers() {
        Map<String, Collection<JobID>> m = Map.of(
                "minecraft:white_wool", List.of(HUNTER, HUNTER_HALF, HUNTER_FULL),
                "minecraft:coal", List.of(MINER)
        );
        return k -> m.getOrDefault(k, List.of());
    }

    private static TownQuests.VariantChoice<String> choose(List<String> wanted, Set<JobID> unlocked) {
        return TownQuests.chooseVariantUnlock(wanted, producers(), PARENTS::get, unlocked);
    }

    @Test
    void woolWithShortHunter_postsHalfDayHunter() {
        TownQuests.VariantChoice<String> c = choose(List.of("minecraft:white_wool"), Set.of(HUNTER));
        assertEquals("minecraft:white_wool", c.wanted());
        assertEquals(HUNTER_HALF, c.variant());
    }

    @Test
    void halfDayAlreadyUnlocked_postsFullDay() {
        assertEquals(HUNTER_FULL, choose(List.of("minecraft:white_wool"), Set.of(HUNTER, HUNTER_HALF)).variant());
    }

    @Test
    void noVillagerHasTheParent_postsNothing() {
        assertNull(choose(List.of("minecraft:white_wool"), Set.of(MINER)).variant());
    }

    @Test
    void rootJobWithNoParent_isNotAVariant() {
        assertNull(choose(List.of("minecraft:coal"), Set.of(HUNTER)).variant());
    }

    @Test
    void firstWantedWithAVariantWins() {
        TownQuests.VariantChoice<String> c = choose(
                List.of("minecraft:coal", "minecraft:stone", "minecraft:white_wool"), Set.of(HUNTER, MINER));
        assertEquals("minecraft:white_wool", c.wanted());
    }
}
