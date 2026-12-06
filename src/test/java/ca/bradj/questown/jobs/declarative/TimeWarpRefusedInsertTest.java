package ca.bradj.questown.jobs.declarative;

import ca.bradj.questown.integration.minecraft.MCHeldItem;
import ca.bradj.questown.integration.minecraft.MCTownItem;
import ca.bradj.questown.integration.minecraft.MCTownState;
import ca.bradj.questown.jobs.JobID;
import ca.bradj.questown.jobs.SimpleSnapshot;
import ca.bradj.questown.jobs.production.ProductionStatus;
import ca.bradj.questown.town.TownState;
import ca.bradj.questown.town.workstatus.State;
import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A warp insert that its rule refuses: the cook's fuel step at a work spot with no furnace. */
class TimeWarpRefusedInsertTest {

    private static final BlockPos FURNACE = new BlockPos(1, 64, 1);
    private static final State EMPTY_FURNACE = State.fresh();
    // The fuel step inserts at state 1, after the state-0 work.
    private static final State AT_INSERT = State.freshAtState(1);

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private static MCHeldItem coal() {
        return MCHeldItem.fromTown(new MCTownItem(Items.COAL, 1, new CompoundTag()));
    }

    /** Just after the insert: the coal left the cook, the step counted it, warp recorded it. */
    private static MCTownState afterInsert(MCHeldItem coal, ImmutableList<MCHeldItem> cookItems) {
        TownState.VillagerData<MCHeldItem> cook = new TownState.VillagerData<>(
                0, 0, 0,
                new SimpleSnapshot<ProductionStatus, MCHeldItem>(
                        new JobID("cook", "fuel"), ProductionStatus.FACTORY.idle(), cookItems),
                UUID.randomUUID()
        );
        MCTownState town = new MCTownState(
                List.of(cook),
                List.of(),
                ImmutableMap.of(FURNACE, AT_INSERT.incrIngredientCount()),
                ImmutableMap.of(),
                List.of(),
                ImmutableList.of(),
                ImmutableMap.of(),
                0L
        );
        return town.withInsertedItem(0, FURNACE, coal);
    }

    private static AbstractWorldInteraction.RefusableInsert<BlockPos, MCHeldItem> insertOf(
            MCHeldItem coal
    ) {
        return new AbstractWorldInteraction.RefusableInsert<>(FURNACE, coal);
    }

    /** Back at state 0, the fuel slot precondition applies again, so the cook doesn't retry a taken slot. */
    @Test
    void theCookGetsTheCoalBack_andTheFurnaceGoesBackToItsFirstStep() {
        MCHeldItem coal = coal();
        MCTownState refused = TimeWarpWorldInteraction.refusedInsert(
                afterInsert(coal, ImmutableList.of(MCHeldItem.Air())), 0, FURNACE, insertOf(coal));

        assertEquals(List.of(coal), refused.getVillager(0).journal.items());
        assertEquals(EMPTY_FURNACE, refused.getJobBlockState(FURNACE));
    }

    /** Recovery would hand the coal back a second time. */
    @Test
    void theRecoveryRecordGoes() {
        MCHeldItem coal = coal();
        MCTownState refused = TimeWarpWorldInteraction.refusedInsert(
                afterInsert(coal, ImmutableList.of(MCHeldItem.Air())), 0, FURNACE, insertOf(coal));

        assertTrue(refused.insertedItemsAt(0, FURNACE).isEmpty());
    }

    /** With no room for the coal, the insert stands and recovery still has it. */
    @Test
    void aFullInventory_leavesTheInsertForRecovery() {
        MCHeldItem coal = coal();
        MCTownState before = afterInsert(coal, ImmutableList.of());

        MCTownState refused =
                TimeWarpWorldInteraction.refusedInsert(before, 0, FURNACE, insertOf(coal));

        assertEquals(List.of(coal), refused.insertedItemsAt(0, FURNACE));
        assertEquals(AT_INSERT.incrIngredientCount(), refused.getJobBlockState(FURNACE));
    }
}
