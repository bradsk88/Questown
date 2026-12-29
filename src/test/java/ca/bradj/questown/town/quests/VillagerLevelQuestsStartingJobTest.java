package ca.bradj.questown.town.quests;

import ca.bradj.questown.jobs.JobID;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

class VillagerLevelQuestsStartingJobTest {

    private static final JobID STICK = new JobID("crafter", "stick");
    private static final JobID BOWL = new JobID("crafter", "bowl");
    private static final JobID WOODEN_SHOVEL =
            new JobID("crafter", "wooden_shovel");
    private static final JobID BOOTS = new JobID("armorer", "boots");
    private static final JobID HELMET = new JobID("armorer", "helmet");
    private static final JobID GATHER = new JobID("gatherer", "gather");

    private static final Map<JobID, JobID> PARENTS = Map.of(
            BOWL, STICK,
            WOODEN_SHOVEL, STICK,
            BOOTS, STICK,
            HELMET, STICK
    );
    private static final List<JobID> JOBS =
            List.of(WOODEN_SHOVEL, BOWL, STICK, HELMET, BOOTS, GATHER);

    static Stream<Arguments> roots() {
        return Stream.of(
                Arguments.of("crafter", Optional.of(STICK),
                        "the root's job with no parent is where it starts"),
                Arguments.of("armorer", Optional.of(BOOTS),
                        "every job hangs off another root, so the first by"
                                + " id is the start"),
                Arguments.of("baker", Optional.empty(),
                        "a root with no jobs has no start, so no picture")
        );
    }

    @ParameterizedTest(name = "{2}")
    @MethodSource("roots")
    void startingJob_picksTheLevelCardsJob(
            String root,
            Optional<JobID> expected,
            String why
    ) {
        assertEquals(
                expected,
                VillagerLevelQuests.startingJob(root, JOBS, PARENTS::get)
        );
    }
}
