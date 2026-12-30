package ca.bradj.questown.gui;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BopTakeButtonTest {

    @Test
    void hidden_onlyWhenTheFlagHoldsNoBlocks_soThereIsNothingToTake() {
        assertEquals(
                List.of(false, true, true),
                List.of(
                        BopTakeButton.shows(0),
                        BopTakeButton.shows(1),
                        BopTakeButton.shows(64)
                )
        );
    }

    @Test
    void firstPress_asksTheServer_andWaitsForItsAnswer() {
        BopTakeButton button = new BopTakeButton();

        assertTrue(button.press(2));
        assertFalse(button.active());
    }

    @Test
    void secondPressBeforeTheSync_asksNothing_soOneClickTakesOneBlock() {
        BopTakeButton button = new BopTakeButton();
        button.press(2);

        assertFalse(button.press(2));
    }

    @Test
    void pressAfterTheSync_asksAgain_sinceTheScreenStaysOpen() {
        BopTakeButton button = new BopTakeButton();
        button.press(2);

        button.onDepositsSynced();

        assertTrue(button.active());
        assertTrue(button.press(1));
    }

    @Test
    void pressWithNoBlocks_asksNothing_andStaysActive() {
        BopTakeButton button = new BopTakeButton();

        assertFalse(button.press(0));
        assertTrue(button.active());
    }
}
