package ca.bradj.questown.town.entity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** The players who have seen a town's "more paths are coming" screen, so each of them sees it once. */
final class PathsComingSoonNotice {

    private static final String NBT_SEEN_BY = "paths_coming_soon_seen_by";

    private final Set<UUID> seenBy = new HashSet<>();

    /** Records that {@code player} has seen the screen; true only the first time. */
    boolean firstView(UUID player) {
        return seenBy.add(player);
    }

    void save(CompoundTag tag) {
        ListTag list = new ListTag();
        seenBy.forEach(p -> list.add(StringTag.valueOf(p.toString())));
        tag.put(NBT_SEEN_BY, list);
    }

    void load(CompoundTag tag) {
        seenBy.clear();
        for (Tag p : tag.getList(NBT_SEEN_BY, Tag.TAG_STRING)) {
            seenBy.add(UUID.fromString(p.getAsString()));
        }
    }
}
