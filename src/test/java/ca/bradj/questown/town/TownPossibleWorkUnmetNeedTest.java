package ca.bradj.questown.town;

import ca.bradj.questown.jobs.JobID;
import ca.bradj.questown.jobs.declarative.DowntimeWork;
import ca.bradj.questown.jobs.production.ProductionStatus;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class TownPossibleWorkUnmetNeedTest {

    @Test
    void relaxingVillager_showsNoUnmetNeed() {
        Assertions.assertFalse(TownPossibleWork.showsUnmetNeed(DowntimeWork.getIdFor(new JobID("cook", "mutton")), ProductionStatus.NO_SUPPLIES));
    }

    @Test
    void seekingWork_showsItsUnmetNeed() {
        Assertions.assertTrue(TownPossibleWork.showsUnmetNeed(new JobID("cook", "seeking_work"), ProductionStatus.IDLE));
    }

    @Test
    void workingVillager_showsNoUnmetNeed() {
        Assertions.assertFalse(TownPossibleWork.showsUnmetNeed(new JobID("cook", "porkchop"), ProductionStatus.GOING_TO_JOB));
    }

    /** A farmer stuck for supplies says so. */
    @Test
    void villagerStuckForSupplies_showsItsUnmetNeed() {
        Assertions.assertTrue(TownPossibleWork.showsUnmetNeed(new JobID("farmer", "harvest_wheat"), ProductionStatus.NO_SUPPLIES));
    }

    @Test
    void eatingVillager_showsNoUnmetNeed() {
        Assertions.assertFalse(TownPossibleWork.showsUnmetNeed(new JobID("cook", "dining_no_table"), ProductionStatus.NO_SUPPLIES));
    }

    /** The board hands a stuck cook the same job again; its first tick is IDLE, then NO_SUPPLIES. The bubble must not blink. */
    @Test
    void freshJobStillIdle_keepsShownNeed() {
        Assertions.assertFalse(TownPossibleWork.clearsShownNeed(new JobID("cook", "stock_ingredients"), ProductionStatus.IDLE, 1));
    }

    /** A job that stays IDLE isn't stuck, so an old bubble doesn't linger. */
    @Test
    void jobIdlePastGrace_clearsShownNeed() {
        Assertions.assertTrue(TownPossibleWork.clearsShownNeed(new JobID("cook", "stock_ingredients"), ProductionStatus.IDLE, TownPossibleWork.IDLE_GRACE_TICKS));
    }

    @Test
    void jobPastIdleAndWorking_clearsShownNeed() {
        Assertions.assertTrue(TownPossibleWork.clearsShownNeed(new JobID("cook", "stock_ingredients"), ProductionStatus.GOING_TO_JOB, 0));
    }

    @Test
    void jobStuckForSupplies_keepsShownNeed() {
        Assertions.assertFalse(TownPossibleWork.clearsShownNeed(new JobID("cook", "stock_ingredients"), ProductionStatus.NO_SUPPLIES, 0));
    }

    @Test
    void relaxingVillagerWhileIdle_clearsShownNeed() {
        Assertions.assertTrue(TownPossibleWork.clearsShownNeed(DowntimeWork.getIdFor(new JobID("cook", "mutton")), ProductionStatus.IDLE, 0));
    }

    @Test
    void eatingVillagerWhileIdle_clearsShownNeed() {
        Assertions.assertTrue(TownPossibleWork.clearsShownNeed(new JobID("cook", "dining_no_table"), ProductionStatus.IDLE, 0));
    }
}
