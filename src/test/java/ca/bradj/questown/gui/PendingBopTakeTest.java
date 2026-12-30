package ca.bradj.questown.gui;

import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PendingBopTakeTest {

    private static final BlockPos FLAG = new BlockPos(-2177, 64, -2288);
    private static final BlockPos OTHER_FLAG = new BlockPos(10, 64, 10);

    private static PendingBopTake waitingTake() {
        PendingBopTake take = new PendingBopTake();
        take.tryStartTake(2);
        return take;
    }

    @Test
    void hidden_onlyWhenTheFlagHoldsNoBlocks_soThereIsNothingToTake() {
        assertEquals(
                List.of(false, true, true),
                List.of(
                        PendingBopTake.isShownFor(0),
                        PendingBopTake.isShownFor(1),
                        PendingBopTake.isShownFor(64)
                )
        );
    }

    @Test
    void firstTake_asksTheServer_andWaitsForItsAnswer() {
        PendingBopTake take = new PendingBopTake();

        assertTrue(take.tryStartTake(2));
        assertFalse(take.allowsAnotherTake());
    }

    @Test
    void secondTakeBeforeTheSync_asksNothing_soOneClickTakesOneBlock() {
        assertFalse(waitingTake().tryStartTake(2));
    }

    @Test
    void takeAfterThisFlagsSync_asksAgain_sinceTheScreenStaysOpen() {
        PendingBopTake take = waitingTake();

        assertTrue(take.acceptSync(FLAG, FLAG));
        assertTrue(take.allowsAnotherTake());
        assertTrue(take.tryStartTake(1));
    }

    @Test
    void syncForAnotherFlag_isRefused_andKeepsWaiting_becauseItIsNotTheReply() {
        PendingBopTake take = waitingTake();

        assertFalse(take.acceptSync(FLAG, OTHER_FLAG));
        assertFalse(take.allowsAnotherTake());
    }

    @Test
    void syncWithNoTakeWaiting_isAccepted_soOtherChangesStillShow() {
        PendingBopTake take = new PendingBopTake();

        assertTrue(take.acceptSync(FLAG, FLAG));
        assertTrue(take.allowsAnotherTake());
    }

    @Test
    void takeWithNoBlocks_asksNothing_andAllowsAnother_becauseNothingWaits() {
        PendingBopTake take = new PendingBopTake();

        assertFalse(take.tryStartTake(0));
        assertTrue(take.allowsAnotherTake());
    }

    @Test
    void cancelledWait_allowsAnotherTake_soALostReplyCannotLockTheButton() {
        PendingBopTake take = waitingTake();

        take.cancelWait();

        assertTrue(take.allowsAnotherTake());
    }
}
