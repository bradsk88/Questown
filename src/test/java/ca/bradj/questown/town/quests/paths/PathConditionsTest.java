package ca.bradj.questown.town.quests.paths;

import com.google.common.collect.ImmutableList;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

/** A path file's {@code when}, held against a town. */
class PathConditionsTest {

    static final QuestPath.QuestRef COOK_JOB_CHANGE = new QuestPath.QuestRef(
            "x",
            "cook",
            new QuestPath.Step(QuestPath.Kind.JOB_CHANGE, "cook/extract", 1)
    );

    private static final TestTownFacts TWO_VILLAGERS_ONE_BED_SHORT_NO_COOK =
            new TestTownFacts(2, Set.of(), 1, Set.of());

    private static final TestTownFacts COOK_CHANGED_AND_WORKING =
            new TestTownFacts(2, Set.of("cook"), 0, Set.of(COOK_JOB_CHANGE));

    static PathConditions villagersAtLeast(int count) {
        return new PathConditions(
                count, Optional.empty(), ImmutableList.of(), 0
        );
    }

    static PathConditions onRoot(String root) {
        return new PathConditions(
                0, Optional.of(root), ImmutableList.of(), 0
        );
    }

    static PathConditions questDone(QuestPath.QuestRef ref) {
        return new PathConditions(
                0, Optional.empty(), ImmutableList.of(ref), 0
        );
    }

    static PathConditions bedsShortAtLeast(int count) {
        return new PathConditions(
                0, Optional.empty(), ImmutableList.of(), count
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
                Arguments.of("the cook's job change is not done",
                        noCook, questDone(COOK_JOB_CHANGE), false),
                Arguments.of("one bed short meets one",
                        noCook, bedsShortAtLeast(1), true),
                Arguments.of("one bed short is not two",
                        noCook, bedsShortAtLeast(2), false),
                Arguments.of("every key must hold, not just one",
                        noCook, new PathConditions(
                                2, Optional.of("cook"), ImmutableList.of(), 0
                        ), false),
                Arguments.of("a working cook whose change is done opens it",
                        COOK_CHANGED_AND_WORKING, new PathConditions(
                                0, Optional.of("cook"),
                                ImmutableList.of(COOK_JOB_CHANGE), 0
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
