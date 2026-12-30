package ca.bradj.questown.gui;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import ca.bradj.questown.town.crafting.TownCraftingRecipe;
import ca.bradj.questown.town.quests.Quest;

import java.util.List;
import java.util.UUID;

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
    private static final String STORE_ROOM_FLAVOR =
            "Place a chest in a room with a wand-registered door.";
    private static final String CLICK_CRAFTING = "Click to open crafting";

    @Test
    void flavorText_replacesTheKindText_andKeepsTheClickHint() {
        Assertions.assertEquals(
                List.of(MINESHAFT_FLAVOR, CLICK_CRAFTING),
                QuestCardTooltip.cardLines(
                        List.of(MINESHAFT_FLAVOR),
                        () -> List.of(MINESHAFT_HINT),
                        CLICK_CRAFTING
                )
        );
    }

    @Test
    void withoutFlavorText_theKindTextShows_aboveTheClickHint() {
        Assertions.assertEquals(
                List.of(MINESHAFT_HINT, CLICK_CRAFTING),
                QuestCardTooltip.cardLines(
                        List.of(),
                        () -> List.of(MINESHAFT_HINT),
                        CLICK_CRAFTING
                )
        );
    }

    @Test
    void aCardThatOpensNothing_showsOnlyItsText() {
        Assertions.assertEquals(
                List.of(STORE_ROOM_FLAVOR),
                QuestCardTooltip.cardLines(
                        List.of(STORE_ROOM_FLAVOR),
                        () -> List.of("Build a room"),
                        null
                )
        );
    }

    @Test
    void aKindWithNoText_andNoFlavorText_hasNoTooltip() {
        Assertions.assertNull(
                QuestCardTooltip.cardLines(List.of(), () -> null, null)
        );
    }

    @Test
    void aQuestWithFlavorText_showsIt() {
        Assertions.assertTrue(QuestCardTooltip.showsFlavorText(
                mineshaftQuest(MINESHAFT_FLAVOR, null)
        ));
    }

    @Test
    void aQuestWithBlankFlavorText_showsTheKindText() {
        Assertions.assertFalse(
                QuestCardTooltip.showsFlavorText(mineshaftQuest("", null))
        );
        Assertions.assertFalse(
                QuestCardTooltip.showsFlavorText(mineshaftQuest(null, null))
        );
    }

    @Test
    void aLockedQuest_hidesItsFlavorText() {
        Assertions.assertFalse(QuestCardTooltip.showsFlavorText(
                mineshaftQuest(MINESHAFT_FLAVOR, 3)
        ));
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
