package ca.bradj.questown.town;

import com.google.common.collect.ImmutableList;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A town's free gift goes to its containers when every stack fits in an
 * empty slot, else to the claiming player, and only once.
 */
class FreeGiftTest {

    private static final Path CONTENTS_TABLE = Path.of(
            "src/main/resources/data/questown/loot_tables/gameplay",
            "free_gift.json"
    );

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private static ImmutableList<ItemStack> gift() {
        return ImmutableList.of(
                new ItemStack(Items.CARROT, 20),
                new ItemStack(Items.COAL, 10),
                new ItemStack(Items.WHITE_WOOL, 3)
        );
    }

    private static List<String> describe(SimpleContainer c) {
        List<String> out = new ArrayList<>();
        for (int i = 0; i < c.getContainerSize(); i++) {
            ItemStack s = c.getItem(i);
            if (!s.isEmpty()) {
                out.add(s.getCount() + " " + s.getItem());
            }
        }
        return out;
    }

    @Test
    void storeroomWithRoom_getsEveryStack() {
        SimpleContainer chest = new SimpleContainer(27);
        List<ItemStack> toPlayer = new ArrayList<>();

        FreeGift.Outcome outcome = FreeGift.claim(
                false, gift(), List.of(chest), toPlayer::add
        );

        assertEquals(FreeGift.Outcome.STOREROOM, outcome);
        assertEquals(List.of("20 carrot", "10 coal", "3 white_wool"),
                describe(chest));
        assertTrue(toPlayer.isEmpty());
    }

    @Test
    void stacksSpreadOverContainers_whenNoneHoldsAllOfThem() {
        SimpleContainer first = new SimpleContainer(2);
        SimpleContainer second = new SimpleContainer(1);

        FreeGift.Outcome outcome = FreeGift.claim(
                false, gift(), List.of(first, second), s -> {}
        );

        assertEquals(FreeGift.Outcome.STOREROOM, outcome);
        assertEquals(List.of("20 carrot", "10 coal"), describe(first));
        assertEquals(List.of("3 white_wool"), describe(second));
    }

    @Test
    void tooFewEmptySlots_playerGetsTheWholeGift() {
        SimpleContainer chest = new SimpleContainer(3);
        chest.setItem(0, new ItemStack(Items.STONE));
        List<ItemStack> toPlayer = new ArrayList<>();

        FreeGift.Outcome outcome = FreeGift.claim(
                false, gift(), List.of(chest), toPlayer::add
        );

        assertEquals(FreeGift.Outcome.PLAYER, outcome);
        assertEquals(List.of("1 stone"), describe(chest));
        assertEquals(3, toPlayer.size());
        assertEquals(20, toPlayer.get(0).getCount());
    }

    @Test
    void secondClaim_placesNothing() {
        SimpleContainer chest = new SimpleContainer(27);
        List<ItemStack> toPlayer = new ArrayList<>();

        FreeGift.Outcome outcome = FreeGift.claim(
                true, gift(), List.of(chest), toPlayer::add
        );

        assertEquals(FreeGift.Outcome.ALREADY_CLAIMED, outcome);
        assertFalse(outcome.claimed());
        assertTrue(describe(chest).isEmpty());
        assertTrue(toPlayer.isEmpty());
    }

    @Test
    void noRoomAndNoPlayer_staysUnclaimed() {
        FreeGift.Outcome outcome = FreeGift.claim(
                false, gift(), List.of(), null
        );

        assertEquals(FreeGift.Outcome.NOWHERE, outcome);
        assertFalse(outcome.claimed());
    }

    @Test
    void missingContents_staysUnclaimed() {
        FreeGift.Outcome outcome = FreeGift.claim(
                false, ImmutableList.of(), List.of(new SimpleContainer(27)),
                s -> {}
        );

        assertFalse(outcome.claimed());
    }

    @Test
    void contentsTable_isTwentyCarrotsTenCoalThreeWhiteWool()
            throws IOException {
        String json = Files.readString(CONTENTS_TABLE);
        List<String> stacks = new ArrayList<>();
        JsonArray pools = JsonParser.parseString(json).getAsJsonObject()
                                    .getAsJsonArray("pools");
        for (JsonElement pool : pools) {
            JsonObject entry = pool.getAsJsonObject()
                                   .getAsJsonArray("entries")
                                   .get(0).getAsJsonObject();
            int count = entry.getAsJsonArray("functions").get(0)
                             .getAsJsonObject().get("count").getAsInt();
            stacks.add(count + " " + entry.get("name").getAsString());
        }
        assertEquals(List.of(
                "20 minecraft:carrot",
                "10 minecraft:coal",
                "3 minecraft:white_wool"
        ), stacks);
    }
}
