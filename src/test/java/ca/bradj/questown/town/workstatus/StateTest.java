package ca.bradj.questown.town.workstatus;

import ca.bradj.questown.jobs.JobID;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.function.Function;

class StateTest {

    private static final String MAT = "welcome_mat_block@-13,64,10";
    private static final JobID SWORD = new JobID("crafter", "wooden_sword");
    private static final JobID SHOVEL = new JobID("crafter", "wooden_shovel");

    @Test
    void seededOrFresh_unseededBlock_isFreshStateZero_soTheVillagerCanTakeItsFirstSupplies() {
        Function<String, State> unseeded = pos -> null;

        State s = State.seededOrFresh(unseeded, MAT);

        Assertions.assertEquals(State.freshAtState(0), s);
        Assertions.assertEquals(0, s.ingredientCount());
        Assertions.assertFalse(s.hasWorkLeft());
    }

    @Test
    void seededOrFresh_seededBlock_keepsItsState() {
        State seeded = State.freshAtState(1);
        Function<String, State> seededLookup = pos -> seeded;

        Assertions.assertSame(seeded, State.seededOrFresh(seededLookup, MAT));
    }

    @Test
    void workedBy_freshState_namesNoJob_soAnyJobMayStartTheBlock() {
        Assertions.assertNull(State.fresh().workedBy(SWORD).job());
    }

    @Test
    void workedBy_stateWithProgress_namesTheJob() {
        State s = State.freshAtState(1).workedBy(SWORD);

        Assertions.assertEquals(SWORD, s.job());
    }

    @Test
    void workedBy_stateZeroWithIngredients_namesTheJob_becauseItHoldsMaterials() {
        State s = State.fresh().setCount(1).workedBy(SWORD);

        Assertions.assertEquals(SWORD, s.job());
    }

    @Test
    void workedBy_stateOfAnotherJob_namesTheNewJob() {
        State s = State.freshAtState(1).workedBy(SWORD).workedBy(SHOVEL);

        Assertions.assertEquals(SHOVEL, s.job());
    }

    @Test
    void isOpenTo_noState_isOpen_becauseNoWorkWasDone() {
        Assertions.assertTrue(State.isOpenTo(null, SHOVEL));
    }

    @Test
    void isOpenTo_stateNamingNoJob_isOpen() {
        Assertions.assertTrue(State.isOpenTo(State.freshAtState(1), SHOVEL));
    }

    @Test
    void isOpenTo_stateNamingThisJob_isOpen() {
        State sword = State.freshAtState(1).workedBy(SWORD);

        Assertions.assertTrue(State.isOpenTo(sword, SWORD));
    }

    @Test
    void isOpenTo_stateNamingAnotherJob_isClosed() {
        State sword = State.freshAtState(1).workedBy(SWORD);

        Assertions.assertFalse(State.isOpenTo(sword, SHOVEL));
    }
}
