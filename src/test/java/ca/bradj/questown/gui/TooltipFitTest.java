package ca.bradj.questown.gui;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** A tooltip's lines are wrapped to the wider side of the cursor, so the box stays on screen. */
class TooltipFitTest {

    @Test
    void narrowWindow_cursorRightOfMiddle_wrapsToTheLeftSpace() {
        // The 313-wide window, cursor over a Town Crafting "Craft" button: 200 fits neither side.
        assertEquals(181, TooltipFit.maxLineWidth(313, 200));
    }

    @Test
    void narrowWindow_cursorLeftOfMiddle_wrapsToTheRightSpace() {
        assertEquals(198, TooltipFit.maxLineWidth(313, 100));
    }

    @Test
    void wideWindow_keepsTheUsualWidth() {
        assertEquals(TooltipFit.MAX_WIDTH, TooltipFit.maxLineWidth(1000, 500));
    }

    @Test
    void neverNarrowerThanTheMinimum() {
        assertEquals(TooltipFit.MIN_WIDTH, TooltipFit.maxLineWidth(100, 50));
    }
}
