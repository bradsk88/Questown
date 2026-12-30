package ca.bradj.questown.gui;

import ca.bradj.questown.town.crafting.TownCraftingRecipe;
import ca.bradj.questown.town.quests.Quest;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

class QuestCardTooltipTest {

    @Test
    void theFullTitle_comesAboveTheInstructions() {
        List<String> instructions = List.of("Upgrade a room", "by adding these blocks");

        Assertions.assertEquals(
                List.of("Small Storeroom -> Storeroom", "Upgrade a room", "by adding these blocks"),
                QuestCardTooltip.withFullTitle("Small Storeroom -> Storeroom", instructions)
        );
    }

    @Test
    void aCardWithNoTooltip_showsJustTheTitle() {
        Assertions.assertEquals(
                List.of("Small Storeroom -> Storeroom"),
                QuestCardTooltip.withFullTitle("Small Storeroom -> Storeroom", null)
        );
    }

    private static final String MINESHAFT_HINT =
            "Craft a mineshaft via the town flag crafting menu"
                    + " and place it in town.";
    private static final String MINESHAFT_FLAVOR =
            "Craft one and place it somewhere nearby";
    private static final String CLICK_CRAFTING = "Click to open crafting";

    static Stream<Arguments> cards() {
        return Stream.of(
                Arguments.of(
                        List.of(MINESHAFT_FLAVOR), List.of(MINESHAFT_HINT),
                        List.of(CLICK_CRAFTING),
                        List.of(MINESHAFT_FLAVOR, CLICK_CRAFTING),
                        "flavor text replaces the type text,"
                                + " and the click hint still says what"
                                + " a click opens"
                ),
                Arguments.of(
                        List.of(), List.of(MINESHAFT_HINT),
                        List.of(CLICK_CRAFTING),
                        List.of(MINESHAFT_HINT, CLICK_CRAFTING),
                        "with no flavor text the type text shows,"
                                + " above the click hint"
                ),
                Arguments.of(
                        List.of(MINESHAFT_FLAVOR), List.of(MINESHAFT_HINT),
                        List.of(), List.of(MINESHAFT_FLAVOR),
                        "a card that opens nothing gets no click hint,"
                                + " so only its flavor text shows"
                ),
                Arguments.of(
                        List.of(), List.of(MINESHAFT_HINT), List.of(),
                        List.of(MINESHAFT_HINT),
                        "a card with neither flavor text nor a click"
                                + " shows its type text unchanged"
                ),
                Arguments.of(
                        List.of(MINESHAFT_FLAVOR), null,
                        List.of(CLICK_CRAFTING),
                        List.of(MINESHAFT_FLAVOR, CLICK_CRAFTING),
                        "flavor text gives a card text even when its"
                                + " type gives none"
                )
        );
    }

    @ParameterizedTest(name = "{4}")
    @MethodSource("cards")
    void cardLines_showFlavorTextOverTypeText_thenTheClickHint(
            List<String> flavorLines,
            List<String> typeLines,
            List<String> clickHintLines,
            List<String> expected,
            String why
    ) {
        Assertions.assertEquals(
                expected,
                QuestCardTooltip.cardLines(
                        flavorLines, typeLines, clickHintLines
                )
        );
    }

    @Test
    void aTypeWithNoText_andNoFlavorText_hasNoTooltip_soTheCardShowsNone() {
        Assertions.assertNull(QuestCardTooltip.cardLines(
                List.<String>of(), null, List.of(CLICK_CRAFTING)
        ));
    }

    static Stream<Arguments> flavorTexts() {
        return Stream.of(
                Arguments.of(MINESHAFT_FLAVOR, null, true,
                        "an unlocked quest's flavor text is shown"),
                Arguments.of("", null, false,
                        "empty flavor text has nothing to show"),
                Arguments.of(null, null, false,
                        "a quest without flavor text has nothing to show"),
                Arguments.of(MINESHAFT_FLAVOR, 3, false,
                        "a locked quest hides its flavor text"
                                + " until it unlocks"),
                Arguments.of("", 3, false,
                        "a locked quest with empty flavor text"
                                + " has nothing to show")
        );
    }

    @ParameterizedTest(name = "{3}")
    @MethodSource("flavorTexts")
    void showsFlavorText_onlyForUnlockedQuestsWithText(
            String flavorText,
            Integer lockedUntilLevel,
            boolean expected,
            String why
    ) {
        Assertions.assertEquals(
                expected,
                QuestCardTooltip.showsFlavorText(
                        mineshaftQuest(flavorText, lockedUntilLevel)
                )
        );
    }

    private static UIQuest mineshaftQuest(
            String flavorText,
            Integer lockedUntilLevel
    ) {
        return new UIQuest(
                UUID.randomUUID(),
                TownCraftingRecipe.MINESHAFT_QUEST,
                Quest.QuestType.ROOM,
                null,
                Quest.QuestStatus.ACTIVE,
                null,
                null,
                null,
                flavorText,
                null,
                lockedUntilLevel
        );
    }
}
