package ca.bradj.questown.town.entity;

import ca.bradj.questown.core.VillagerUUID;
import ca.bradj.questown.town.quests.MCQuest;
import ca.bradj.questown.town.quests.MCQuestBatch;
import ca.bradj.questown.town.quests.QuestBatches;
import ca.bradj.roomrecipes.serialization.MCRoom;
import com.google.common.collect.ImmutableList;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** On a restart, a villager whose chunk loads after the flag keeps its quests; only a really missing one loses them. */
class QuestBatchesOwnerRepairTest {

    private static final UUID CRAFTER = UUID.randomUUID();
    private static final UUID COOK = UUID.randomUUID();

    private static QuestBatches.VillagerProvider<MCRoom> loaded(UUID... villagers) {
        Set<UUID> present = Set.of(villagers);
        return new QuestBatches.VillagerProvider<>() {
            @Override
            public UUID getRandomVillager() {
                return present.isEmpty() ? null : present.iterator().next();
            }

            @Override
            public boolean isVillagerMissing(UUID uuid) {
                return !present.contains(uuid);
            }
        };
    }

    private static TownQuests townWithACrafterBatch() {
        UUID batchUUID = UUID.randomUUID();
        MCQuestBatch.Inputs inputs = new MCQuestBatch.Inputs(batchUUID, VillagerUUID.from(CRAFTER));
        inputs.addNewQuest(MCQuest.standalone(batchUUID, VillagerUUID.from(CRAFTER), new ResourceLocation("questown", "crafting_room")));
        TownQuests town = new TownQuests();
        town.questBatches.initialize(ImmutableList.of(inputs.withRewardUponCompletion(new NoOpReward())));
        return town;
    }

    private static UUID owner(TownQuests town) {
        return VillagerUUID.get(town.questBatches.getAll().get(0).getUUID());
    }

    @Test
    void loading_keepsTheSavedOwner() {
        assertEquals(CRAFTER, owner(townWithACrafterBatch()));
    }

    @Test
    void inTheMorning_aLoadedOwnerKeepsItsBatch() {
        TownQuests town = townWithACrafterBatch();

        town.questBatches.repairMissingOwners(loaded(CRAFTER, COOK));

        assertEquals(CRAFTER, owner(town));
    }

    @Test
    void inTheMorning_aMissingOwnersBatchGoesToAnotherVillager() {
        TownQuests town = townWithACrafterBatch();

        town.questBatches.repairMissingOwners(loaded(COOK));

        assertEquals(COOK, owner(town));
    }
}
