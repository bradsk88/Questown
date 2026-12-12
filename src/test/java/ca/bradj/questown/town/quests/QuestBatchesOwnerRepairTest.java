package ca.bradj.questown.town.quests;

import ca.bradj.questown.core.VillagerUUID;
import ca.bradj.roomrecipes.serialization.MCRoom;
import com.google.common.collect.ImmutableList;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

class QuestBatchesOwnerRepairTest {

    private static final UUID CRAFTER = UUID.randomUUID();
    private static final UUID COOK = UUID.randomUUID();
    private static final ResourceLocation CRAFTING_ROOM =
            new ResourceLocation("questown", "crafting_room");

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

    private static MCQuestBatches loadedWithACrafterBatch() {
        UUID batchUUID = UUID.randomUUID();
        VillagerUUID crafter = VillagerUUID.from(CRAFTER);
        MCQuestBatch.Inputs inputs = new MCQuestBatch.Inputs(batchUUID, crafter);
        inputs.addNewQuest(MCQuest.standalone(batchUUID, crafter, CRAFTING_ROOM));
        MCReward reward = new QuestBatchesLoadReplayTest.RecordingReward();
        MCQuestBatch batch = inputs.withRewardUponCompletion(reward);
        MCQuestBatches batches = new MCQuestBatches(MCQuestBatch::new);
        batches.initialize(ImmutableList.of(batch));
        return batches;
    }

    private static UUID owner(MCQuestBatches batches) {
        return VillagerUUID.get(batches.getAll().get(0).getUUID());
    }

    @Test
    void loading_keepsTheSavedOwner_whoseChunkMayLoadLater() {
        assertEquals(CRAFTER, owner(loadedWithACrafterBatch()));
    }

    @Test
    void repair_keepsALoadedOwnersBatch() {
        MCQuestBatches batches = loadedWithACrafterBatch();

        batches.repairMissingOwners(loaded(CRAFTER, COOK));

        assertEquals(CRAFTER, owner(batches));
    }

    @Test
    void repair_givesAMissingOwnersBatchToAnotherVillager() {
        MCQuestBatches batches = loadedWithACrafterBatch();

        batches.repairMissingOwners(loaded(COOK));

        assertEquals(COOK, owner(batches));
    }

    @Test
    void repair_movesTheBatchOwnerWithItsQuests_soBothNameTheSameVillager() {
        MCQuestBatches batches = loadedWithACrafterBatch();

        batches.repairMissingOwners(loaded(COOK));

        assertEquals(COOK, VillagerUUID.get(batches.getAllBatches().get(0).getOwner()));
    }

    @Test
    void repair_keepsTheBatch_whenNoOtherVillagerIsLoaded() {
        MCQuestBatches batches = loadedWithACrafterBatch();

        batches.repairMissingOwners(loaded());

        assertEquals(CRAFTER, owner(batches));
    }
}
