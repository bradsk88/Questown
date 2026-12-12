package ca.bradj.questown.town.entity;

import net.minecraft.network.chat.contents.TranslatableContents;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

// "Villager N" numbers only go up, and a number is never reused.
class VillagerDisplayNumbersTest {

    private static final UUID A = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final UUID B = UUID.fromString("22222222-2222-2222-2222-222222222222");
    private static final UUID C = UUID.fromString("33333333-3333-3333-3333-333333333333");

    @Test
    void numbersAreAssignedInArrivalOrder() {
        VillagerDisplayNumbers n = new VillagerDisplayNumbers();
        assertEquals(1, n.assign(A));
        assertEquals(2, n.assign(B));
        assertEquals(3, n.assign(C));
        assertEquals(1, n.numberFor(A));
        assertEquals(0, n.numberFor(UUID.randomUUID()), "unassigned vuid has no number");
    }

    @Test
    void aRetiredNumberIsNeverReissued() {
        VillagerDisplayNumbers n = new VillagerDisplayNumbers();
        n.assign(A);
        n.assign(B);
        n.assign(C);
        n.retire(C);
        assertEquals(0, n.numberFor(C));
        UUID d = UUID.randomUUID();
        assertEquals(4, n.assign(d), "the next arrival gets 4, not the retired 3");
    }

    @Test
    void assignIsIdempotentForAKnownVuid() {
        VillagerDisplayNumbers n = new VillagerDisplayNumbers();
        assertEquals(1, n.assign(A));
        assertEquals(1, n.assign(A), "a reload re-registering the same townie keeps its number");
        assertEquals(2, n.assign(B), "the idempotent re-assign did not burn a number");
    }

    @Test
    void aVillagerStaysOnTheRosterUntilRetired_soUnloadingItsChunkDoesNotMakeItMissing() {
        VillagerDisplayNumbers n = new VillagerDisplayNumbers();
        assertFalse(n.has(A), "on the roster before arriving");
        n.assign(A);
        assertTrue(n.has(A), "off the roster after arriving");
        n.retire(A);
        assertFalse(n.has(A), "still on the roster after retiring");
        n.restore(Map.of(B, 2), 2);
        assertTrue(n.has(B), "off the roster after a restore");
    }

    @Test
    void restoreKeepsNumbersAndTheMonotonicHighWaterMark() {
        VillagerDisplayNumbers n = new VillagerDisplayNumbers();
        n.restore(Map.of(A, 1, B, 5), 5);
        assertEquals(1, n.numberFor(A));
        assertEquals(5, n.numberFor(B));
        assertEquals(6, n.assign(C), "continues past the restored high-water mark");

        // A stored number above the counter raises the counter.
        VillagerDisplayNumbers n2 = new VillagerDisplayNumbers();
        n2.restore(Map.of(A, 7), 3);
        assertEquals(8, n2.assign(B));
    }

    // The nameplate stays translatable, so a server can't save the raw key.
    @Test
    void theNameplateIsLeftForTheClientToTranslate() {
        var raw = VillagerDisplayNumbers.nameplate(3).getContents();
        assertTrue(raw instanceof TranslatableContents, "resolved to a literal: " + raw);
        var contents = (TranslatableContents) raw;
        assertEquals("menu.villager.name", contents.getKey());
        assertArrayEquals(new Object[]{3}, contents.getArgs());
    }
}
