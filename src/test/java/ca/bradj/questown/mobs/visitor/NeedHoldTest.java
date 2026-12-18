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
    void nothingWaiting_noClearIsDue() {
        NeedHold hold = new NeedHold();

        Assertions.assertFalse(hold.clearDue(100, false));
    }
}
