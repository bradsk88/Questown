package ca.bradj.questown.gui;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.List;

/** While not working, the villager's missing item replaces the second line and the needs row. */
class StatusNeedLineTest {

    @Test
    void notWorking_needReplacesTheSecondLine() {
        Assertions.assertEquals(
                List.of("Hunter is looking for supplies.", "They need Swords to work."),
                StatusNeedLine.lines(
                        List.of("Hunter is looking for supplies.", "They will search in room chests."),
                        "They need Swords to work.", false)
        );
    }

    @Test
    void notWorking_singleLineGetsTheNeedAppended() {
        Assertions.assertEquals(
                List.of("Hunter is relaxing.", "They need Swords to work."),
                StatusNeedLine.lines(List.of("Hunter is relaxing."), "They need Swords to work.", false)
        );
        Assertions.assertEquals(
                List.of("They need Swords to work."),
                StatusNeedLine.lines(List.of(), "They need Swords to work.", false)
        );
    }

    @Test
    void working_orNoNeed_leavesTheLinesAlone() {
        List<String> base = List.of("Cook is working.", "Line two.");
        Assertions.assertEquals(base, StatusNeedLine.lines(base, "They need Coal to work.", true));
        Assertions.assertEquals(base, StatusNeedLine.lines(base, null, false));
    }

    @Test
    void needsRow_showsTheUnmetItemOnlyWhenNotWorking() {
        Assertions.assertEquals(List.of("sword"), StatusNeedLine.neededItems(List.of("job_board"), "sword", false));
        Assertions.assertEquals(List.of("beef"), StatusNeedLine.neededItems(List.of("beef"), "coal", true));
        Assertions.assertEquals(List.of("job_board"), StatusNeedLine.neededItems(List.of("job_board"), null, false));
    }

    @Test
    void aDiner_keepsItsOwnLines() {
        Assertions.assertTrue(StatusNeedLine.keepsOwnLines(false, true, true));
    }

    @Test
    void realWork_keepsItsOwnLines() {
        Assertions.assertTrue(StatusNeedLine.keepsOwnLines(true, false, false));
    }

    @Test
    void anIdleVillager_showsTheNeedLine() {
        Assertions.assertFalse(StatusNeedLine.keepsOwnLines(false, false, false));
    }

    @Test
    void downtimeAtTheJobBoard_givesWayToTheWorksBlocker() {
        boolean keep = StatusNeedLine.keepsOwnLines(true, true, false);
        List<String> needed = StatusNeedLine.neededItems(List.of("job_board"), "coal", keep);

        Assertions.assertFalse(keep);
        Assertions.assertEquals(List.of("coal"), needed);
    }

    @Test
    void awayOnATimedTrip_countsAsWorking() {
        Assertions.assertTrue(StatusNeedLine.isWorking(ca.bradj.questown.jobs.production.ProductionStatus.WAITING_FOR_TIMED_STATE));
        Assertions.assertFalse(StatusNeedLine.isWorking(ca.bradj.questown.jobs.production.ProductionStatus.IDLE));
    }

    private static final ca.bradj.questown.jobs.JobID BEEF = new ca.bradj.questown.jobs.JobID("cook", "beef");
    private static final ca.bradj.questown.jobs.JobID PORK = new ca.bradj.questown.jobs.JobID("cook", "porkchop");
    private static final ca.bradj.questown.jobs.JobID MUTTON = new ca.bradj.questown.jobs.JobID("cook", "mutton");

    @Test
    void lockedSkill_namesALockedSkillWhoseSuppliesAreStored() {
        // Mutton is unlocked; beef is stored but locked; pork is locked with nothing stored.
        Assertions.assertEquals(
                java.util.Optional.of(BEEF),
                StatusNeedLine.lockedSkill(List.of(MUTTON, BEEF, PORK), MUTTON::equals, java.util.Set.of(MUTTON, BEEF))
        );
    }

    @Test
    void lockedSkill_noneWhenOnlyUnlockedSkillsCanRun() {
        Assertions.assertEquals(
                java.util.Optional.empty(),
                StatusNeedLine.lockedSkill(List.of(MUTTON, PORK), MUTTON::equals, java.util.Set.of(MUTTON))
        );
    }
}
