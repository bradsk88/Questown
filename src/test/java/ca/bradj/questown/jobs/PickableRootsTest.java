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

        Assertions.assertEquals(expectedAccepted, pick.isPresent(), reason);
        pick.ifPresent(p -> Assertions.assertEquals(job(expectedJob), p.job()));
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

    @ParameterizedTest(name = "{0} at school={1}: {6}")
    @CsvSource({
            "cook, false, gatherer, '', false, true, a starter",
            "gatherer, false, gatherer, '', false, false, the current root",
            "baker, false, gatherer, baker, true, false, "
                    + "a school root on the starter tab",
            "random, false, gatherer, '', true, false, "
                    + "random on the starter tab",
            "random, true, gatherer, '', true, true, "
                    + "random while the school stands",
            "random, true, gatherer, miner, false, false, "
                    + "the school is gone",
            "miner, true, gatherer, miner, true, true, a discovered root",
            "baker, true, gatherer, miner, true, false, "
                    + "an undiscovered root",
            "hunter, true, gatherer, miner, true, false, "
                    + "a starter at the school",
            "school, true, gatherer, miner, true, false, "
                    + "the old school token",
    })
    void isOffered_checksTheTabThePickCameFrom(
            String root,
            boolean atSchool,
            String current,
            String discovered,
            boolean townHasSchool,
            boolean expected,
            String reason
    ) {
        Assertions.assertEquals(
                expected,
                PickableRoots.isOffered(
                        root, atSchool, current, roots(discovered),
                        townHasSchool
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
    })
    void buttonRoots_listsEachButtonRootOnce(
            String discovered,
            String expectedRoots,
            String why
    ) {
        Assertions.assertEquals(
                roots(expectedRoots),
                PickableRoots.buttonRoots(roots(discovered))
        );
    }
}
