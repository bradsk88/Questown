package ca.bradj.questown.world;

import net.minecraft.nbt.CompoundTag;

/**
 * The pending conversions a block keeps in its persistent data, one count per
 * conversion id.
 */
final class PendingConversions {
    private static final String KEY = "questown:pending_conversions";

    private PendingConversions() {
    }

    static int read(CompoundTag persistentData, String conversionId) {
        return persistentData.getCompound(KEY).getInt(conversionId);
    }

    /** When a fresh input goes in, only the output still in the furnace can belong to earlier batches. */
    static void limitToOutput(CompoundTag data, int remaining) {
        CompoundTag counts = data.getCompound(KEY);
        for (String id : java.util.Set.copyOf(counts.getAllKeys())) {
            if (counts.getInt(id) > remaining) {
                write(data, id, remaining);
            }
        }
    }

    static void add(CompoundTag persistentData, String conversionId) {
        int pending = read(persistentData, conversionId);
        write(persistentData, conversionId, pending + 1);
    }

    /** Spends one pending conversion; false when there was none to spend. */
    static boolean trySpend(CompoundTag persistentData, String conversionId) {
        int pending = read(persistentData, conversionId);
        if (pending <= 0) {
            return false;
        }
        write(persistentData, conversionId, pending - 1);
        return true;
    }

    /** A tag holding only the pending conversions of {@code persistentData}. */
    static CompoundTag copyOf(CompoundTag persistentData) {
        CompoundTag copy = new CompoundTag();
        replaceCounts(copy, persistentData.getCompound(KEY).copy());
        return copy;
    }

    static void replace(CompoundTag target, CompoundTag source) {
        replaceCounts(target, source.getCompound(KEY).copy());
    }

    private static void write(
            CompoundTag persistentData,
            String conversionId,
            int count
    ) {
        CompoundTag counts = persistentData.getCompound(KEY);
        if (count > 0) {
            counts.putInt(conversionId, count);
        } else {
            counts.remove(conversionId);
        }
        replaceCounts(persistentData, counts);
    }

    private static void replaceCounts(
            CompoundTag persistentData,
            CompoundTag counts
    ) {
        if (counts.isEmpty()) {
            persistentData.remove(KEY);
        } else {
            persistentData.put(KEY, counts);
        }
    }
}
