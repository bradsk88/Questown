package ca.bradj.questown.gui;

import ca.bradj.questown.town.special.SpecialQuests;
import com.google.gson.JsonParser;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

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
                "Villagers can't stack items: each item they store takes its own slot.",
                JsonParser.parseString(lang).getAsJsonObject().get(key).getAsString()
        );
    }

    @Test
    void otherRooms_haveNoNote() {
        assertNull(RoomQuestTooltipKeys.noteFor(new ResourceLocation("questown", "store_room_medium")));
        assertNull(RoomQuestTooltipKeys.noteFor(new ResourceLocation("questown", "bedroom")));
        assertNull(RoomQuestTooltipKeys.noteFor(null));
    }
}
