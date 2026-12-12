package ca.bradj.questown.town.entity;

import ca.bradj.questown.integration.minecraft.MCHeldItem;
import ca.bradj.questown.town.TownState;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

class LateVillagersTest {

    private static final UUID A = UUID.randomUUID();
    private static final UUID B = UUID.randomUUID();
    private static final UUID C = UUID.randomUUID();
    private static final UUID NEWCOMER = UUID.randomUUID();

    private static TownState.VillagerData<MCHeldItem> saved(UUID uuid) {
        return new TownState.VillagerData<>(0, 0, 0, null, uuid);
    }

    private static List<UUID> late(List<UUID> saved, Set<UUID> loaded) {
        return late(saved, loaded, Set.of());
    }

    private static List<UUID> late(List<UUID> saved, Set<UUID> loaded, Set<UUID> respawning) {
        return LateVillagers.notLoaded(saved.stream().map(LateVillagersTest::saved).toList(), loaded, respawning)
                .stream().map(v -> v.uuid).toList();
    }

    @Test
    void aSavedVillagerThatIsNotLoaded_isLate_soItIsBroughtHomeInsteadOfDroppedFromTheTown() {
        assertEquals(List.of(A), late(List.of(A), Set.of()));
    }

    @Test
    void aLoadedVillager_isNotLate_soTheWakeDoesNotSpawnASecondBody() {
        assertEquals(List.of(), late(List.of(A, B), Set.of(A, B)));
    }

    // A newcomer that arrived after the last save is loaded but has no record, so it has nothing to spawn from.
    @Test
    void ofAMixedTown_onlyTheUnloadedSavedVillagersAreLate_soEachVillagerEndsUpWithOneBody() {
        assertEquals(List.of(A, C), late(List.of(A, B, C), Set.of(B, NEWCOMER)));
    }

    // A relocation copies every never-absorbed villager into a journal and respawns the whole roster.
    @Test
    void aVillagerWithAJournalWaiting_isNotLate_becauseItsRespawnBringsItBackAndASecondBodyWouldBeDiscarded() {
        assertEquals(List.of(B), late(List.of(A, B), Set.of(), Set.of(A)));
    }
}
