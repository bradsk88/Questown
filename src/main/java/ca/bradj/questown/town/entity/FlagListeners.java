package ca.bradj.questown.town.entity;

import com.google.common.collect.ImmutableList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * The players who get a flag's notifications: the last few who placed it or
 * opened one of its screens, most recent first. A player who opted out holds
 * no place on the list.
 */
final class FlagListeners {

    private static final String NBT_LISTENERS = "notify_listeners";
    private static final String NBT_OPTED_OUT = "notify_opted_out";

    private final List<UUID> listeners = new ArrayList<>();
    private final Set<UUID> optedOut = new HashSet<>();

    /** {@code player} placed the flag or opened one of its screens. */
    void interacted(UUID player, int max) {
        if (optedOut.contains(player)) {
            return;
        }
        listeners.remove(player);
        listeners.add(0, player);
        trim(max);
    }

    void setOptedOut(UUID player, boolean out, int max) {
        if (out) {
            optedOut.add(player);
            listeners.remove(player);
            return;
        }
        if (optedOut.remove(player)) {
            interacted(player, max);
        }
    }

    boolean isOptedOut(UUID player) {
        return optedOut.contains(player);
    }

    /**
     * Most recent first, at most {@code max}: the config can shrink between
     * saves.
     */
    ImmutableList<UUID> recipients(int max) {
        int shown = Math.min(max, listeners.size());
        return ImmutableList.copyOf(listeners.subList(0, shown));
    }

    private void trim(int max) {
        while (listeners.size() > Math.max(0, max)) {
            listeners.remove(listeners.size() - 1);
        }
    }

    void save(CompoundTag tag) {
        tag.put(NBT_LISTENERS, uuids(listeners));
        tag.put(NBT_OPTED_OUT, uuids(optedOut));
    }

    void load(CompoundTag tag) {
        listeners.clear();
        optedOut.clear();
        for (Tag p : tag.getList(NBT_LISTENERS, Tag.TAG_STRING)) {
            listeners.add(UUID.fromString(p.getAsString()));
        }
        for (Tag p : tag.getList(NBT_OPTED_OUT, Tag.TAG_STRING)) {
            optedOut.add(UUID.fromString(p.getAsString()));
        }
    }

    private static ListTag uuids(Iterable<UUID> players) {
        ListTag list = new ListTag();
        players.forEach(p -> list.add(StringTag.valueOf(p.toString())));
        return list;
    }
}
