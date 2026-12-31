package ca.bradj.questown.town.quests;

import ca.bradj.questown.core.VillagerUUID;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static ca.bradj.questown.town.quests.Quest.QuestStatus.ACTIVE;
import static ca.bradj.questown.town.quests.Quest.QuestStatus.COMPLETED;
import static org.junit.jupiter.api.Assertions.assertEquals;

class QuestOrdinalsTest {

    private static TestQuest room(int id) {
        return TestQuest.standalone(VillagerUUID.from(UUID.randomUUID()), id, Quest.QuestStatus.ACTIVE);
    }

    @Test
    void identicalQuestsAreNumberedInOrder() {
        TestQuest bedroom1 = room(1);
        TestQuest bedroom2 = room(1);
        TestQuest bedroom3 = room(1);
        Map<TestQuest, Integer> ordinals = QuestOrdinals.of(List.of(bedroom1, bedroom2, bedroom3));
        assertEquals(1, ordinals.get(bedroom1));
        assertEquals(2, ordinals.get(bedroom2));
        assertEquals(3, ordinals.get(bedroom3));
    }

    @Test
    void differentQuestsEachStartAtOne() {
        TestQuest bedroom = room(1);
        TestQuest kitchen = room(2);
        TestQuest bedroom2 = room(1);
        Map<TestQuest, Integer> ordinals = QuestOrdinals.of(List.of(bedroom, kitchen, bedroom2));
        assertEquals(1, ordinals.get(bedroom));
        assertEquals(1, ordinals.get(kitchen));
        assertEquals(2, ordinals.get(bedroom2));
    }

    @Test
    void completedQuestsStillCount() {
        TestQuest done = TestQuest.standalone(VillagerUUID.from(UUID.randomUUID()), 1, Quest.QuestStatus.COMPLETED);
        TestQuest open = room(1);
        assertEquals(2, QuestOrdinals.of(List.of(done, open)).get(open));
    }

    @Test
    void completedUpgradeKeepsItsOldRoomsNumberSoTheNextOneIsNumberTwo() {
        VillagerUUID owner = VillagerUUID.from(UUID.randomUUID());
        TestQuest upgraded = TestQuest.upgrade(owner, 2, 1, COMPLETED);
        TestQuest open = room(1);
        Map<TestQuest, Integer> ordinals =
                QuestOrdinals.of(List.of(upgraded, open));
        assertEquals(2, ordinals.get(open));
        assertEquals(1, ordinals.get(upgraded));
    }

    @Test
    void roomPostedBeforeTheUpgradeStaysNumberTwoBecauseItsOldRoomCameFirst() {
        VillagerUUID owner = VillagerUUID.from(UUID.randomUUID());
        TestQuest open = room(1);
        TestQuest upgraded = TestQuest.upgrade(owner, 2, 1, COMPLETED);
        TestQuest later = room(1);
        Map<TestQuest, Integer> ordinals =
                QuestOrdinals.of(List.of(open, upgraded, later));
        assertEquals(2, ordinals.get(open));
        assertEquals(3, ordinals.get(later));
    }

    @Test
    void openUpgradeTakesNoNumberBecauseItsOldRoomQuestStillStands() {
        VillagerUUID owner = VillagerUUID.from(UUID.randomUUID());
        TestQuest done = TestQuest.standalone(owner, 1, COMPLETED);
        TestQuest upgrade = TestQuest.upgrade(owner, 2, 1, ACTIVE);
        TestQuest open = room(1);
        Map<TestQuest, Integer> ordinals =
                QuestOrdinals.of(List.of(done, upgrade, open));
        assertEquals(2, ordinals.get(open));
    }
}
