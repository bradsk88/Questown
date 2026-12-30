package ca.bradj.questown.gui;

import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import java.util.stream.Stream;

class FlagCraftGatesTest {

    private static final ResourceLocation MINESHAFT = new ResourceLocation("questown", "block_room/block.questown.mineshaft");

    @Test
    void ungated_alwaysShows() {
        Assertions.assertTrue(FlagCraftGates.visible(null, List.of()));
    }

    @Test
    void gated_hiddenUntilItsQuestIsPosted() {
        Assertions.assertFalse(FlagCraftGates.visible(MINESHAFT, List.of(new ResourceLocation("questown", "bedroom"))));
        Assertions.assertTrue(FlagCraftGates.visible(MINESHAFT, List.of(MINESHAFT)));
    }

    private static final Map<String, List<Predicate<String>>> ROOMS = Map.of(
            "bedroom", holding("bed"),
            "bakery", holding("bread_oven", "food_display"),
            "kitchen", holding("bread_oven")
    );

    static Stream<Arguments> roomsNeedingCases() {
        return Stream.of(
                Arguments.of(
                        "no posted room, so the row stays hidden",
                        "bread_oven", posted(), List.of()
                ),
                Arguments.of(
                        "a bedroom holds no oven",
                        "bread_oven", posted("bedroom"), List.of()
                ),
                Arguments.of(
                        "both rooms holding an oven are named",
                        "bread_oven",
                        posted("bedroom", "bakery", "kitchen"),
                        List.of("bakery", "kitchen")
                ),
                Arguments.of(
                        "only the bakery holds a food display",
                        "food_display",
                        posted("bakery", "kitchen"),
                        List.of("bakery")
                )
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("roomsNeedingCases")
    void roomsNeeding_namesThePostedRoomsHoldingTheBlock(
            String why,
            String block,
            Map<String, List<Predicate<String>>> posted,
            List<String> expected
    ) {
        Assertions.assertEquals(
                expected, FlagCraftGates.roomsNeeding(block, posted)
        );
    }

    private static List<Predicate<String>> holding(String... items) {
        return Arrays.stream(items)
                     .map(item -> (Predicate<String>) item::equals)
                     .toList();
    }

    private static Map<String, List<Predicate<String>>> posted(
            String... rooms
    ) {
        Map<String, List<Predicate<String>>> out = new LinkedHashMap<>();
        for (String room : rooms) {
            out.put(room, ROOMS.get(room));
        }
        return out;
    }

    @ParameterizedTest(name = "{3}")
    @CsvSource({
            "true, false, false, a past-onboarding row waits for the paths",
            "true, true, true, a past-onboarding row shows once they start",
            "false, false, true, any other row shows during onboarding",
            "false, true, true, any other row shows after onboarding",
    })
    void visiblePastOnboarding(
            boolean pastOnboardingOnly,
            boolean pastOnboarding,
            boolean want,
            String reason
    ) {
        Assertions.assertEquals(
                want,
                FlagCraftGates.visiblePastOnboarding(
                        pastOnboardingOnly, pastOnboarding
                ),
                reason
        );
    }

    @ParameterizedTest(name = "{5}")
    @CsvSource({
            "true, true, true, false, true, both gates: past onboarding opens it with no room",
            "true, true, false, true, true, both gates: a posted room needing it opens it during onboarding",
            "true, true, false, false, false, both gates: hidden during onboarding with no room needing it",
            "true, false, false, true, false, past-onboarding gate alone ignores rooms",
            "true, false, true, false, true, past-onboarding gate alone opens past onboarding",
            "false, true, true, false, false, room gate alone waits for a room past onboarding",
            "false, true, false, true, true, room gate alone opens for a posted room",
            "false, false, false, false, true, ungated row always shows",
    })
    void visibleForTownProgress(
            boolean pastOnboardingOnly,
            boolean waitsForARoomThatNeedsIt,
            boolean pastOnboarding,
            boolean aPostedRoomNeedsIt,
            boolean want,
            String reason
    ) {
        Assertions.assertEquals(
                want,
                FlagCraftGates.visibleForTownProgress(
                        pastOnboardingOnly,
                        pastOnboarding,
                        waitsForARoomThatNeedsIt,
                        aPostedRoomNeedsIt
                ),
                reason
        );
    }
}
