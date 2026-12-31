package ca.bradj.questown.gui;

import ca.bradj.questown.jobs.JobID;
import ca.bradj.questown.town.VillagerStatsData;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

// The menu's network data stands alone; the entity id is only used when the entity is still there.
class VillagerMenusPayloadTest {

    private static final UUID VILLAGER = UUID.fromString("0e5f0a3c-8a18-4f2e-9d41-1b6c0d12e5aa");

    @BeforeAll
    static void boot() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private static VillagerMenusPayload sample() {
        return sample(true, Map.of("hunter", Ingredient.of(Items.IRON_SWORD)));
    }

    private static VillagerMenusPayload sample(
            boolean canChooseJobAtSchool,
            Map<String, Ingredient> rootIcons
    ) {
        return new VillagerMenusPayload(
                1234,
                VILLAGER,
                new JobID("gatherer", "downtime"),
                9,
                List.of(),
                new BlockPos(1, 64, -2),
                new VillagerStatsData(0.75f, 3, 100, 0.8f, 0.1f, 2, com.google.common.collect.ImmutableList.of("questown:sleepless")),
                VillagerEconomicsData.none(),
                true,
                true,
                false,
                false,
                List.of(true, false, true, false, false, false, false, false),
                "Villager 2",
                true,
                new RootOffers(List.of("miner"), List.of("hunter")),
                false,
                VillagerListBehaviour.CHANGE_ROOT.changeRootTab(),
                3,
                canChooseJobAtSchool,
                rootIcons
        );
    }

    @Test
    void payloadRoundTripsThroughNetwork() {
        VillagerMenusPayload p = sample();
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        p.write(buf);
        VillagerMenusPayload r = VillagerMenusPayload.read(buf);

        assertEquals(p.entityId, r.entityId);
        assertEquals(VILLAGER, r.villager);
        assertEquals("gatherer", r.jobId.rootId());
        assertEquals("downtime", r.jobId.jobId());
        assertEquals(9, r.invSize);
        assertTrue(r.quests.isEmpty());
        assertEquals(new BlockPos(1, 64, -2), r.flagPos);
        assertEquals(0.75f, r.stats.fullnessPercent());
        assertEquals(3, r.stats.experienceValue());
        assertEquals(100, r.stats.experienceTarget());
        assertEquals(0.8f, r.stats.moodPercent());
        assertEquals(0.1f, r.stats.damageLevelPercent());
        assertEquals(2, r.stats.level());
        assertEquals(List.of("questown:sleepless"), r.stats.moodEffects());
        assertEquals(p.rootOffers, r.rootOffers);
        assertEquals(false, r.showChangeRootTab);
        assertEquals(
                VillagerListBehaviour.CHANGE_ROOT.changeRootTab(),
                r.changeRootTab
        );
        assertEquals(3, r.flagBops);
        assertTrue(
                r.canChooseJobAtSchool,
                "the change-job tab's school button survives the wire"
        );
        assertEquals(
                Items.IRON_SWORD,
                firstItem(r.rootIcons.get("hunter")),
                "the root buttons draw what the server sent"
        );
        assertEquals(p.showBlockOfProgressTab, r.showBlockOfProgressTab);
        assertEquals(p.showSkillsTab, r.showSkillsTab);
        assertEquals(false, r.showInventoryTab);
        assertEquals("Villager 2", r.villagerDisplayName);
        assertEquals(p.jobChangeAlreadyPending, r.jobChangeAlreadyPending);
        assertEquals(List.of(true, false, true, false, false, false, false, false), r.slotLocks);
        assertTrue(r.changeRootAttention, "the change-profession red-dot flag survives the wire");
        assertEquals(0, buf.readableBytes(), "payload must consume exactly what it wrote");
    }

    @Test
    void aTownWithoutASchool_staysWithoutTheButtonAfterTheWire() {
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        sample(false, Map.of()).write(buf);

        VillagerMenusPayload r = VillagerMenusPayload.read(buf);

        assertEquals(false, r.canChooseJobAtSchool);
        assertEquals(0, buf.readableBytes());
    }

    static Stream<Arguments> rootIconSets() {
        return Stream.of(
                Arguments.of(Map.of(), "a menu with no root buttons"),
                Arguments.of(
                        Map.of("hunter", Items.IRON_SWORD),
                        "one root button"
                ),
                Arguments.of(
                        Map.of(
                                "hunter", Items.IRON_SWORD,
                                "gatherer", Items.LEATHER_BOOTS,
                                "cook", Items.FURNACE
                        ),
                        "every offered root's button"
                )
        );
    }

    @ParameterizedTest(name = "{1}")
    @MethodSource("rootIconSets")
    void rootIcons_roundTripThroughNetwork(
            Map<String, Item> icons,
            String why
    ) {
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        sample(true, asIngredients(icons)).write(buf);
        VillagerMenusPayload r = VillagerMenusPayload.read(buf);

        assertEquals(icons, firstItems(r.rootIcons));
        assertEquals(0, buf.readableBytes());
    }

    private static Map<String, Ingredient> asIngredients(
            Map<String, Item> icons
    ) {
        return icons.entrySet().stream().collect(Collectors.toMap(
                Map.Entry::getKey,
                icon -> Ingredient.of(icon.getValue())
        ));
    }

    private static Map<String, Item> firstItems(
            Map<String, Ingredient> icons
    ) {
        return icons.entrySet().stream().collect(Collectors.toMap(
                Map.Entry::getKey,
                icon -> firstItem(icon.getValue())
        ));
    }

    private static Item firstItem(Ingredient icon) {
        return icon.getItems()[0].getItem();
    }
}
