package ca.bradj.questown.gui;

import ca.bradj.questown.town.crafting.TownCraftingRecipe;
import ca.bradj.questown.town.special.SpecialQuests;
import com.google.gson.JsonParser;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class RoomQuestTooltipKeysTest {

    @Test
    void aNewRoomQuest_saysBuild() {
        assertEquals(RoomQuestTooltipKeys.BUILD, RoomQuestTooltipKeys.forQuest(null));
    }

    @Test
    void anUpgradeQuest_saysUpgrade() {
        assertEquals(RoomQuestTooltipKeys.UPGRADE,
                RoomQuestTooltipKeys.forQuest(new ResourceLocation("questown", "store_room")));
    }

    @Test
    void theFirstStoreroom_saysVillagersCantStack() throws IOException {
        // Dev 2026-12-22 22:25: tell the player villagers cannot stack.
        String key = RoomQuestTooltipKeys.noteFor(SpecialQuests.STORE_ROOM_SMALL);
        assertEquals(RoomQuestTooltipKeys.NO_STACKING, key);
        String lang = Files.readString(Path.of("src/main/resources/assets/questown/lang/en_us.json"));
        assertEquals(
                "Villagers can't stack items.",
                JsonParser.parseString(lang).getAsJsonObject().get(key).getAsString()
        );
    }

    @Test
    void otherRooms_haveNoNote() {
        assertNull(RoomQuestTooltipKeys.noteFor(new ResourceLocation("questown", "store_room_medium")));
        assertNull(RoomQuestTooltipKeys.noteFor(new ResourceLocation("questown", "bedroom")));
        assertNull(RoomQuestTooltipKeys.noteFor(null));
    }

    static Stream<Arguments> craftedRoomBlocks() {
        return Stream.of(
                Arguments.of(SpecialQuests.TOWN_GATE,
                        RoomQuestTooltipKeys.WELCOME_MAT,
                        "the town gate is placed as a welcome mat"),
                Arguments.of(SpecialQuests.JOB_BOARD,
                        RoomQuestTooltipKeys.JOB_BOARD,
                        "the job board says to place it near the flag"),
                Arguments.of(TownCraftingRecipe.MINESHAFT_QUEST,
                        RoomQuestTooltipKeys.MINESHAFT,
                        "the mineshaft says to place it in town"),
                Arguments.of(SpecialQuests.EMPTY_ROOM,
                        RoomQuestTooltipKeys.EMPTY_ROOM,
                        "the empty room says how to build a room")
        );
    }

    @ParameterizedTest(name = "{2}")
    @MethodSource("craftedRoomBlocks")
    void forCraftedRoomBlock_saysHowToPlaceThatBlock(
            ResourceLocation wantedId,
            String expected,
            String why
    ) {
        assertEquals(
                expected, RoomQuestTooltipKeys.forCraftedRoomBlock(wantedId)
        );
    }
}
