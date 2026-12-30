package ca.bradj.questown.jobs;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;
import java.util.Optional;

class PickableRootsTest {

    private static final List<JobID> REGISTERED = List.of(
            new JobID("hunter", "hunter"),
            new JobID("gatherer", "gather"),
            new JobID("baker", "bread")
    );

    @ParameterizedTest
    @CsvSource({
            "hunter, hunter",
            "gatherer, gatherer",
            "baker, ''",
            "cook, ''",
            "'', ''",
            "Hunter, ''",
    })
    void find_resolvesOnlyRegisteredPickableRoots(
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
            "cook, '', gatherer, true",
            "gatherer, '', gatherer, false",
            "baker, '', gatherer, false",
            "cook, cook, gatherer, true",
            "hunter, cook, gatherer, false",
            "cook, cook, cook, true",
            "school, '', gatherer, false",
    })
    void canPick_offersThePromiseAloneAndNeverTheCurrentRoot(
            String root,
            String promised,
            String current,
            boolean expected
    ) {
        Optional<String> promisedRoot =
                promised.isEmpty() ? Optional.empty() : Optional.of(promised);

        Assertions.assertEquals(
                expected,
                PickableRoots.canPick(root, promisedRoot, current)
        );
    }

    @ParameterizedTest
    @CsvSource({
            "school, true, true",
            "school, false, false",
            "hunter, true, false",
            "cook, false, false",
    })
    void canPickAtSchool_takesOnlyTheSchoolPickWhileTheSchoolStands(
            String root,
            boolean townHasSchool,
            boolean expected
    ) {
        Assertions.assertEquals(
                expected,
                PickableRoots.canPickAtSchool(root, townHasSchool)
        );
    }

    @ParameterizedTest
    @CsvSource({
            "'', 3",
            "cook, 1",
    })
    void offered_isThePromiseAloneWhileOneStands(
            String promised,
            int expectedCount
    ) {
        Optional<String> promisedRoot =
                promised.isEmpty() ? Optional.empty() : Optional.of(promised);

        Assertions.assertEquals(
                expectedCount,
                PickableRoots.offered(promisedRoot).size()
        );
    }

    @ParameterizedTest(name = "{2}")
    @CsvSource({
            "'', 'hunter gatherer cook', with no promise only the offered",
            "cook, 'hunter gatherer cook', an offered promise is not repeated",
            "smelter, 'hunter gatherer cook smelter',"
                    + " a school's promise comes last",
    })
    void offeredAndPromised_listsEachButtonRootOnce(
            String promised,
            String expectedRoots,
            String why
    ) {
        Optional<String> promisedRoot =
                promised.isEmpty() ? Optional.empty() : Optional.of(promised);

        Assertions.assertEquals(
                List.of(expectedRoots.split(" ")),
                PickableRoots.offeredAndPromised(promisedRoot)
        );
    }
}
