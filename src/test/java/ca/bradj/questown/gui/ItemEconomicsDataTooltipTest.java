package ca.bradj.questown.gui;

import ca.bradj.questown.mc.Compat;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class ItemEconomicsDataTooltipTest {

    private static String keyOf(int timesNeeded) {
        var contents = ItemEconomicsData.neededTooltip(Compat.literal("Coal"), timesNeeded).getContents();
        return ((TranslatableContents) contents).getKey();
    }

    @Test
    void aSingleNeedReadsOnce() {
        Assertions.assertEquals("questown.menu.needs_once_in_past_day", keyOf(1));
    }

    @Test
    void severalNeedsReadTimes() {
        Assertions.assertEquals("questown.menu.needs_in_past_day", keyOf(6));
    }

    private static String allTimeKeyOf(int timesNeeded) {
        var contents = ItemEconomicsData.neededAllTimeTooltip(Compat.literal("Coal"), timesNeeded).getContents();
        return ((TranslatableContents) contents).getKey();
    }

    @Test
    void allTime_aSingleNeedReadsOnce() {
        Assertions.assertEquals("questown.menu.needs_once_all_time", allTimeKeyOf(1));
    }

    @Test
    void allTime_severalNeedsReadTimes() {
        Assertions.assertEquals("questown.menu.needs_all_time", allTimeKeyOf(6));
    }
}
