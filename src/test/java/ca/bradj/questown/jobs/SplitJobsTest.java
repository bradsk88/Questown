package ca.bradj.questown.jobs;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.List;

class SplitJobsTest {

    private static final JobID COOK_FISH = new JobID("cook", "fish");
    private static final JobID COOK_COD = new JobID("cook", "cod");
    private static final JobID COOK_SALMON = new JobID("cook", "salmon");
    private static final JobID COOK_MUTTON = new JobID("cook", "mutton");

    @Test
    void cookFish_becomesCodAndSalmon() {
        List<JobID> unlocked = SplitJobs.withReplacements(
                List.of(COOK_MUTTON, COOK_FISH)
        );

        Assertions.assertEquals(
                List.of(COOK_MUTTON, COOK_COD, COOK_SALMON),
                unlocked
        );
    }

    @Test
    void cookFishBesideAReplacement_keepsOneOfEach() {
        List<JobID> unlocked = SplitJobs.withReplacements(
                List.of(COOK_SALMON, COOK_FISH)
        );

        Assertions.assertEquals(List.of(COOK_SALMON, COOK_COD), unlocked);
    }

    @Test
    void jobsThatWereNotSplit_stayAsTheyAre() {
        List<JobID> unlocked = SplitJobs.withReplacements(
                List.of(COOK_MUTTON, COOK_COD)
        );

        Assertions.assertEquals(List.of(COOK_MUTTON, COOK_COD), unlocked);
    }
}
