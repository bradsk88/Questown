package ca.bradj.questown.mobs.visitor;

import ca.bradj.questown.integration.minecraft.MCHeldItem;
import ca.bradj.questown.jobs.JobID;
import ca.bradj.questown.mobs.visitor.VisitorMobEntity.WorkToUndo;
import com.google.common.collect.ImmutableList;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class WorkToUndoTest {

    private static final JobID TRIP = new JobID("gatherer", "axe_half");
    private static final JobID DINING = new JobID("gatherer", "dining");
    private static final BlockPos GATE = new BlockPos(1, 64, 1);
    private static final BlockPos TABLE = new BlockPos(9, 64, 9);

    private static MCHeldItem bread;
    private static MCHeldItem apple;

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        bread = MCHeldItem.fromTown(Items.BREAD);
        apple = MCHeldItem.fromTown(Items.APPLE);
    }

    @Test
    void insertsOfOneJob_areAllRecorded_evenAcrossItsBlocks() {
        WorkToUndo first = WorkToUndo.and(null, TRIP, GATE, bread);

        WorkToUndo both = WorkToUndo.and(first, TRIP, TABLE, apple);

        assertEquals(new WorkToUndo(TRIP, TABLE, ImmutableList.of(bread, apple)), both);
    }

    @Test
    void anotherJobsFirstInsert_startsANewRecord_soOnlyItsOwnFoodIsEaten() {
        WorkToUndo packed = WorkToUndo.and(null, TRIP, GATE, bread);

        WorkToUndo meal = WorkToUndo.and(packed, DINING, TABLE, apple);

        assertEquals(new WorkToUndo(DINING, TABLE, ImmutableList.of(apple)), meal);
    }

    @Test
    void insertedFor_givesAJobOnlyWhatItInserted() {
        WorkToUndo packed = WorkToUndo.and(null, TRIP, GATE, bread);

        assertEquals(ImmutableList.of(bread), WorkToUndo.insertedFor(packed, TRIP));
        assertEquals(ImmutableList.of(), WorkToUndo.insertedFor(packed, DINING));
        assertEquals(ImmutableList.of(), WorkToUndo.insertedFor(null, TRIP));
    }
}
