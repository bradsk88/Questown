package ca.bradj.questown.town;

import com.google.common.collect.ImmutableList;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

import java.util.Collection;

/** A list of block positions, saved as NBT under one key. */
public class BlockPosListSerializer {
    public static final BlockPosListSerializer INSTANCE =
            new BlockPosListSerializer();

    public CompoundTag serializeNBT(
            Collection<BlockPos> positions,
            String key
    ) {
        ListTag tag = new ListTag();
        for (BlockPos m : positions) {
            CompoundTag t = new CompoundTag();
            t.putInt("x", m.getX());
            t.putInt("y", m.getY());
            t.putInt("z", m.getZ());
            tag.add(t);
        }
        CompoundTag out = new CompoundTag();
        out.put(key, tag);
        return out;
    }

    public Collection<BlockPos> deserializeNBT(
            CompoundTag data, String key
    ) {
        ImmutableList.Builder<BlockPos> b = ImmutableList.builder();
        for (Tag t : data.getList(key, Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            b.add(new BlockPos(c.getInt("x"), c.getInt("y"), c.getInt("z")));
        }
        return b.build();
    }
}
