package ca.bradj.questown.jobs;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static ca.bradj.questown.RootsCsv.job;
import static ca.bradj.questown.RootsCsv.jobs;
import static ca.bradj.questown.RootsCsv.roots;

class JobChangeDecisionTest {

    @ParameterizedTest(name = "{0}: {5}")
    @CsvSource({
            "hunter/hunter, hunter/sword, false, hunter/sword, true, "
                    + "the quest's job, at once",
            "cook/cook, hunter/sword, false, cook/cook, false, "
                    + "no quest wants the cook",
            "cook/cook, hunter/sword, true, cook/cook, true, "
                    + "creative starts every pick now",
            "miner/miner, hunter/sword miner/coal, false, miner/coal, true, "
                    + "the matching quest among several",
            "cook/cook, '', false, cook/cook, false, no open quest",
            "'', hunter/sword, false, '', false, "
                    + "a random roll waits for morning",
            "'', hunter/sword, true, '', true, "
                    + "a random roll in creative",
    })
    void aPickAnOnboardingQuestWantsTakesItsJobAndStartsNow(
            String picked,
            String onboardingJobs,
            boolean creative,
            String expectedJob,
            boolean expectedNow,
            String reason
    ) {
        JobChangeDecision d = JobChangeDecision.of(
                job(picked), jobs(onboardingJobs), creative
        );

        Assertions.assertEquals(job(expectedJob), d.job(), reason);
        Assertions.assertEquals(expectedNow, d.startsNow(), reason);
    }

    @ParameterizedTest
    @CsvSource({
            "hunter/sword, hunter",
            "hunter/sword miner/coal, hunter miner",
            "hunter/sword hunter/bow, hunter",
            "'', ''",
    })
    void startingNow_isEachOnboardingJobsRootOnce(
            String onboardingJobs,
            String expected
    ) {
        Assertions.assertEquals(
                roots(expected),
                JobChangeDecision.startingNow(jobs(onboardingJobs))
        );
    }
}
