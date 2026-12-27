package ca.bradj.questown.gui;

import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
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
    void keyBlock_neededOnlyByThePostedRoomsThatHoldIt() {
        List<Predicate<String>> bedroom = List.of("bed"::equals);
        List<Predicate<String>> bakery = List.of("bread_oven"::equals, "food_display"::equals);
        List<Predicate<String>> kitchen = List.of("bread_oven"::equals);
        Map<String, List<Predicate<String>>> posted = new LinkedHashMap<>();
        Assertions.assertEquals(List.of(), FlagCraftGates.roomsNeeding("bread_oven", posted));
        posted.put("bedroom", bedroom);
        Assertions.assertEquals(List.of(), FlagCraftGates.roomsNeeding("bread_oven", posted));
        posted.put("bakery", bakery);
        posted.put("kitchen", kitchen);
        Assertions.assertEquals(List.of("bakery", "kitchen"), FlagCraftGates.roomsNeeding("bread_oven", posted));
        Assertions.assertEquals(List.of("bakery"), FlagCraftGates.roomsNeeding("food_display", posted));
    }
}
