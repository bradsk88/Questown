package ca.bradj.questown.town.econ;

import ca.bradj.questown.gui.ItemEconomicsData;
import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;

import java.util.HashMap;
import java.util.Map;
import java.util.TreeMap;

/**
 * Unmet need counts per key over real periods: all time, and the past in-game day.
 * The record queue in {@link NoMCEconomics} drops old entries, so it can't count either.
 * The past day is kept in {@link #SLOTS} slots of {@link #SLOT_TICKS} game ticks each,
 * so a count leaves the day view up to one slot late.
 */
public class EconomicsPeriods {

    public static final long DAY_TICKS = 24000;
    public static final long SLOT_TICKS = 1000;
    public static final int SLOTS = (int) (DAY_TICKS / SLOT_TICKS);

    private final Map<String, Integer> allTime = new HashMap<>();
    /** Slot index (tick / SLOT_TICKS) to counts per key in that slot. */
    private final TreeMap<Long, Map<String, Integer>> daySlots = new TreeMap<>();

    public void register(long tick, String key) {
        allTime.merge(key, 1, Integer::sum);
        long slot = tick / SLOT_TICKS;
        daySlots.computeIfAbsent(slot, s -> new HashMap<>()).merge(key, 1, Integer::sum);
        prune(slot);
    }

    private void prune(long currentSlot) {
        daySlots.headMap(currentSlot - SLOTS + 1).clear();
    }

    public ImmutableList<ItemEconomicsData> allTime() {
        return sorted(allTime);
    }

    public ImmutableList<ItemEconomicsData> pastDay(long nowTick) {
        Map<String, Integer> counts = new HashMap<>();
        long fromSlot = nowTick / SLOT_TICKS - SLOTS + 1;
        daySlots.tailMap(fromSlot).values().forEach(m -> m.forEach((k, v) -> counts.merge(k, v, Integer::sum)));
        return sorted(counts);
    }

    private static ImmutableList<ItemEconomicsData> sorted(Map<String, Integer> counts) {
        return counts.entrySet().stream()
                .map(e -> new ItemEconomicsData(e.getKey(), e.getValue()))
                .sorted((x, y) -> Integer.compare(y.timesNeeded(), x.timesNeeded()))
                .collect(ImmutableList.toImmutableList());
    }

    ImmutableMap<String, Integer> allTimeCounts() {
        return ImmutableMap.copyOf(allTime);
    }

    ImmutableMap<Long, Map<String, Integer>> daySlotCounts() {
        return ImmutableMap.copyOf(daySlots);
    }

    void loadAllTime(String key, int count) {
        allTime.put(key, count);
    }

    void loadSlot(long slot, String key, int count) {
        daySlots.computeIfAbsent(slot, s -> new HashMap<>()).put(key, count);
    }
}
