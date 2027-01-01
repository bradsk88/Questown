package ca.bradj.questown.jobs;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;
import java.util.Optional;

import static ca.bradj.questown.RootsCsv.job;
import static ca.bradj.questown.RootsCsv.roots;

class PickableRootsTest {

    private static final List<JobID> REGISTERED = List.of(
            new JobID("hunter", "hunter"),
            new JobID("gatherer", "gather"),
            new JobID("baker", "bread")
    );

    @ParameterizedTest(name = "{0}: {3}")
    @CsvSource({
            "hunter, true, hunter/hunter, a registered starter",
            "baker, true, baker/bread, a registered school root",
            "random, true, '', the random button picks no job",
            "cook, false, '', an unregistered root",
            "'', false, '', an empty root",
            "Hunter, false, '', ids are case-sensitive",
    })
    void resolve_acceptsRandomOrARegisteredRoot(
            String root,
            boolean expectedAccepted,
            String expectedJob,
            String reason
    ) {
        Optional<PickableRoots.Pick> pick =
                PickableRoots.resolve(root, REGISTERED);

        Optional<Optional<JobID>> expected = expectedAccepted
                ? Optional.of(job(expectedJob))
                : Optional.empty();
        Assertions.assertEquals(
                expected, pick.map(PickableRoots.Pick::job), reason
        );
    }

    @ParameterizedTest
    @CsvSource({
            "gatherer, hunter cook",
            "baker, hunter gatherer cook",
            "cook, hunter gatherer",
    })
    void starters_areTheBaseThreeExceptTheCurrentRoot(
            String current,
            String expected
    ) {
        Assertions.assertEquals(
                roots(expected),
                PickableRoots.starters(current)
        );
    }

    @ParameterizedTest(name = "{0} with current {1}: {3}")
    @CsvSource({
            "hunter, gatherer, true, another starter",
            "gatherer, gatherer, false, the current root",
            "miner, gatherer, false, a school root",
            "school, gatherer, false, 'school' is no longer a root",
    })
    void canPickStarter_onlyAStarterOtherThanTheCurrentRoot(
            String root,
            String current,
            boolean expected,
            String reason
    ) {
        Assertions.assertEquals(
                expected, PickableRoots.canPickStarter(root, current), reason
        );
    }

    @ParameterizedTest(name = "{0} with discovered {1}: {4}")
    @CsvSource({
            "miner, miner baker, true, true, a discovered root",
            "random, '', true, true, the random button",
            "miner, miner, false, false, the school was broken",
            "hunter, miner, true, false, a starter is not a school root",
            "school, miner, true, false, 'school' is no longer a root",
    })
    void canPickAtSchool_onlyItsButtonsWhileTheSchoolStands(
            String root,
            String discovered,
            boolean townHasSchool,
            boolean expected,
            String reason
    ) {
        Assertions.assertEquals(
                expected,
                PickableRoots.canPickAtSchool(
                        root, roots(discovered), townHasSchool
                ),
                reason
        );
    }

    @ParameterizedTest(name = "{0} with current {1}: {3}")
    @CsvSource({
            "miner baker, gatherer, miner baker, kept in discovery order",
            "miner hunter cook, gatherer, miner, starters are left out",
            "miner baker, miner, baker, the current root is left out",
            "miner fisher, gatherer, miner, unregistered roots are left out",
            "baker miner baker, gatherer, baker miner, each root once",
            "'', gatherer, '', nothing discovered",
    })
    void discoveredAtSchool_keepsRegisteredNonStarterRoots(
            String discovered,
            String current,
            String expected,
            String reason
    ) {
        List<String> registered = List.of(
                "hunter", "gatherer", "cook", "baker", "miner", "crafter"
        );

        Assertions.assertEquals(
                roots(expected),
                PickableRoots.discoveredAtSchool(
                        roots(discovered), registered, current
                ),
                reason
        );
    }

    @ParameterizedTest
    @CsvSource({
            "miner baker, miner baker random",
            "miner, miner random",
            "'', random",
    })
    void atSchool_isEachDiscoveredRootThenRandom(
            String discovered,
            String expected
    ) {
        Assertions.assertEquals(
                roots(expected),
                PickableRoots.atSchool(roots(discovered))
        );
    }

    @ParameterizedTest(name = "{2}")
    @CsvSource({
            "'', 'hunter gatherer cook', with no school only the starters",
            "'miner baker', 'hunter gatherer cook miner baker',"
                    + " a school's discovered roots come after the starters",
            "'cook miner', 'hunter gatherer cook miner',"
                    + " a discovered starter is not repeated",
    })
    void buttonRoots_listsEachButtonRootOnce(
            String discovered,
            String expectedRoots,
            String why
    ) {
        Assertions.assertEquals(
                roots(expectedRoots),
                PickableRoots.buttonRoots(roots(discovered)),
                why
        );
    }
}
