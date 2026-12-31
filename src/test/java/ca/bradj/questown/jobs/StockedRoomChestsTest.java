package ca.bradj.questown.jobs;

import ca.bradj.questown.ForgeChestTags;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import net.minecraft.util.profiling.InactiveProfiler;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Stock jobs put items into the chest of a stocked room. An ender chest
 * holds no items of its own, so an insert into it fails and the item is lost.
 */
class StockedRoomChestsTest {

    private static final BlockPos POS = new BlockPos(0, 64, 0);

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @BeforeEach
    void bindForgeChestTags() {
        ForgeChestTags.bind();
    }

    static Stream<String> jobsThatFillAContainer() {
        return StockJobFiles.fillingAContainer().keySet().stream();
    }

    @Test
    void forgeWoodenChests_areChestAndTrappedChest_soEachHasItsOwnItems() {
        Assertions.assertEquals(
                Set.of("minecraft:chest", "minecraft:trapped_chest"),
                ForgeChestTags.itemIds(ForgeChestTags.WOODEN)
        );
    }

    @Test
    void forgeChests_holdTheEnderChest_soAStockJobCannotAskForThem() {
        Assertions.assertTrue(ForgeChestTags.itemIds(ForgeChestTags.ALL)
                                            .contains("minecraft:ender_chest"));
    }

    @Test
    void jobsThatFillAContainer_includeEveryStockJob_soTheCasesAreNotEmpty() {
        Assertions.assertEquals(
                List.of(
                        "baker_stock_coal", "baker_stock_wheat",
                        "cook_stock_fuel", "cook_stock_ingredients"
                ),
                jobsThatFillAContainer().toList()
        );
    }

    @ParameterizedTest
    @MethodSource("jobsThatFillAContainer")
    void jobThatFillsAContainer_asksForWoodenChests_soItsInsertsLand(
            String file
    ) {
        JsonObject job = StockJobFiles.fillingAContainer().get(file);
        Assertions.assertEquals(
                "#" + ForgeChestTags.WOODEN, StockJobFiles.blockId(job));
    }

    @ParameterizedTest
    @MethodSource("jobsThatFillAContainer")
    void loadedStockJob_takesWoodenChestsNotAnEnderChest_soNoItemIsLost(
            String file
    ) {
        Work job = loadedJob(StockJobFiles.fillingAContainer().get(file));
        Assertions.assertFalse(isJobBlock(job, Blocks.ENDER_CHEST));
        Assertions.assertTrue(isJobBlock(job, Blocks.CHEST));
        Assertions.assertTrue(isJobBlock(job, Blocks.TRAPPED_CHEST));
    }

    private static Work loadedJob(JsonObject json) {
        JobID id = StockJobFiles.jobId(json);
        Map<ResourceLocation, JsonElement> files = new LinkedHashMap<>();
        files.put(new ResourceLocation("questown_jobs/" + id.jobId()), json);
        ResourceJobLoader.ReloadListener listener = ResourceJobLoader.LISTENER;
        listener.apply(files, null, InactiveProfiler.INSTANCE);
        Work job = listener.getJobs().get(id);
        Assertions.assertNotNull(job, id.toString());
        return job;
    }

    private static boolean isJobBlock(Work job, Block block) {
        return job.isJobBlockAt(
                ServerJobsRegistry.blockInfo(block.defaultBlockState(), null),
                POS
        );
    }
}
