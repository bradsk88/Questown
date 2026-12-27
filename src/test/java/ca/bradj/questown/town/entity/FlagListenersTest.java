package ca.bradj.questown.town.entity;

import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FlagListenersTest {

    private static final UUID A = UUID.randomUUID();
    private static final UUID B = UUID.randomUUID();
    private static final UUID C = UUID.randomUUID();

    @Test
    void mostRecentFirst_andARepeatMovesToTheFront() {
        FlagListeners l = new FlagListeners();
        l.interacted(A, 5);
        l.interacted(B, 5);
        l.interacted(A, 5);

        assertEquals(List.of(A, B), l.recipients(5));
    }

    @Test
    void theOldestDropsOff_pastTheLimit() {
        FlagListeners l = new FlagListeners();
        l.interacted(A, 2);
        l.interacted(B, 2);
        l.interacted(C, 2);

        assertEquals(List.of(C, B), l.recipients(2));
    }

    @Test
    void aLimitLoweredAfterSaving_sendsToFewer() {
        FlagListeners l = new FlagListeners();
        l.interacted(A, 5);
        l.interacted(B, 5);
        l.interacted(C, 5);

        assertEquals(List.of(C), l.recipients(1));
    }

    @Test
    void optingOut_leavesTheList_andHoldsNoPlace() {
        FlagListeners l = new FlagListeners();
        l.interacted(A, 2);
        l.interacted(B, 2);
        l.setOptedOut(B, true, 2);
        l.interacted(B, 2);
        l.interacted(C, 2);

        assertEquals(List.of(C, A), l.recipients(2));
    }

    @Test
    void optingBackIn_joinsAtTheFront() {
        FlagListeners l = new FlagListeners();
        l.interacted(A, 5);
        l.setOptedOut(A, true, 5);
        l.interacted(B, 5);
        l.setOptedOut(A, false, 5);

        assertEquals(List.of(A, B), l.recipients(5));
    }

    @Test
    void listAndOptOuts_surviveASaveAndLoad() {
        FlagListeners before = new FlagListeners();
        before.interacted(A, 5);
        before.interacted(B, 5);
        before.setOptedOut(C, true, 5);
        CompoundTag tag = new CompoundTag();
        before.save(tag);

        FlagListeners after = new FlagListeners();
        after.load(tag);

        assertEquals(List.of(B, A), after.recipients(5));
        assertTrue(after.isOptedOut(C));
    }

    @Test
    void aFlagSavedWithoutTheList_loadsWithNobodyListed() {
        FlagListeners l = new FlagListeners();

        l.load(new CompoundTag());

        assertEquals(List.of(), l.recipients(5));
    }
}
