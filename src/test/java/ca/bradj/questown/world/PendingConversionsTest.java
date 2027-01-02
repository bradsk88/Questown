package ca.bradj.questown.world;

import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class PendingConversionsTest {

    private static final String SNACKS = "villager_snacks";
    private static final String OTHER_MOD_KEY = "othermod:heat";

    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.CsvSource({"0,0", "1,1", "5,2"})
    void newInputRetainsOnlyEarlierBatchesStillInTheFurnace(int output, int expected) {
        CompoundTag data = new CompoundTag();
        PendingConversions.add(data, SNACKS);
        PendingConversions.add(data, SNACKS);

        PendingConversions.limitToOutput(data, output);

        Assertions.assertEquals(expected, PendingConversions.read(data, SNACKS));
    }

    @Test
    void add_thenRead_countsEachPendingLoad() {
        CompoundTag data = new CompoundTag();

        PendingConversions.add(data, SNACKS);
        PendingConversions.add(data, SNACKS);

        Assertions.assertEquals(2, PendingConversions.read(data, SNACKS));
    }

    @Test
    void trySpend_withNothingPending_spendsNothing_soTheLoadComesOutUnconverted() {
        CompoundTag data = new CompoundTag();

        boolean spent = PendingConversions.trySpend(data, SNACKS);

        Assertions.assertFalse(spent);
        Assertions.assertEquals(0, PendingConversions.read(data, SNACKS));
    }

    @Test
    void trySpend_ofTheLastLoad_leavesNoPendingDataBehind_soTheBlockSavesClean() {
        CompoundTag data = new CompoundTag();
        PendingConversions.add(data, SNACKS);

        boolean spent = PendingConversions.trySpend(data, SNACKS);

        Assertions.assertTrue(spent);
        Assertions.assertTrue(data.isEmpty());
    }

    @Test
    void copyOf_keepsOnlyPendingConversions_notTheBlocksOtherData() {
        CompoundTag data = new CompoundTag();
        data.putInt(OTHER_MOD_KEY, 7);
        PendingConversions.add(data, SNACKS);

        CompoundTag copy = PendingConversions.copyOf(data);

        Assertions.assertEquals(1, PendingConversions.read(copy, SNACKS));
        Assertions.assertFalse(copy.contains(OTHER_MOD_KEY));
    }

    @Test
    void replace_writesBackTheWarpsCounts_andKeepsTheBlocksOtherData() {
        CompoundTag target = new CompoundTag();
        target.putInt(OTHER_MOD_KEY, 7);
        PendingConversions.add(target, SNACKS);
        CompoundTag afterWarp = new CompoundTag();
        PendingConversions.add(afterWarp, SNACKS);
        PendingConversions.add(afterWarp, SNACKS);
        PendingConversions.add(afterWarp, SNACKS);

        PendingConversions.replace(target, afterWarp);

        Assertions.assertEquals(3, PendingConversions.read(target, SNACKS));
        Assertions.assertEquals(7, target.getInt(OTHER_MOD_KEY));
    }
}
