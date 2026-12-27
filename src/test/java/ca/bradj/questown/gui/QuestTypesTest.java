package ca.bradj.questown.gui;

import ca.bradj.questown.town.quests.Quest;
import io.netty.buffer.Unpooled;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

// LOOT round-trips by name, and older saves have none.
class QuestTypesTest {

    @Test
    void lootRoundTripsThroughNBT() {
        assertEquals(
                Quest.QuestType.LOOT,
                QuestTypes.deserializeNBT((CompoundTag) QuestTypes.serializeNBT(Quest.QuestType.LOOT))
        );
    }

    @Test
    void lootRoundTripsThroughNetwork() {
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        QuestTypes.toNetwork(buf, Quest.QuestType.LOOT);
        assertEquals(Quest.QuestType.LOOT, QuestTypes.fromNetwork(buf));
    }

    @Test
    void existingTypesStillRoundTripThroughNBT() {
        for (Quest.QuestType type : Quest.QuestType.values()) {
            if (type == Quest.QuestType.UNKNOWN) {
                continue;
            }
            assertEquals(type, QuestTypes.deserializeNBT((CompoundTag) QuestTypes.serializeNBT(type)), type.name());
        }
    }

    // A stuck "Leather (0/4)" card leads to the jobs that make leather.
    @Test
    void itemAndLootCardsOpenItemJobs() {
        assertTrue(QuestTypes.opensItemJobs(Quest.QuestType.LOOT));
        assertTrue(QuestTypes.opensItemJobs(Quest.QuestType.ITEM));
    }

    // These cards keep their own click (crafting or villagers tab) or have none.
    @Test
    void otherCardsDoNotOpenItemJobs() {
        assertFalse(QuestTypes.opensItemJobs(Quest.QuestType.ROOM));
        assertFalse(QuestTypes.opensItemJobs(Quest.QuestType.JOB_CHANGE));
        assertFalse(QuestTypes.opensItemJobs(Quest.QuestType.SKILL_UNLOCK));
        assertFalse(QuestTypes.opensItemJobs(Quest.QuestType.VILLAGER_LEVEL));
    }
}
