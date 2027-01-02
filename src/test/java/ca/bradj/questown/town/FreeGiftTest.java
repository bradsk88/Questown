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

class FreeGiftTest {

    private static final Path CONTENTS_TABLE = Path.of(
            "src/main/resources/data/questown/loot_tables/gameplay",
            "free_gift.json"
    );
    private static final Path LANG =
            Path.of("src/main/resources/assets/questown/lang/en_us.json");
    private static final List<String> WHOLE_GIFT =
            List.of("20 minecraft:carrot", "10 minecraft:coal", "3 minecraft:white_wool");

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
        List<ItemStack> stacks = new ArrayList<>();
        for (int i = 0; i < c.getContainerSize(); i++) {
            stacks.add(c.getItem(i));
        }
        return describe(stacks);
    }

    private static List<String> describe(List<ItemStack> stacks) {
        return stacks.stream()
                .filter(s -> !s.isEmpty())
                .map(s -> s.getCount() + " " + s.getItem())
                .toList();
    }

    private static FreeGift.Outcome claimOffered(
            List<SimpleContainer> containers,
            List<ItemStack> toPlayer
    ) {
        return FreeGift.claim(
                FreeGift.Availability.OFFERED, gift(), containers,
                toPlayer::add
        );
    }

    @Test
    void containersWithRoom_getEveryStackSoThePlayerGetsNone() {
        SimpleContainer chest = new SimpleContainer(27);
        List<ItemStack> toPlayer = new ArrayList<>();

        FreeGift.Outcome outcome = claimOffered(List.of(chest), toPlayer);

        assertEquals(FreeGift.Outcome.CONTAINERS, outcome);
        assertEquals(WHOLE_GIFT, describe(chest));
        assertTrue(toPlayer.isEmpty());
    }

    @Test
    void stacksSpreadOverContainers_whenNoneHoldsAllOfThem() {
        SimpleContainer first = new SimpleContainer(2);
        SimpleContainer second = new SimpleContainer(1);

        FreeGift.Outcome outcome =
                claimOffered(List.of(first, second), new ArrayList<>());

        assertEquals(FreeGift.Outcome.CONTAINERS, outcome);
        assertEquals(List.of("20 minecraft:carrot", "10 minecraft:coal"), describe(first));
        assertEquals(List.of("3 minecraft:white_wool"), describe(second));
    }

    @Test
    void tooFewEmptySlots_playerGetsTheWholeGiftSoNoneIsSplit() {
        SimpleContainer chest = new SimpleContainer(3);
        chest.setItem(0, new ItemStack(Items.STONE));
        List<ItemStack> toPlayer = new ArrayList<>();

        FreeGift.Outcome outcome = claimOffered(List.of(chest), toPlayer);

        assertEquals(FreeGift.Outcome.PLAYER, outcome);
        assertEquals(List.of("1 minecraft:stone"), describe(chest));
        assertEquals(WHOLE_GIFT, describe(toPlayer));
    }

    @Test
    void secondClaim_placesNothingBecauseTheGiftIsOncePerTown() {
        SimpleContainer chest = new SimpleContainer(27);
        List<ItemStack> toPlayer = new ArrayList<>();

        FreeGift.Outcome outcome = FreeGift.claim(
                FreeGift.Availability.CLAIMED, gift(), List.of(chest),
                toPlayer::add
        );

        assertEquals(FreeGift.Outcome.ALREADY_CLAIMED, outcome);
        assertFalse(outcome.claimed());
        assertTrue(describe(chest).isEmpty());
        assertTrue(toPlayer.isEmpty());
    }

    @Test
    void townWithoutVillagers_placesNothingBecauseTheTabIsNotShownYet() {
        List<ItemStack> toPlayer = new ArrayList<>();

        FreeGift.Outcome outcome = FreeGift.claim(
                FreeGift.Availability.NOT_OFFERED, gift(),
                List.of(new SimpleContainer(27)), toPlayer::add
        );

        assertEquals(FreeGift.Outcome.NOT_OFFERED, outcome);
        assertFalse(outcome.claimed());
        assertTrue(toPlayer.isEmpty());
    }

    @Test
    void missingContents_staysUnclaimedSoAFixedTableCanStillBeClaimed() {
        FreeGift.Outcome outcome = FreeGift.claim(
                FreeGift.Availability.OFFERED, ImmutableList.of(),
                List.of(new SimpleContainer(27)), s -> {}
        );

        assertEquals(FreeGift.Outcome.NO_CONTENTS, outcome);
        assertFalse(outcome.claimed());
    }

    @Test
    void everyOutcome_hasAnEnglishChatLine() throws IOException {
        JsonObject english = JsonParser.parseString(Files.readString(LANG))
                .getAsJsonObject();
        for (FreeGift.Outcome outcome : FreeGift.Outcome.values()) {
            assertTrue(english.has(outcome.messageKey()),
                    outcome.messageKey());
        }
    }

    @Test
    void contentsTable_isTwentyCarrotsTenCoalThreeWhiteWool()
            throws IOException {
        List<String> stacks = stacksIn(Files.readString(CONTENTS_TABLE));

        assertEquals(List.of(
                "20 minecraft:carrot",
                "10 minecraft:coal",
                "3 minecraft:white_wool"
        ), stacks);
    }

    private static List<String> stacksIn(String lootTableJson) {
        List<String> stacks = new ArrayList<>();
        JsonArray pools = JsonParser.parseString(lootTableJson)
                .getAsJsonObject()
                .getAsJsonArray("pools");
        for (JsonElement pool : pools) {
            JsonObject entry = pool.getAsJsonObject()
                    .getAsJsonArray("entries")
                    .get(0).getAsJsonObject();
            int count = entry.getAsJsonArray("functions").get(0)
                    .getAsJsonObject().get("count").getAsInt();
            stacks.add(count + " " + entry.get("name").getAsString());
        }
        return stacks;
    }
}
