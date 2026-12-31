package ca.bradj.questown.jobs;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

class PickableRootsTest {

    private static final List<JobID> REGISTERED = List.of(
            new JobID("hunter", "hunter"),
            new JobID("gatherer", "gather"),
            new JobID("baker", "bread")
    );

    private static final List<String> REGISTERED_ROOTS = List.of(
            "hunter", "gatherer", "cook", "baker", "miner", "crafter"
    );

    private static List<String> roots(String spaced) {
        if (spaced.isEmpty()) {
            return List.of();
        }
        return Arrays.asList(spaced.split(" "));
    }

    @ParameterizedTest
    @CsvSource({
            "hunter, hunter",
            "gatherer, gatherer",
            "baker, baker",
            "cook, ''",
            "'', ''",
            "Hunter, ''",
    })
    void find_resolvesAnyRegisteredRoot(
            String root,
            String expectedRoot
    ) {
        Optional<JobID> found = PickableRoots.find(root, REGISTERED);

        Assertions.assertEquals(
                expectedRoot,
                found.map(JobID::rootId).orElse("")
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

    @ParameterizedTest
    @CsvSource({
            "cook, gatherer, true",
            "hunter, gatherer, true",
            "gatherer, gatherer, false",
            "baker, gatherer, false",
            "random, gatherer, false",
    })
    void canPickStarter_takesABaseRootOtherThanTheCurrentOne(
            String root,
            String current,
            boolean expected
    ) {
        Assertions.assertEquals(
                expected,
                PickableRoots.canPickStarter(root, current)
        );
    }

    @ParameterizedTest
    @CsvSource({
            "miner baker, gatherer, miner baker",
            "miner hunter cook, gatherer, miner",
            "miner baker, miner, baker",
            "miner fisher, gatherer, miner",
            "baker miner baker, gatherer, baker miner",
            "'', gatherer, ''",
    })
    void discoveredAtSchool_keepsRegisteredNonStarterRootsInOrder(
            String discovered,
            String current,
            String expected
    ) {
        Assertions.assertEquals(
                roots(expected),
                PickableRoots.discoveredAtSchool(
                        roots(discovered), REGISTERED_ROOTS, current
                )
        );
    }

    @ParameterizedTest
    @CsvSource({
            "miner baker, miner baker random",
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

    @ParameterizedTest
    @CsvSource({
            "random, '', true, true",
            "random, miner, false, false",
            "miner, miner, true, true",
            "miner, miner, false, false",
            "baker, miner, true, false",
            "hunter, miner, true, false",
            "school, miner, true, false",
    })
    void canPickAtSchool_takesASchoolButtonWhileTheSchoolStands(
            String root,
            String discovered,
            boolean townHasSchool,
            boolean expected
    ) {
        Assertions.assertEquals(
                expected,
                PickableRoots.canPickAtSchool(
                        root, roots(discovered), townHasSchool
                )
        );
    }
}
