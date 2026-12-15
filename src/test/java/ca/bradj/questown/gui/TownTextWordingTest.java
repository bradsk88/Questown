package ca.bradj.questown.gui;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** Wording from the 2026-12-14 playtest: say what the player gets, no raw coordinates, food the diner can eat. */
class TownTextWordingTest {

    private static final Path LANG = Path.of("src/main/resources/assets/questown/lang/en_us.json");

    private static String text(String key) throws IOException {
        JsonObject lang = JsonParser.parseString(Files.readString(LANG)).getAsJsonObject();
        return lang.get(key).getAsString();
    }

    @Test
    void roomCreated_namesTheRoomOnly() throws IOException {
        // TownMessages.roomRecipeCreated passes one argument: the room's name.
        Assertions.assertEquals("%s created", text("messages.building.recipe_created"));
    }

    @Test
    void firstArrival_saysAVillagerIsComing() throws IOException {
        Assertions.assertEquals(
                "A new villager will arrive in the morning",
                text("gui.status.villager_arriving_morning.first")
        );
    }

    @Test
    void dinerWithNoFood_saysReadyToEat() throws IOException {
        // Raw meat isn't villager food, so "any food" was wrong with raw meat in storage.
        Assertions.assertEquals(
                "They can't find any ready-to-eat food in storage.",
                text("tooltips.villagers.job.diner.status_2.NO_SUPPLIES")
        );
    }
}
