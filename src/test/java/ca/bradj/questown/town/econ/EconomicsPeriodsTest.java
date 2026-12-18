package ca.bradj.questown.town.econ;

import ca.bradj.questown.gui.ItemEconomicsData;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.List;

class EconomicsPeriodsTest {

    @Test
    void pastDay_countsOnlyTheLastDay_mostNeededFirst() {
        EconomicsPeriods p = new EconomicsPeriods();
        p.register(100, "coal");
        p.register(30_000, "coal");
        p.register(40_000, "food");
        p.register(40_500, "food");
        Assertions.assertEquals(
                List.of(new ItemEconomicsData("food", 2), new ItemEconomicsData("coal", 1)),
                p.pastDay(41_000)
        );
    }

    @Test
    void pastDay_isEmptyAfterADayWithNoNeeds() {
        EconomicsPeriods p = new EconomicsPeriods();
        p.register(1_000, "coal");
        Assertions.assertEquals(List.of(), p.pastDay(1_000 + EconomicsPeriods.DAY_TICKS));
    }

    @Test
    void allTime_keepsEveryNeed_evenPastADay() {
        EconomicsPeriods p = new EconomicsPeriods();
        p.register(100, "coal");
        p.register(100_000, "coal");
        p.register(200_000, "coal");
        p.register(200_000, "food");
        Assertions.assertEquals(
                List.of(new ItemEconomicsData("coal", 3), new ItemEconomicsData("food", 1)),
                p.allTime()
        );
    }

    @Test
    void loadedCounts_readTheSameAsRegistered() {
        EconomicsPeriods saved = new EconomicsPeriods();
        saved.register(100, "coal");
        saved.register(5_000, "coal");
        saved.register(5_100, "food");

        EconomicsPeriods loaded = new EconomicsPeriods();
        saved.allTimeCounts().forEach(loaded::loadAllTime);
        saved.daySlotCounts().forEach((slot, counts) -> counts.forEach((k, v) -> loaded.loadSlot(slot, k, v)));

        Assertions.assertEquals(saved.allTime(), loaded.allTime());
        Assertions.assertEquals(saved.pastDay(6_000), loaded.pastDay(6_000));
    }
}
