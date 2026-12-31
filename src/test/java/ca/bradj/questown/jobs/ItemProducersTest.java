package ca.bradj.questown.jobs;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ItemProducersTest {

    private static final JobID SWORD_QUARTER_DAY =
            new JobID("hunter", "sword");
    private static final JobID SWORD_HALF_DAY =
            new JobID("hunter", "sword_half_day");
    private static final JobID TANNER = new JobID("crafter", "tanner");

    static Stream<Arguments> producers() {
        return Stream.of(
                Arguments.of(
                        "no job is known to make it, so the villager skill"
                                + " that produces it is the player's lead",
                        List.of(),
                        List.of(SWORD_QUARTER_DAY, SWORD_HALF_DAY),
                        Set.of(SWORD_HALF_DAY),
                        List.of(SWORD_HALF_DAY)
                ),
                Arguments.of(
                        "nothing makes it, so the screen has no card",
                        List.of(),
                        List.of(SWORD_QUARTER_DAY, SWORD_HALF_DAY),
                        Set.of(),
                        List.of()
                ),
                Arguments.of(
                        "jobs already making it lead,"
                                + " so they come before skills",
                        List.of(TANNER),
                        List.of(SWORD_HALF_DAY),
                        Set.of(TANNER, SWORD_HALF_DAY),
                        List.of(TANNER, SWORD_HALF_DAY)
                ),
                Arguments.of(
                        "a skill also known to make it,"
                                + " so it gets one card, not two",
                        List.of(SWORD_HALF_DAY),
                        List.of(SWORD_HALF_DAY),
                        Set.of(SWORD_HALF_DAY),
                        List.of(SWORD_HALF_DAY)
                ),
                Arguments.of(
                        "the town has seen the job make it,"
                                + " so it stays without its skill details",
                        List.of(TANNER),
                        List.of(),
                        Set.of(),
                        List.of(TANNER)
                )
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("producers")
    void toShow_listsKnownProducersThenSkillsThatProduceTheItem(
            String why,
            List<JobID> knownProducers,
            List<JobID> villagerSkills,
            Set<JobID> skillsProducingItem,
            List<JobID> expected
    ) {
        List<JobID> shown = ItemProducers.toShow(
                knownProducers, villagerSkills, skillsProducingItem::contains
        );
        assertEquals(expected, shown);
    }
}
