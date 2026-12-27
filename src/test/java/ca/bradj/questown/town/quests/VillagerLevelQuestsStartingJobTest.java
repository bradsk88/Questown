package ca.bradj.questown.town.quests;

import ca.bradj.questown.jobs.JobID;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** A level card's picture comes from the job its root starts with. */
class VillagerLevelQuestsStartingJobTest {

    private static final JobID STICK = new JobID("crafter", "stick");
    private static final JobID BOWL = new JobID("crafter", "bowl");
    private static final JobID WOODEN_SHOVEL = new JobID("crafter", "wooden_shovel");
    private static final JobID BOOTS = new JobID("armorer", "boots");
    private static final JobID HELMET = new JobID("armorer", "helmet");
    private static final JobID GATHER = new JobID("gatherer", "gather");

    private static final Map<JobID, JobID> PARENTS = Map.of(
            BOWL, STICK,
            WOODEN_SHOVEL, STICK,
            BOOTS, STICK,
            HELMET, STICK
    );
    private static final List<JobID> JOBS = List.of(WOODEN_SHOVEL, BOWL, STICK, HELMET, BOOTS, GATHER);

    @Test
    void theRootsParentlessJob_isTheStart() {
        assertEquals(Optional.of(STICK), VillagerLevelQuests.startingJob("crafter", JOBS, PARENTS::get));
    }

    @Test
    void jobsHangingOffAnotherRoot_allStart_firstByIdWins() {
        assertEquals(Optional.of(BOOTS), VillagerLevelQuests.startingJob("armorer", JOBS, PARENTS::get));
    }

    @Test
    void anUnknownRoot_hasNoStart() {
        assertEquals(Optional.empty(), VillagerLevelQuests.startingJob("baker", JOBS, PARENTS::get));
    }
}
