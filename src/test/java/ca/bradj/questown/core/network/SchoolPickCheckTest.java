package ca.bradj.questown.core.network;

import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.Optional;
import java.util.stream.Stream;

class SchoolPickCheckTest {

    private static final BlockPos TOWN = new BlockPos(-2177, 64, -2288);
    private static final Optional<BlockPos> OWN = Optional.of(TOWN);
    private static final Optional<BlockPos> OTHER =
            Optional.of(new BlockPos(100, 64, 100));

    static Stream<Arguments> requests() {
        return Stream.of(
                Arguments.of(
                        "this town's villager with a school gets the pick",
                        true, OWN, false, true, SchoolPickCheck.OPENS
                ),
                Arguments.of(
                        "only the change tab's button asks for the pick",
                        false, OWN, false, true,
                        SchoolPickCheck.CANNOT_CHOOSE_JOB_AT_SCHOOL
                ),
                Arguments.of(
                        "a villager the server can't find has no town",
                        true, Optional.empty(), false, true,
                        SchoolPickCheck.VILLAGER_NOT_FOUND
                ),
                Arguments.of(
                        "one town's school never changes another's villager",
                        true, OTHER, false, true,
                        SchoolPickCheck.VILLAGER_OF_ANOTHER_TOWN
                ),
                Arguments.of(
                        "while onboarding hides job changes, so does school",
                        true, OWN, true, true,
                        SchoolPickCheck.JOB_CHANGE_HIDDEN
                ),
                Arguments.of(
                        "a town without a school has no school pick",
                        true, OWN, false, false, SchoolPickCheck.NO_SCHOOL
                )
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("requests")
    void theSchoolPickOpensOnlyFromItsTabForItsTownWithASchool(
            String why,
            boolean canChooseJobAtSchool,
            Optional<BlockPos> villagerFlagPos,
            boolean jobChangeHidden,
            boolean townHasSchool,
            SchoolPickCheck expected
    ) {
        Assertions.assertEquals(
                expected,
                SchoolPickCheck.of(
                        canChooseJobAtSchool, TOWN, villagerFlagPos,
                        jobChangeHidden, townHasSchool
                ),
                why
        );
    }
}
