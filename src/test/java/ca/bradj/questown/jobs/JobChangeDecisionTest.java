package ca.bradj.questown.jobs;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

class JobChangeDecisionTest {

    private static Optional<JobID> job(String rootSlashJob) {
        if (rootSlashJob.isEmpty()) {
            return Optional.empty();
        }
        String[] parts = rootSlashJob.split("/");
        return Optional.of(new JobID(parts[0], parts[1]));
    }

    private static List<JobID> jobs(String spaced) {
        if (spaced.isEmpty()) {
            return List.of();
        }
        return Arrays.stream(spaced.split(" "))
                .map(j -> job(j).orElseThrow())
                .toList();
    }

    @ParameterizedTest
    @CsvSource({
            "hunter/hunter, hunter/sword, false, hunter/sword, true",
            "cook/cook, hunter/sword, false, cook/cook, false",
            "cook/cook, hunter/sword, true, cook/cook, true",
            "miner/miner, hunter/sword miner/coal, false, miner/coal, true",
            "cook/cook, '', false, cook/cook, false",
            "'', hunter/sword, false, '', false",
            "'', hunter/sword, true, '', true",
    })
    void aPickAnOnboardingQuestWantsTakesItsJobAndStartsNow(
            String picked,
            String onboardingJobs,
            boolean creative,
            String expectedJob,
            boolean expectedNow
    ) {
        JobChangeDecision d = JobChangeDecision.of(
                job(picked), jobs(onboardingJobs), creative
        );

        Assertions.assertEquals(job(expectedJob), d.job());
        Assertions.assertEquals(expectedNow, d.startsNow());
    }
}
