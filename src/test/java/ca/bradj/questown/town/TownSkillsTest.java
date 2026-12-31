package ca.bradj.questown.town;

import ca.bradj.questown.jobs.JobID;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TownSkillsTest {

    private static final JobID CRAFTER = new JobID("crafter", "seeking_work");
    private static final JobID WOODEN_SWORD =
            new JobID("crafter", "wooden_sword");
    private static final JobID GATHER = new JobID("gatherer", "gather");

    static Stream<Arguments> villagers() {
        return Stream.of(
                Arguments.of(
                        "a skill unlocked on the current tree can be worked",
                        List.of(WOODEN_SWORD), Set.of(CRAFTER, WOODEN_SWORD)
                ),
                Arguments.of(
                        "a skill from the tree before a job change"
                                + " can't be worked now, so it is dropped",
                        List.of(WOODEN_SWORD, GATHER),
                        Set.of(CRAFTER, WOODEN_SWORD)
                ),
                Arguments.of(
                        "a villager with no unlocks still works its job",
                        List.of(), Set.of(CRAFTER)
                )
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("villagers")
    void workableSkills_keepOnlyTheCurrentTree(
            String why,
            List<JobID> unlocked,
            Set<JobID> expected
    ) {
        assertEquals(
                expected, TownSkills.workableSkills(CRAFTER, unlocked), why
        );
    }
}
