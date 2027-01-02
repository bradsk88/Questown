package ca.bradj.questown.jobs.declarative;

import ca.bradj.questown.jobs.JobID;
import ca.bradj.questown.jobs.blacksmith.MapBackedWSC;
import ca.bradj.questown.town.Claim;
import ca.bradj.questown.town.workstatus.State;
import ca.bradj.roomrecipes.core.space.Position;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.UUID;
import java.util.function.Supplier;

class JobScopedWorkStatusesTest {

    private static final JobID SWORD = new JobID("crafter", "wooden_sword");
    private static final JobID SHOVEL = new JobID("crafter", "wooden_shovel");
    private static final Position TABLE = new Position(1, 1);
    private static final Supplier<Claim> CLAIM =
            () -> new Claim(UUID.randomUUID(), 100);

    private static MapBackedWSC tableWith(State state) {
        MapBackedWSC table = new MapBackedWSC();
        table.setJobBlockState(TABLE, state);
        return table;
    }

    private static JobScopedWorkStatuses<Position, Boolean> shovelView(
            MapBackedWSC table
    ) {
        return new JobScopedWorkStatuses<>(table, SHOVEL);
    }

    @Test
    void canClaim_refusesBlock_whenItsProgressNamesAnotherJob() {
        MapBackedWSC table = tableWith(State.freshAtState(1).workedBy(SWORD));

        Assertions.assertFalse(shovelView(table).canClaim(TABLE, CLAIM));
    }

    @Test
    void canClaim_allowsBlock_whenItsProgressNamesThisJob() {
        MapBackedWSC table = tableWith(State.freshAtState(1).workedBy(SHOVEL));

        Assertions.assertTrue(shovelView(table).canClaim(TABLE, CLAIM));
    }

    @Test
    void canClaim_allowsBlock_whenItsProgressNamesNoJob() {
        MapBackedWSC table = tableWith(State.freshAtState(1));

        Assertions.assertTrue(shovelView(table).canClaim(TABLE, CLAIM));
    }

    @Test
    void canClaim_allowsBlock_whenItHasNoState() {
        Assertions.assertTrue(
                shovelView(new MapBackedWSC()).canClaim(TABLE, CLAIM)
        );
    }

    @Test
    void canClaim_refusesBlock_whenTheStoreRefusesTheClaim() {
        MapBackedWSC claimedByAnotherVillager = new MapBackedWSC() {
            @Override
            public boolean canClaim(
                    Position position,
                    Supplier<Claim> makeClaim
            ) {
                return false;
            }
        };

        Assertions.assertFalse(
                shovelView(claimedByAnotherVillager).canClaim(TABLE, CLAIM)
        );
    }

    @Test
    void setJobBlockState_namesThisJob_soOtherJobsLeaveTheBlockAlone() {
        MapBackedWSC table = new MapBackedWSC();

        shovelView(table).setJobBlockState(TABLE, State.freshAtState(1));

        Assertions.assertEquals(SHOVEL, table.getJobBlockState(TABLE).job());
    }

    @Test
    void setJobBlockStateWithTimer_namesThisJob_andKeepsTheTimer() {
        MapBackedWSC table = new MapBackedWSC();

        shovelView(table).setJobBlockStateWithTimer(
                TABLE, State.freshAtState(1), 40
        );

        Assertions.assertEquals(SHOVEL, table.getJobBlockState(TABLE).job());
        Assertions.assertEquals(40, table.getTimer(TABLE));
    }

    @Test
    void setJobBlockState_freshState_namesNoJob_soTheBlockIsFreeAgain() {
        MapBackedWSC table = tableWith(State.freshAtState(1).workedBy(SHOVEL));

        shovelView(table).setJobBlockState(TABLE, State.fresh());

        Assertions.assertNull(table.getJobBlockState(TABLE).job());
    }
}
