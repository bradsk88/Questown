package ca.bradj.questown.gui;

import ca.bradj.questown.town.quests.Quest;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class QuestCardProgressTest {

    @Test
    void anOpenItemQuestShowsTheLiveCount() {
        Assertions.assertEquals(7, QuestCardProgress.shown(
                Quest.QuestType.ITEM, Quest.QuestStatus.ACTIVE, 7
        ));
    }

    @Test
    void aCompletedItemQuestShowsNoCount() {
        Assertions.assertNull(QuestCardProgress.shown(
                Quest.QuestType.ITEM, Quest.QuestStatus.COMPLETED, 8
        ));
    }

    @Test
    void aCompletedLootQuestShowsNoCount() {
        Assertions.assertNull(QuestCardProgress.shown(
                Quest.QuestType.LOOT, Quest.QuestStatus.COMPLETED, 3
        ));
    }

    @Test
    void aCompletedVillagerLevelQuestShowsNoCount() {
        Assertions.assertNull(QuestCardProgress.shown(
                Quest.QuestType.VILLAGER_LEVEL, Quest.QuestStatus.COMPLETED, 1
        ));
    }

    @Test
    void anOpenVillagerLevelQuestShowsTheHighestLevel() {
        Assertions.assertEquals(1, QuestCardProgress.shown(
                Quest.QuestType.VILLAGER_LEVEL, Quest.QuestStatus.ACTIVE, 1
        ));
    }

    @Test
    void otherQuestTypesShowNoCount() {
        Assertions.assertNull(QuestCardProgress.shown(
                Quest.QuestType.ROOM, Quest.QuestStatus.ACTIVE, 5
        ));
    }
}
