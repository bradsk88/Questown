package ca.bradj.questown.town;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class TownPossibleWorkStartableTest {

    @Test
    void slotNotReady_isNotStartable() {
        // cook/fuel on a furnace that already holds fuel: nothing missing, but nothing to do.
        Assertions.assertFalse(TownPossibleWork.JobFacts.slotNotReady("fuel slot full").startableNow());
    }

    @Test
    void nothingBlocked_isStartable() {
        TownPossibleWork.JobFacts f = new TownPossibleWork.JobFacts(2, "ready", true, null, -1, null, null);
        Assertions.assertTrue(f.startableNow());
    }

    @Test
    void blockedState_isNotStartable() {
        TownPossibleWork.JobFacts f = new TownPossibleWork.JobFacts(0, "no coal", true, null, 0, "coal", null);
        Assertions.assertFalse(f.startableNow());
    }
}
