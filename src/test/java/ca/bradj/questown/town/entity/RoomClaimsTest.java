package ca.bradj.questown.town.entity;

import ca.bradj.questown.town.quests.MCQuest;
import ca.bradj.questown.town.quests.MCQuestBatch;
import ca.bradj.questown.town.quests.Quest;
import ca.bradj.questown.town.quests.QuestBatch;
import ca.bradj.questown.town.special.SpecialQuests;
import ca.bradj.roomrecipes.core.space.InclusiveSpace;
import ca.bradj.roomrecipes.core.space.Position;
import ca.bradj.roomrecipes.serialization.MCRoom;
import com.google.common.collect.ImmutableList;
import net.minecraft.SharedConstants;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RoomClaimsTest {

    private static final ResourceLocation STORE_ROOM =
            SpecialQuests.STORE_ROOM_SMALL;
    private static final ResourceLocation EMPTY_ROOM =
            SpecialQuests.EMPTY_ROOM;
    private static final ResourceLocation STORE_ROOM_MEDIUM =
            new ResourceLocation("questown", "store_room_medium");
    private static final ResourceLocation ARMORY =
            new ResourceLocation("questown", "armory");
    private static final ResourceLocation KITCHEN =
            new ResourceLocation("questown", "kitchen_small");

    private static final QuestBatch.ChangeListener<MCQuest> NO_OP_LISTENER =
            new QuestBatch.ChangeListener<>() {
                @Override
                public void questCompleted(MCQuest quest) {
                }

                @Override
                public void questBatchCompleted(
                        QuestBatch<?, ?, ?, ?> quest
                ) {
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

    @Test
    void storeRoomQuest_needsANewRoom_becauseTheArmoryServesTheArmoryQuest() {
        TownQuests quests = newTownQuests();
        List<ResourceLocation> armory =
                List.of(ARMORY, STORE_ROOM, EMPTY_ROOM);
        completeRoomQuest(quests, room(0, 0), armory, ARMORY);
        UUID storeRoomBatch = addRoomQuestBatch(quests, STORE_ROOM);

        quests.markQuestAsComplete(room(0, 0), armory, STORE_ROOM);
        assertFalse(isBatchComplete(quests, storeRoomBatch),
                "the armory already served the armory quest");

        quests.markQuestAsComplete(
                room(10, 0), List.of(STORE_ROOM, EMPTY_ROOM), STORE_ROOM);
        assertTrue(isBatchComplete(quests, storeRoomBatch),
                "a new store room completes the store room quest");
    }

    @Test
    void upgradeQuest_completesOnItsStoreRoom_becauseItUpgradesThatRoom() {
        TownQuests quests = newTownQuests();
        completeRoomQuest(
                quests, room(0, 0), List.of(STORE_ROOM), STORE_ROOM);
        UUID upgradeBatch =
                addUpgradeQuestBatch(quests, STORE_ROOM, STORE_ROOM_MEDIUM);

        quests.markQuestAsComplete(
                room(0, 0),
                List.of(STORE_ROOM_MEDIUM, STORE_ROOM),
                STORE_ROOM_MEDIUM);

        assertTrue(isBatchComplete(quests, upgradeBatch),
                "the store room is the upgrade's from-recipe");
    }

    @ParameterizedTest(name = "{2}")
    @MethodSource("kitchenInAFormerStoreRoomCases")
    void kitchenQuest_onAFormerStoreRoom_completesOnlyOnceTheStoreRoomIsGone(
            List<ResourceLocation> roomRecipes,
            boolean wantComplete,
            String reason
    ) {
        TownQuests quests = newTownQuests();
        completeRoomQuest(
                quests, room(0, 0), List.of(STORE_ROOM), STORE_ROOM);
        UUID kitchenBatch = addRoomQuestBatch(quests, KITCHEN);

        quests.markQuestAsComplete(room(0, 0), roomRecipes, KITCHEN);

        assertEquals(wantComplete, isBatchComplete(quests, kitchenBatch),
                reason);
    }

    static Stream<Arguments> kitchenInAFormerStoreRoomCases() {
        return Stream.of(
                Arguments.of(List.of(KITCHEN, EMPTY_ROOM), true,
                        "the room no longer matches a store room"),
                Arguments.of(List.of(KITCHEN, STORE_ROOM), false,
                        "the room still serves the store room quest")
        );
    }

    @ParameterizedTest(name = "{2}")
    @MethodSource("emptyRoomAfterAKitchenCases")
    void emptyRoomQuest_onAFormerKitchen_isFreeOnlyOnceTheKitchenIsGone(
            List<ResourceLocation> roomRecipes,
            boolean wantClaimed,
            String reason
    ) {
        TownQuests quests = newTownQuests();
        completeRoomQuest(
                quests, room(0, 0), List.of(KITCHEN, EMPTY_ROOM), KITCHEN);

        assertEquals(wantClaimed,
                quests.isClaimedFor(room(0, 0), roomRecipes, EMPTY_ROOM),
                reason);
    }

    static Stream<Arguments> emptyRoomAfterAKitchenCases() {
        return Stream.of(
                Arguments.of(List.of(KITCHEN, EMPTY_ROOM), true,
                        "the room still serves the kitchen quest"),
                Arguments.of(List.of(EMPTY_ROOM), false,
                        "the room no longer matches a kitchen")
        );
    }

    private static TownQuests newTownQuests() {
        TownQuests quests = new TownQuests();
        quests.questBatches.addChangeListener(NO_OP_LISTENER);
        return quests;
    }

    private static void completeRoomQuest(
            TownQuests quests,
            MCRoom room,
            List<ResourceLocation> roomRecipes,
            ResourceLocation recipe
    ) {
        addRoomQuestBatch(quests, recipe);
        quests.markQuestAsComplete(room, roomRecipes, recipe);
    }

    private static UUID addRoomQuestBatch(
            TownQuests quests,
            ResourceLocation recipe
    ) {
        UUID batch = UUID.randomUUID();
        MCQuestBatch b = new MCQuestBatch(batch, null, new NoOpReward());
        b.addNewQuest(null, recipe);
        quests.questBatches.add(b);
        return batch;
    }

    private static UUID addUpgradeQuestBatch(
            TownQuests quests,
            ResourceLocation from,
            ResourceLocation to
    ) {
        UUID batch = UUID.randomUUID();
        MCQuestBatch.Inputs upgrade = new MCQuestBatch.Inputs(batch, null);
        upgrade.addNewQuest(MCQuest.upgrade(batch, null, from, to));
        quests.questBatches.add(
                upgrade.withRewardUponCompletion(new NoOpReward()));
        return batch;
    }

    private static boolean isBatchComplete(TownQuests quests, UUID batch) {
        return quests.questBatches.getAll().stream()
                .filter(q -> q.getBatchUUID().equals(batch))
                .allMatch(Quest::isComplete);
    }

    private static MCRoom room(int x, int z) {
        return new MCRoom(
                new Position(x, z),
                ImmutableList.of(InclusiveSpace.from(x, z).to(x + 3, z + 3)),
                64
        );
    }
}
