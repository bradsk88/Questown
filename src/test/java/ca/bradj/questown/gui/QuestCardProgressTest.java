package ca.bradj.questown.gui;

import ca.bradj.questown.town.quests.Quest;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class QuestCardProgressTest {

    @ParameterizedTest
    @EnumSource(
            value = Quest.QuestType.class,
            names = {"ITEM", "LOOT", "VILLAGER_LEVEL"}
    )
    void anOpenCountedQuestShowsTheLiveCount(Quest.QuestType type) {
        Assertions.assertEquals(7, QuestCardProgress.shown(
                type, Quest.QuestStatus.ACTIVE, 7
        ));
    }

    @ParameterizedTest
    @EnumSource(
            value = Quest.QuestType.class,
            names = {"ITEM", "LOOT", "VILLAGER_LEVEL"}
    )
    void aCompletedQuestShowsNoCountBecauseItsCheckMarkSaysDone(
            Quest.QuestType type
    ) {
        Assertions.assertNull(QuestCardProgress.shown(
                type, Quest.QuestStatus.COMPLETED, 8
        ));
    }

    @Test
    void anOpenQuestWithNoProgressYetShowsNoCount() {
        Assertions.assertNull(QuestCardProgress.shown(
                Quest.QuestType.ITEM, Quest.QuestStatus.ACTIVE, null
        ));
    }

    @Test
    void otherQuestTypesShowNoCount() {
        Assertions.assertNull(QuestCardProgress.shown(
                Quest.QuestType.ROOM, Quest.QuestStatus.ACTIVE, 5
        ));
    }
}
