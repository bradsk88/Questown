package ca.bradj.questown.gui;

import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.function.Predicate;

/** A recipe with an unlocking quest shows once that quest is posted; a key block once a posted room needs it. */
class FlagCraftGatesTest {

    private static final ResourceLocation MINESHAFT = new ResourceLocation("questown", "block_room/block.questown.mineshaft");

    @Test
    void ungated_alwaysShows() {
        Assertions.assertTrue(FlagCraftGates.visible(null, List.of()));
    }

    @Test
    void gated_hiddenUntilItsQuestIsPosted() {
        Assertions.assertFalse(FlagCraftGates.visible(MINESHAFT, List.of(new ResourceLocation("questown", "bedroom"))));
        Assertions.assertTrue(FlagCraftGates.visible(MINESHAFT, List.of(MINESHAFT)));
    }

    @Test
    void keyBlock_hiddenUntilAPostedRoomNeedsIt() {
        List<Predicate<String>> bedroom = List.of("bed"::equals);
        List<Predicate<String>> bakery = List.of("bread_oven"::equals, "food_display"::equals);
        Assertions.assertFalse(FlagCraftGates.neededByRoom("bread_oven", List.of()));
        Assertions.assertFalse(FlagCraftGates.neededByRoom("bread_oven", List.of(bedroom)));
        Assertions.assertTrue(FlagCraftGates.neededByRoom("bread_oven", List.of(bedroom, bakery)));
        Assertions.assertTrue(FlagCraftGates.neededByRoom("food_display", List.of(bakery)));
    }

    @Test
    void cosmetic_hiddenUntilPastOnboarding() {
        Assertions.assertFalse(FlagCraftGates.visibleAfterOnboarding(true, false));
        Assertions.assertTrue(FlagCraftGates.visibleAfterOnboarding(true, true));
    }

    @Test
    void notCosmetic_ignoresOnboarding() {
        Assertions.assertTrue(FlagCraftGates.visibleAfterOnboarding(false, false));
    }
}
