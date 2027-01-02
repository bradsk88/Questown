package ca.bradj.questown.integration.minecraft;

import ca.bradj.questown.jobs.JobID;
import ca.bradj.questown.jobs.ServerJobsRegistry;
import ca.bradj.questown.jobs.SimpleSnapshot;
import ca.bradj.questown.jobs.declarative.DinerWork;
import ca.bradj.questown.jobs.production.ProductionStatus;
import ca.bradj.questown.mobs.visitor.VisitorMobEntity.WorkToUndo;
import ca.bradj.questown.town.TownState;
import ca.bradj.questown.town.workstatus.State;
import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.Items;
import org.jetbrains.annotations.Nullable;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A villager hidden mid-meal comes back from the saved town state with the meal it put down, once. */
class HiddenVillagerWorkTest {

    private static final JobID DINING = DinerWork.getIdForRoot("gatherer");
    private static final BlockPos TABLE = new BlockPos(3, 64, 3);

    private static WorkToUndo meal;

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        ServerJobsRegistry.staticInitialize(ImmutableMap.of());
        meal = new WorkToUndo(
                DINING, TABLE, ImmutableList.of(MCHeldItem.fromTown(Items.BREAD))
        );
    }

    @Test
    void aHiddenVillager_comesBackWithItsMeal() {
        assertEquals(meal, hideAndBringBack(townWith(meal)).workToUndo);
    }

    @Test
    void aVillagerWithNothingPutDown_comesBackWithNothing() {
        assertNull(hideAndBringBack(townWith(null)).workToUndo);
    }

    @Test
    void aWarpThatChangesTheInventory_keepsTheMealOnTheTable_andOutOfTheInventory() {
        MCTownState town = townWith(meal);

        MCTownState warped = town
                .withVillagerData(0, town.getVillager(0).withSetItem(0, MCHeldItem.fromTown(Items.COAL)));
        warped = warped.withVillagerData(0, warped.getVillager(0).withAddedItem(MCHeldItem.fromTown(Items.STICK)));
        warped = warped.withVillagerData(0, warped.getVillager(0).withItems(emptySlots()));

        TownState.VillagerData<MCHeldItem> back = hideAndBringBack(warped);
        assertEquals(meal, back.workToUndo);
        assertTrue(back.journal.items().stream().allMatch(MCHeldItem::isEmpty));
    }

    @Test
    void aWarpsOwnRecovery_neverReturnsTheLiveMeal() {
        MCTownState town = townWith(meal).setJobBlockState(TABLE, State.fresh());

        assertEquals(ImmutableList.of(), town.withInsertedItemsCleared(0).getValue());
    }

    private static TownState.VillagerData<MCHeldItem> hideAndBringBack(MCTownState town) {
        CompoundTag saved = TownStateSerializer.INSTANCE.store(town);
        return TownStateSerializer.loadVillagers(saved).get(0);
    }

    private static MCTownState townWith(@Nullable WorkToUndo work) {
        TownState.VillagerData<MCHeldItem> diner = new TownState.VillagerData<>(
                0, 64, 0,
                new SimpleSnapshot<>(DINING, ProductionStatus.FACTORY.idle(), emptySlots()),
                UUID.randomUUID(),
                work
        );
        return new MCTownState(
                List.of(diner), List.of(), ImmutableMap.of(), ImmutableMap.of(), List.of(),
                ImmutableList.of(), ImmutableMap.of(), 0L
        );
    }

    private static ImmutableList<MCHeldItem> emptySlots() {
        return ImmutableList.copyOf(Collections.nCopies(6, MCHeldItem.Air()));
    }
}
