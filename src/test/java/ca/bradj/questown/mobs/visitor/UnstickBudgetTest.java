package ca.bradj.questown.mobs.visitor;

import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class UnstickBudgetTest {

    private static final BlockPos CHEST = new BlockPos(-20, 64, -15);
    private static final BlockPos FLAG = new BlockPos(0, 64, 0);

    private static void failOnce(UnstickBudget b) {
        b.startWalk(CHEST);
        b.failedUnstick();
    }

    @Test
    void shovesOnTheSameTargetAddUpAcrossWalks() {
        // A walk times out (or a shove clears the path) after each failure; the count must survive that.
        UnstickBudget b = new UnstickBudget();
        for (int i = 0; i < UnstickBudget.MAX_UNSTICK_ATTEMPTS; i++) {
            Assertions.assertFalse(b.isSpent());
            failOnce(b);
        }
        Assertions.assertTrue(b.isSpent());
    }

    @Test
    void aTargetAStepAwayIsTheSameTarget() {
        UnstickBudget b = new UnstickBudget();
        failOnce(b);
        failOnce(b);
        b.startWalk(CHEST.east());
        b.failedUnstick();
        Assertions.assertTrue(b.isSpent());
    }

    @Test
    void aNewTargetGetsEveryShoveAgain() {
        UnstickBudget b = new UnstickBudget();
        failOnce(b);
        failOnce(b);
        b.startWalk(FLAG);
        b.failedUnstick();
        Assertions.assertFalse(b.isSpent());
    }

    @Test
    void afterGivingUp_aPathToThatTargetKeepsTheBubble() {
        UnstickBudget b = new UnstickBudget();
        for (int i = 0; i < UnstickBudget.MAX_UNSTICK_ATTEMPTS; i++) {
            failOnce(b);
        }
        b.giveUp();
        Assertions.assertFalse(b.pathClearsBubble(CHEST));
        // It may try again: the shoves start over.
        Assertions.assertFalse(b.isSpent());
    }

    @Test
    void afterGivingUp_aPathToAnotherTargetClearsTheBubble() {
        UnstickBudget b = new UnstickBudget();
        failOnce(b);
        b.giveUp();
        Assertions.assertTrue(b.pathClearsBubble(FLAG));
        // ...and the old target no longer holds it either.
        Assertions.assertTrue(b.pathClearsBubble(CHEST));
    }

    @Test
    void withoutGivingUp_aPathClearsTheBubble() {
        // A bubble from "no path at all" (a blocked door) still clears once a path appears.
        Assertions.assertTrue(new UnstickBudget().pathClearsBubble(CHEST));
    }

    @Test
    void arrivingStartsOver() {
        UnstickBudget b = new UnstickBudget();
        failOnce(b);
        failOnce(b);
        b.giveUp();
        b.reset();
        Assertions.assertTrue(b.pathClearsBubble(CHEST));
        failOnce(b);
        Assertions.assertFalse(b.isSpent());
    }
}
