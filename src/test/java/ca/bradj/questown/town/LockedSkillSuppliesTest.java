package ca.bradj.questown.town;

import ca.bradj.questown.jobs.JobID;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

class LockedSkillSuppliesTest {

    private static final JobID BEEF = new JobID("cook", "beef");
    private static final JobID PORK = new JobID("cook", "porkchop");
    private static final JobID MUTTON = new JobID("cook", "mutton");

    @Test
    void lockedSkillWithSuppliesStored_isStocked() {
        // Mutton is unlocked; beef is locked with its supplies stored; pork is locked with nothing stored.
        Assertions.assertEquals(
                Set.of(BEEF),
                LockedSkillSupplies.stocked(List.of(MUTTON, BEEF, PORK), MUTTON::equals, Set.of(MUTTON, BEEF)::contains)
        );
    }

    @Test
    void unlockedSkillThatCanRun_isNotStocked() {
        Assertions.assertEquals(
                Set.of(),
                LockedSkillSupplies.stocked(List.of(MUTTON, PORK), MUTTON::equals, Set.of(MUTTON)::contains)
        );
    }
}
