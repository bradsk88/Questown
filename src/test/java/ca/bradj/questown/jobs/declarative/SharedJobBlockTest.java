package ca.bradj.questown.jobs.declarative;

import ca.bradj.questown.jobs.GathererJournalTest;
import ca.bradj.questown.jobs.JobDefinition;
import ca.bradj.questown.jobs.JobID;
import ca.bradj.questown.jobs.TestInventory;
import ca.bradj.questown.jobs.WorkPosition;
import ca.bradj.questown.jobs.blacksmith.MapBackedWSC;
import ca.bradj.questown.town.Claim;
import ca.bradj.questown.town.interfaces.ImmutableWorkStateContainer;
import ca.bradj.questown.town.workstatus.State;
import ca.bradj.roomrecipes.core.space.Position;
import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.UUID;

/** Two jobs with matching stick, planks and work steps sharing one table. */
class SharedJobBlockTest {

    private static final JobID SWORD = new JobID("crafter", "wooden_sword");
    private static final JobID SHOVEL = new JobID("crafter", "wooden_shovel");
    private static final WorkPosition<Position> TABLE = new WorkPosition<>(
            new Position(1, 1), new Position(1, 2)
    );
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
                ImmutableMap.of(
                        STATE_NEEDS_STICK, "stick",
                        STATE_NEEDS_PLANKS, "planks"
                ),
                ImmutableMap.of(
                        STATE_NEEDS_STICK, 1,
                        STATE_NEEDS_PLANKS, planks
                ),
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
            return inventory.getItems()
                            .stream()
                            .filter(v -> item.equals(v.value))
                            .count();
        }

        void work() {
            wi.tryWorking(null, TABLE);
        }
    }

    private static Worker sword(
            ImmutableWorkStateContainer<Position, Boolean> table
    ) {
        return worker(stickPlanksWorkJob(SWORD, 2, "wooden_sword"), table);
    }

    private static Worker shovel(
            ImmutableWorkStateContainer<Position, Boolean> table
    ) {
        return worker(stickPlanksWorkJob(SHOVEL, 1, "wooden_shovel"), table);
    }

    private static Worker worker(
            JobDefinition job,
            ImmutableWorkStateContainer<Position, Boolean> table
    ) {
        ValidatedInventoryHandle<GathererJournalTest.TestItem> inventory =
                TestInventory.sized(3);
        TestWorldInteraction wi = TestWorldInteraction.forDefinition(
                job, inventory, table, () -> new Claim(UUID.randomUUID(), 100)
        );
        return new Worker(wi, inventory);
    }

    private static State stateOf(MapBackedWSC table) {
        return table.getJobBlockState(TABLE.jobBlock());
    }

    @Test
    void tryWorking_leavesBlockAlone_whenItsProgressNamesAnotherJob() {
        MapBackedWSC table = new MapBackedWSC();
        Worker sword = sword(table);
        sword.hold("stick");
        sword.work();
        State swordProgress = stateOf(table);

        Worker shovel = shovel(table);
        shovel.hold("planks");
        shovel.work();

        Assertions.assertEquals(
                swordProgress, stateOf(table),
                "shovel job changed the sword's block"
        );
        Assertions.assertEquals(
                1, shovel.heldCount("planks"),
                "shovel job inserted planks into the sword's block"
        );
    }

    @Test
    void tryWorking_addsIngredientsToOwnBlock_becauseOnlyOtherJobsAreKeptOut() {
        MapBackedWSC table = new MapBackedWSC();
        Worker sword = sword(table);
        sword.hold("stick");
        sword.work();

        sword.hold("planks");
        sword.work();

        State state = stateOf(table);
        Assertions.assertNotNull(state);
        Assertions.assertEquals(STATE_NEEDS_PLANKS, state.processingState());
        Assertions.assertEquals(
                1, state.ingredientCount(),
                "sword job did not add planks to its own block"
        );
        Assertions.assertEquals(SWORD, state.job());
    }

    @Test
    void tryWorking_takesProgressNamingNoJob_soSeededBlocksStayWorkable() {
        MapBackedWSC table = new MapBackedWSC();
        table.setJobBlockState(
                TABLE.jobBlock(), State.freshAtState(STATE_NEEDS_PLANKS)
        );

        Worker shovel = shovel(table);
        shovel.hold("planks");
        shovel.work();

        State state = stateOf(table);
        Assertions.assertNotNull(state);
        Assertions.assertEquals(
                STATE_NEEDS_WORK, state.processingState(),
                "progress naming no job was not workable"
        );
        Assertions.assertEquals(SHOVEL, state.job());
    }

    @Test
    void tryWorking_freesBlockOnExtract_soAnotherJobCanStartOnIt() {
        MapBackedWSC table = new MapBackedWSC();
        Worker shovel = shovel(table);
        shovel.hold("stick");
        shovel.work();
        shovel.hold("", "planks");
        shovel.work();
        shovel.work();
        shovel.work();

        Assertions.assertTrue(
                shovel.wi().wasExtracted(),
                "shovel job never extracted its product"
        );
        State afterExtract = stateOf(table);
        Assertions.assertEquals(State.fresh(), afterExtract);
        Assertions.assertNull(afterExtract.job());

        Worker sword = sword(table);
        sword.hold("stick");
        sword.work();
        Assertions.assertEquals(
                SWORD, stateOf(table).job(),
                "sword job could not start on the freed block"
        );
    }
}
