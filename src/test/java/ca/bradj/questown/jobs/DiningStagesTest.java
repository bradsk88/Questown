package ca.bradj.questown.jobs;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

/** A hungry villager that just gave up on a diner goes to the next one. */
class DiningStagesTest {

    private static final String ROOT = "hunter";

    @Test
    void fromWork_startsTheTableDiner_whenTheTownHasADiningRoom() {
        Assertions.assertEquals(new JobID(ROOT, "dining"), DiningStages.next(new JobID(ROOT, "sword"), true));
    }

    @Test
    void fromWork_startsTheNoTableDiner_withoutADiningRoom() {
        Assertions.assertEquals(new JobID(ROOT, "dining_no_table"), DiningStages.next(new JobID(ROOT, "sword"), false));
    }

    @Test
    void stillHungryAfterTheTable_triesWithoutATable() {
        Assertions.assertEquals(new JobID(ROOT, "dining_no_table"), DiningStages.next(new JobID(ROOT, "dining"), true));
    }

    @Test
    void stillHungryAfterNoTable_triesRawFood() {
        Assertions.assertEquals(new JobID(ROOT, "dining_raw_food"), DiningStages.next(new JobID(ROOT, "dining_no_table"), false));
    }

    @Test
    void stillHungryAfterRawFood_stopsTryingToEat() {
        Assertions.assertNull(DiningStages.next(new JobID(ROOT, "dining_raw_food"), false));
    }

    @Test
    void theThreeDinersAreDiners_workIsNot() {
        Assertions.assertTrue(DiningStages.isDiner(new JobID(ROOT, "dining")));
        Assertions.assertTrue(DiningStages.isDiner(new JobID(ROOT, "dining_no_table")));
        Assertions.assertTrue(DiningStages.isDiner(new JobID(ROOT, "dining_raw_food")));
        Assertions.assertFalse(DiningStages.isDiner(new JobID(ROOT, "sword")));
        Assertions.assertFalse(DiningStages.isDiner(new JobID(ROOT, "downtime")));
    }

    /** Moving down a diner runs before the downtime check, or raw food would never be reached. */
    @Test
    void downtimeMustNotInterruptAHungryDiner() {
        Assertions.assertFalse(DiningStages.downtimeMayInterrupt(new JobID(ROOT, "dining_no_table"), true));
        Assertions.assertFalse(DiningStages.downtimeMayInterrupt(new JobID(ROOT, "dining"), true));
    }

    @Test
    void fedVillager_startsNoDiner() {
        Assertions.assertNull(DiningStages.nextIfHungry(
                new JobID(ROOT, "sword"), false, false, () -> true
        ));
    }

    @Test
    void hungryVillager_startsTheTableDiner_whenTheTownHasADiningRoom() {
        Assertions.assertEquals(
                new JobID(ROOT, "dining"),
                DiningStages.nextIfHungry(
                        new JobID(ROOT, "sword"), true, false, () -> true
                )
        );
    }

    @Test
    void hungryVillager_startsNoDiner_rightAfterGivingUpOnDining() {
        Assertions.assertNull(DiningStages.nextIfHungry(
                new JobID(ROOT, "sword"), true, true, () -> true
        ));
    }

    @Test
    void stillHungryAfterTheTable_nextIfHungryTriesWithoutATable() {
        Assertions.assertEquals(
                new JobID(ROOT, "dining_no_table"),
                DiningStages.nextIfHungry(
                        new JobID(ROOT, "dining"), true, false, () -> true
                )
        );
    }

    @Test
    void fedDiner_hasFinishedEating() {
        Assertions.assertTrue(DiningStages.finishedEating(
                new JobID(ROOT, "dining_no_table"), false
        ));
    }

    @Test
    void hungryDiner_hasNotFinishedEating() {
        Assertions.assertFalse(DiningStages.finishedEating(
                new JobID(ROOT, "dining_no_table"), true
        ));
    }

    @Test
    void fedWorker_isNotAFinishedDiner_becauseItNeverDined() {
        Assertions.assertFalse(DiningStages.finishedEating(
                new JobID(ROOT, "sword"), false
        ));
    }

    @Test
    void downtimeMayInterruptWork_orADinerThatAte() {
        Assertions.assertTrue(DiningStages.downtimeMayInterrupt(new JobID(ROOT, "sword"), true));
        Assertions.assertTrue(DiningStages.downtimeMayInterrupt(new JobID(ROOT, "dining_no_table"), false));
    }
}
