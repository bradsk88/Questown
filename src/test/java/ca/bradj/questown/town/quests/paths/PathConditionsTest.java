package ca.bradj.questown.town.quests.paths;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

/** A path file's {@code when}, held against a town. */
class PathConditionsTest {

    private static final TestTownFacts TWO_VILLAGERS_ONE_BED_SHORT_NO_COOK =
            new TestTownFacts(2, Set.of(), 1);

    private static final TestTownFacts WORKING_COOK =
            new TestTownFacts(2, Set.of("cook"), 0);

    static PathConditions villagersAtLeast(int count) {
        return new PathConditions(
                count, Optional.empty(), 0
        );
    }

    static PathConditions onRoot(String root) {
        return new PathConditions(
                0, Optional.of(root), 0
        );
    }

    static PathConditions bedsShortAtLeast(int count) {
        return new PathConditions(
                0, Optional.empty(), count
        );
    }

    static Stream<Arguments> conditionsAgainstATown() {
        TestTownFacts noCook = TWO_VILLAGERS_ONE_BED_SHORT_NO_COOK;
        return Stream.of(
                Arguments.of("no key holds always",
                        noCook, PathConditions.ALWAYS, true),
                Arguments.of("two villagers are enough for two",
                        noCook, villagersAtLeast(2), true),
                Arguments.of("two villagers are too few for three",
                        noCook, villagersAtLeast(3), false),
                Arguments.of("nobody works the cook root yet",
                        noCook, onRoot("cook"), false),
                Arguments.of("one bed short meets one",
                        noCook, bedsShortAtLeast(1), true),
                Arguments.of("one bed short is not two",
                        noCook, bedsShortAtLeast(2), false),
                Arguments.of("every key must hold, not just one",
                        noCook, new PathConditions(
                                2, Optional.of("cook"), 0
                        ), false),
                Arguments.of("a working cook opens it",
                        WORKING_COOK, new PathConditions(
                                0, Optional.of("cook"), 0
                        ), true)
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("conditionsAgainstATown")
    void metBy_holdsOnlyWhenEveryKeyHoldsInThatTown(
            String reason,
            TestTownFacts town,
            PathConditions when,
            boolean expected
    ) {
        Assertions.assertEquals(expected, when.metBy(town), reason);
    }
}
