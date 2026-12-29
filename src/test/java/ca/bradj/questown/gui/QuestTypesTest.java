package ca.bradj.questown.gui;

import ca.bradj.questown.town.quests.Quest;
import io.netty.buffer.Unpooled;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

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

    static Stream<Arguments> cardClicks() {
        return Stream.of(
                Arguments.of(Quest.QuestType.LOOT, true,
                        "a stuck Leather (0/4) card leads to its jobs"),
                Arguments.of(Quest.QuestType.ITEM, true,
                        "an item card leads to the jobs that make it"),
                Arguments.of(Quest.QuestType.ROOM, false,
                        "a room card keeps its crafting-tab click"),
                Arguments.of(Quest.QuestType.JOB_CHANGE, false,
                        "a job change card keeps its villagers-tab click"),
                Arguments.of(Quest.QuestType.SKILL_UNLOCK, false,
                        "a skill card keeps its villagers-tab click"),
                Arguments.of(Quest.QuestType.VILLAGER_LEVEL, false,
                        "a level card has no item to look up")
        );
    }

    @ParameterizedTest(name = "{2}")
    @MethodSource("cardClicks")
    void opensItemJobs_onlyForCardsAboutAnItem(
            Quest.QuestType type,
            boolean opens,
            String why
    ) {
        assertEquals(opens, QuestTypes.opensItemJobs(type));
    }
}
