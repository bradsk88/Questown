package ca.bradj.questown.town.econ;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;

import java.util.UUID;

public class TownEconomicsSerializer {
    public static final TownEconomicsSerializer INSTANCE = new TownEconomicsSerializer();
    public static final String NBT_REQUEST = "request";
    public static final String NBT_VILLAGER = "villager";
    public static final String NBT_TICK = "tick";
    public static final String NBT_NEEDS = "needs";
    public static final String NBT_ROOMS = "rooms";
    public static final String NBT_ALL_TIME = "all_time";
    public static final String NBT_DAY_SLOTS = "day_slots";
    public static final String NBT_SLOT = "slot";
    public static final String NBT_COUNT = "count";

    public CompoundTag serialize(
            NoMCEconomics econ
    ) {
        CompoundTag tag = new CompoundTag();
        ListTag needs = new ListTag();
        for (NoMCEconomics.UnmetNeed unmetNeed : econ.unmetNeedsRecord) {
            CompoundTag t = new CompoundTag();
            t.putString(NBT_REQUEST, unmetNeed.request());
            t.putUUID(NBT_VILLAGER, unmetNeed.villager());
            t.putLong(NBT_TICK, unmetNeed.tick());
            needs.add(t);
        }
        tag.put(NBT_NEEDS, needs);

        ListTag rooms = new ListTag();
        for (NoMCEconomics.UnmetNeed unmetNeed : econ.unmetRoomsRecord) {
            CompoundTag t = new CompoundTag();
            t.putString(NBT_REQUEST, unmetNeed.request());
            t.putUUID(NBT_VILLAGER, unmetNeed.villager());
            t.putLong(NBT_TICK, unmetNeed.tick());
            rooms.add(t);
        }
        tag.put(NBT_ROOMS, rooms);

        ListTag allTime = new ListTag();
        econ.periods.allTimeCounts().forEach((req, count) -> {
            CompoundTag t = new CompoundTag();
            t.putString(NBT_REQUEST, req);
            t.putInt(NBT_COUNT, count);
            allTime.add(t);
        });
        tag.put(NBT_ALL_TIME, allTime);

        ListTag daySlots = new ListTag();
        econ.periods.daySlotCounts().forEach((slot, counts) -> counts.forEach((req, count) -> {
            CompoundTag t = new CompoundTag();
            t.putLong(NBT_SLOT, slot);
            t.putString(NBT_REQUEST, req);
            t.putInt(NBT_COUNT, count);
            daySlots.add(t);
        }));
        tag.put(NBT_DAY_SLOTS, daySlots);
        return tag;
    }

    public void deserialize(
            NoMCEconomics econ,
            CompoundTag tag
    ) {
        ListTag needs = tag.getList(NBT_NEEDS, ListTag.TAG_COMPOUND);
        needs.forEach(t -> {
            CompoundTag tt = (CompoundTag) t;
            String req = tt.getString(NBT_REQUEST);
            UUID vil = tt.getUUID(NBT_VILLAGER);
            long tic = tt.getLong(NBT_TICK);
            if (tag.contains(NBT_ALL_TIME)) {
                econ.restoreUnmetNeed(tic, vil, req);
            } else {
                // Saved before the periods existed: the queue is all there is to count from.
                econ.registerUnmetNeed(tic, vil, req);
            }
        });
        tag.getList(NBT_ALL_TIME, ListTag.TAG_COMPOUND).forEach(t -> {
            CompoundTag tt = (CompoundTag) t;
            econ.periods.loadAllTime(tt.getString(NBT_REQUEST), tt.getInt(NBT_COUNT));
        });
        tag.getList(NBT_DAY_SLOTS, ListTag.TAG_COMPOUND).forEach(t -> {
            CompoundTag tt = (CompoundTag) t;
            econ.periods.loadSlot(tt.getLong(NBT_SLOT), tt.getString(NBT_REQUEST), tt.getInt(NBT_COUNT));
        });
        ListTag rooms = tag.getList(NBT_ROOMS, ListTag.TAG_COMPOUND);
        rooms.forEach(t -> {
            CompoundTag tt = (CompoundTag) t;
            String req = tt.getString(NBT_REQUEST);
            UUID vil = tt.getUUID(NBT_VILLAGER);
            long tic = tt.getLong(NBT_TICK);
            econ.registerUnmetRoom(tic, vil, req);
        });
        econ.needAggregate = true;
    }
}
