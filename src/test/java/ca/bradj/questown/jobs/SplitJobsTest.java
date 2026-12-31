package ca.bradj.questown.jobs;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.List;
import java.util.stream.Stream;

class SplitJobsTest {

    private static final JobID COOK_FISH = new JobID("cook", "fish");
    private static final JobID COOK_COD = new JobID("cook", "cod");
    private static final JobID COOK_SALMON = new JobID("cook", "salmon");
    private static final JobID COOK_MUTTON = new JobID("cook", "mutton");

    static Stream<Arguments> unlockedJobsBeforeAndAfter() {
        return Stream.of(
                Arguments.of(
                        "a saved cook/fish keeps the skill as cod and salmon",
                        List.of(COOK_MUTTON, COOK_FISH),
                        List.of(COOK_MUTTON, COOK_COD, COOK_SALMON)
                ),
                Arguments.of(
                        "a replacement already unlocked is not listed twice",
                        List.of(COOK_SALMON, COOK_FISH),
                        List.of(COOK_SALMON, COOK_COD)
                ),
                Arguments.of(
                        "jobs that were never split stay as they are",
                        List.of(COOK_MUTTON, COOK_COD),
                        List.of(COOK_MUTTON, COOK_COD)
                )
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("unlockedJobsBeforeAndAfter")
    void withReplacements_swapsSplitJobsForTheirReplacements(
            String reason,
            List<JobID> saved,
            List<JobID> expected
    ) {
        Assertions.assertEquals(expected, SplitJobs.withReplacements(saved));
    }
}
