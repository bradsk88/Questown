package ca.bradj.questown.mobs.visitor;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class NeedHoldTest {

    @Test
    void aNeedNeverShown_clearsAtOnce() {
        NeedHold hold = new NeedHold();

        Assertions.assertTrue(hold.mayClear(100, false));
    }

    @Test
    void aClearRightAfterTheNeedWasShown_waits() {
        NeedHold hold = new NeedHold();
        hold.shown(100);

        Assertions.assertFalse(hold.mayClear(101, false));
    }

    @Test
    void aClearAfterTheHold_happensAtOnce() {
        NeedHold hold = new NeedHold();
        hold.shown(100);

        Assertions.assertTrue(hold.mayClear(100 + NeedHold.HOLD_TICKS, false));
    }

    @Test
    void aWorkingVillager_clearsAtOnceDuringTheHold() {
        NeedHold hold = new NeedHold();
        hold.shown(100);

        Assertions.assertTrue(hold.mayClear(101, true));
    }

    @Test
    void aClearThatWaited_isDueOnceTheHoldEnds() {
        NeedHold hold = new NeedHold();
        hold.shown(100);
        hold.mayClear(101, false);

        Assertions.assertFalse(hold.clearDue(100 + NeedHold.HOLD_TICKS - 1, false));
        Assertions.assertTrue(hold.clearDue(100 + NeedHold.HOLD_TICKS, false));
    }

    @Test
    void aClearThatWaited_isDueWhenTheVillagerStartsWorking() {
        NeedHold hold = new NeedHold();
        hold.shown(100);
        hold.mayClear(101, false);

        Assertions.assertTrue(hold.clearDue(102, true));
    }

    @Test
    void theNeedShownAgain_cancelsTheWaitingClear() {
        NeedHold hold = new NeedHold();
        hold.shown(100);
        hold.mayClear(101, false);
        hold.shown(500);

        Assertions.assertFalse(hold.clearDue(100 + NeedHold.HOLD_TICKS, false));
    }

    /** The storage-blocked miner in the 2026-12-17 playtest: 50 s of NO_SPACE, then 50 s looking for work, again and again. */
    @Test
    void aNeedShownEvery100Seconds_neverClears() {
        NeedHold hold = new NeedHold();
        for (long cycle = 0; cycle < 5; cycle++) {
            long start = cycle * 2000;
            for (long t = start; t < start + 1000; t++) {
                hold.shown(t);
            }
            for (long t = start + 1000; t < start + 2000; t++) {
                Assertions.assertFalse(hold.mayClear(t, false), "cleared at tick " + t);
            }
        }
    }

    @Test
    void aRestingVillager_clearsAnItemOrRoomBubbleAtOnce() {
        Assertions.assertTrue(NeedHold.clearsAtOnce(TownieNeed.UNMET_ITEM, true, false));
        Assertions.assertTrue(NeedHold.clearsAtOnce(TownieNeed.MISSING_ROOM, true, false));
    }

    @Test
    void aRestingVillager_keepsAStorageBubble() {
        // A storage-blocked miner starting downtime: its first tick isn't NO_SPACE, but the bubble must not blink.
        Assertions.assertFalse(NeedHold.clearsAtOnce(TownieNeed.NO_STORAGE, true, false));
        Assertions.assertFalse(NeedHold.clearsAtOnce(TownieNeed.NO_STORAGE, true, true));
    }

    @Test
    void aWorkingVillager_clearsAnyBubbleAtOnce() {
        Assertions.assertTrue(NeedHold.clearsAtOnce(TownieNeed.NO_STORAGE, false, true));
        Assertions.assertTrue(NeedHold.clearsAtOnce(TownieNeed.UNMET_ITEM, false, true));
    }

    @Test
    void aVillagerNeitherRestingNorWorking_isHeld() {
        Assertions.assertFalse(NeedHold.clearsAtOnce(TownieNeed.NO_STORAGE, false, false));
        Assertions.assertFalse(NeedHold.clearsAtOnce(TownieNeed.UNMET_ITEM, false, false));
    }

    @Test
    void nothingWaiting_noClearIsDue() {
        NeedHold hold = new NeedHold();

        Assertions.assertFalse(hold.clearDue(100, false));
    }

    @Test
    void aStorageBubble_clearsAtOnce_whenAChestHasRoomAgain() {
        Assertions.assertTrue(NeedHold.clearsAtOnce(TownieNeed.NO_STORAGE, false, false, true));
        Assertions.assertTrue(NeedHold.clearsAtOnce(TownieNeed.NO_STORAGE, true, false, true));
        Assertions.assertFalse(NeedHold.clearsAtOnce(TownieNeed.NO_STORAGE, false, false, false));
        // Room in storage says nothing about other needs.
        Assertions.assertFalse(NeedHold.clearsAtOnce(TownieNeed.UNMET_ITEM, false, false, true));
    }
}
