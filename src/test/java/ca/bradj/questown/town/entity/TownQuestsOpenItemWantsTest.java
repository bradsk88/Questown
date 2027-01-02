package ca.bradj.questown.town.entity;

import ca.bradj.questown.integration.minecraft.MCTownItem;
import ca.bradj.questown.town.quests.MCQuest;
import ca.bradj.questown.town.quests.MCQuestBatch;
import ca.bradj.questown.town.quests.QuestBatch;
import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableSet;
import net.minecraft.SharedConstants;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TownQuestsOpenItemWantsTest {

    private static final ResourceLocation STONE_SWORD =
            new ResourceLocation("minecraft", "stone_sword");
    private static final ResourceLocation LEATHER =
            new ResourceLocation("minecraft", "leather");
    private static final ResourceLocation STORE_ROOM =
            new ResourceLocation("questown", "store_room");

    private static final QuestBatch.ChangeListener<MCQuest> NO_OP_LISTENER =
            new QuestBatch.ChangeListener<>() {
                @Override
                public void questCompleted(MCQuest quest) {
                }

                @Override
                public void questBatchCompleted(QuestBatch<?, ?, ?, ?> q) {
                }

                @Override
                public void questLost(MCQuest quest) {
                }
            };

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private static TownQuests withQuests(MCQuest... quests) {
        TownQuests town = new TownQuests();
        town.questBatches.addChangeListener(NO_OP_LISTENER);
        for (MCQuest quest : quests) {
            MCQuestBatch.Inputs inputs =
                    new MCQuestBatch.Inputs(quest.getBatchUUID(), null);
            inputs.addNewQuest(quest);
            town.questBatches.add(
                    inputs.withRewardUponCompletion(new NoOpReward())
            );
        }
        return town;
    }

    @Test
    void itemAndLootQuestsCount_soARoomQuestWantsNoItem() {
        TownQuests quests = withQuests(
                MCQuest.item(UUID.randomUUID(), null, STONE_SWORD, 1),
                MCQuest.loot(UUID.randomUUID(), null, LEATHER, 4),
                MCQuest.standalone(UUID.randomUUID(), null, STORE_ROOM)
        );

        assertEquals(
                ImmutableSet.of(STONE_SWORD, LEATHER),
                quests.openItemQuestWants()
        );
    }

    @Test
    void aCompletedQuest_isNoLongerWaitingOnItsItem() {
        TownQuests quests = withQuests(
                MCQuest.item(UUID.randomUUID(), null, STONE_SWORD, 1)
        );
        quests.processItemQuests(ImmutableList.of(MCTownItem.fromMCItemStack(
                new ItemStack(Items.STONE_SWORD, 1)
        )));

        assertEquals(ImmutableSet.of(), quests.openItemQuestWants());
    }

    @Test
    void twoQuestsForOneItem_wantItOnce_soItGetsOneCard() {
        TownQuests quests = withQuests(
                MCQuest.item(UUID.randomUUID(), null, STONE_SWORD, 1),
                MCQuest.loot(UUID.randomUUID(), null, STONE_SWORD, 2)
        );

        assertEquals(ImmutableSet.of(STONE_SWORD), quests.openItemQuestWants());
    }
}
