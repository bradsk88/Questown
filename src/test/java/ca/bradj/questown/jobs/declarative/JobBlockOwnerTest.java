package ca.bradj.questown.jobs.declarative;

import ca.bradj.questown.jobs.GathererJournalTest;
import ca.bradj.questown.jobs.JobDefinition;
import ca.bradj.questown.jobs.JobID;
import ca.bradj.questown.jobs.TestInventory;
import ca.bradj.questown.jobs.WorkPosition;
import ca.bradj.questown.jobs.blacksmith.MapBackedWSC;
import ca.bradj.questown.town.workstatus.State;
import ca.bradj.roomrecipes.core.space.Position;
import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Two jobs whose steps line up (a stick, then planks, then work) share one job block. Progress on the block
 * belongs to the job that made it, so neither job finishes the other's work with the other's materials.
 */
class JobBlockOwnerTest {

    private static final JobID SWORD = new JobID("crafter", "wooden_sword");
    private static final JobID SHOVEL = new JobID("crafter", "wooden_shovel");
    private static final WorkPosition<Position> TABLE = new WorkPosition<>(new Position(1, 1), new Position(1, 2));
    private static final int STATE_NEEDS_STICK = 0;
    private static final int STATE_NEEDS_PLANKS = 1;
    private static final int STATE_NEEDS_WORK = 2;

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private static JobDefinition stickPlanksWorkJob(
            JobID id,
            int planks,
            String result
    ) {
        return new JobDefinition(
                id,
                3,
                ImmutableMap.of(STATE_NEEDS_STICK, "stick", STATE_NEEDS_PLANKS, "planks"),
                ImmutableMap.of(STATE_NEEDS_STICK, 1, STATE_NEEDS_PLANKS, planks),
                ImmutableMap.of(),
                ImmutableMap.of(STATE_NEEDS_WORK, 1),
                ImmutableMap.of(),
                result,
                ImmutableList.of(),
                ImmutableMap.of()
        );
    }

    private record Worker(
            TestWorldInteraction wi,
            ValidatedInventoryHandle<GathererJournalTest.TestItem> inventory
    ) {
        void hold(String... items) {
            for (int i = 0; i < items.length; i++) {
                inventory.set(i, new GathererJournalTest.TestItem(items[i]));
            }
        }

        long heldCount(String item) {
            return inventory.getItems().stream().filter(v -> item.equals(v.value)).count();
        }

        void work() {
            wi.tryWorking(null, TABLE);
        }
    }

    private static Worker sword(MapBackedWSC table) {
        return worker(stickPlanksWorkJob(SWORD, 2, "wooden_sword"), table);
    }

    private static Worker shovel(MapBackedWSC table) {
        return worker(stickPlanksWorkJob(SHOVEL, 1, "wooden_shovel"), table);
    }

    private static Worker worker(
            JobDefinition job,
            MapBackedWSC table
    ) {
        ValidatedInventoryHandle<GathererJournalTest.TestItem> inventory = TestInventory.sized(3);
        return new Worker(TestWorldInteraction.forDefinition(job, inventory, table, () -> null), inventory);
    }

    @Test
    void tryWorking_shouldLeaveBlockAlone_whenAnotherJobOwnsItsProgress() {
        MapBackedWSC table = new MapBackedWSC();
        Worker sword = sword(table);
        sword.hold("stick");
        sword.work();
        State swordProgress = table.getJobBlockState(TABLE.jobBlock());

        Worker shovel = shovel(table);
        shovel.hold("planks");
        shovel.work();

        Assertions.assertEquals(swordProgress, table.getJobBlockState(TABLE.jobBlock()), "shovel job changed the sword's block");
        Assertions.assertEquals(1, shovel.heldCount("planks"), "shovel job inserted planks into the sword's block");
    }

    @Test
    void tryWorking_shouldContinue_whenThisJobOwnsItsProgress() {
        MapBackedWSC table = new MapBackedWSC();
        Worker sword = sword(table);
        sword.hold("stick");
        sword.work();

        sword.hold("planks");
        sword.work();

        State state = table.getJobBlockState(TABLE.jobBlock());
        Assertions.assertNotNull(state);
        Assertions.assertEquals(STATE_NEEDS_PLANKS, state.processingState());
        Assertions.assertEquals(1, state.ingredientCount(), "sword job did not add planks to its own block");
        Assertions.assertEquals(SWORD, state.owner());
    }

    @Test
    void tryWorking_shouldContinueOwnerlessProgress_whenStateHasNoOwner() {
        MapBackedWSC table = new MapBackedWSC();
        table.setJobBlockState(TABLE.jobBlock(), State.freshAtState(STATE_NEEDS_PLANKS));

        Worker shovel = shovel(table);
        shovel.hold("planks");
        shovel.work();

        State state = table.getJobBlockState(TABLE.jobBlock());
        Assertions.assertNotNull(state);
        Assertions.assertEquals(STATE_NEEDS_WORK, state.processingState(), "ownerless progress was not claimable");
        Assertions.assertEquals(SHOVEL, state.owner());
    }

    @Test
    void tryWorking_shouldClearOwner_whenProductIsExtracted() {
        MapBackedWSC table = new MapBackedWSC();
        Worker shovel = shovel(table);
        shovel.hold("stick");
        shovel.work();
        shovel.hold("", "planks");
        shovel.work();
        shovel.work();
        shovel.work();

        Assertions.assertTrue(shovel.wi().wasExtracted(), "shovel job never extracted its product");
        State afterExtract = table.getJobBlockState(TABLE.jobBlock());
        Assertions.assertEquals(State.fresh(), afterExtract);
        Assertions.assertNull(afterExtract.owner());

        Worker sword = sword(table);
        sword.hold("stick");
        sword.work();
        Assertions.assertEquals(SWORD, table.getJobBlockState(TABLE.jobBlock()).owner(), "sword job could not start on the freed block");
    }

    @Test
    void ownedBy_shouldLeaveStateOwnerless_whenStateIsFresh() {
        Assertions.assertNull(State.fresh().ownedBy(SWORD).owner());
        Assertions.assertEquals(SWORD, State.freshAtState(1).ownedBy(SWORD).owner());
    }

    @Test
    void canClaim_shouldRefuseBlock_whenAnotherJobOwnsItsProgress() {
        MapBackedWSC table = new MapBackedWSC();
        table.setJobBlockState(TABLE.jobBlock(), State.freshAtState(STATE_NEEDS_PLANKS).ownedBy(SWORD));

        Assertions.assertFalse(new JobOwnedWorkStates<>(table, SHOVEL).canClaim(TABLE.jobBlock(), () -> null));
        Assertions.assertTrue(new JobOwnedWorkStates<>(table, SWORD).canClaim(TABLE.jobBlock(), () -> null));
    }
}
