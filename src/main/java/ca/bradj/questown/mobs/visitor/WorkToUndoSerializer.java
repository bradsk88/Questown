package ca.bradj.questown.mobs.visitor;

import ca.bradj.questown.QT;
import ca.bradj.questown.integration.minecraft.MCHeldItem;
import ca.bradj.questown.jobs.JobID;
import com.google.common.collect.ImmutableList;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import org.jetbrains.annotations.Nullable;

/**
 * Saves a villager's {@link VisitorMobEntity.WorkToUndo} with the villager, so one reloaded
 * or hidden mid-cycle can still take back or eat the items it put into its work spot.
 */
public final class WorkToUndoSerializer {
    private static final String NBT_WORK_TO_UNDO = "work_to_undo";
    private static final String NBT_JOB = "job";
    private static final String NBT_POS = "pos";
    private static final String NBT_ITEMS_INSERTED = "items_inserted";

    private WorkToUndoSerializer() {
    }

    /** Writes nothing for null work, so the entity tag reads back as null. */
    public static void write(CompoundTag entityTag, @Nullable VisitorMobEntity.WorkToUndo work) {
        if (work == null) {
            return;
        }
        ListTag items = new ListTag();
        work.itemsInserted().forEach(item -> items.add(item.serializeNBT()));
        CompoundTag tag = new CompoundTag();
        tag.put(NBT_JOB, JobID.toTag(work.jobID()));
        tag.putLong(NBT_POS, work.pos().asLong());
        tag.put(NBT_ITEMS_INSERTED, items);
        entityTag.put(NBT_WORK_TO_UNDO, tag);
    }

    /** The saved work, or null when the entity tag holds none or holds one missing its job or position. */
    public static @Nullable VisitorMobEntity.WorkToUndo read(CompoundTag entityTag) {
        if (!entityTag.contains(NBT_WORK_TO_UNDO, Tag.TAG_COMPOUND)) {
            return null;
        }
        CompoundTag tag = entityTag.getCompound(NBT_WORK_TO_UNDO);
        if (!tag.contains(NBT_JOB, Tag.TAG_COMPOUND) || !tag.contains(NBT_POS, Tag.TAG_LONG)) {
            QT.VILLAGER_LOGGER.warn("Saved work to undo is missing its job or position, so it is dropped: {}", tag);
            return null;
        }
        ImmutableList<MCHeldItem> items = tag.getList(NBT_ITEMS_INSERTED, Tag.TAG_COMPOUND)
                .stream()
                .map(item -> MCHeldItem.deserialize((CompoundTag) item))
                .collect(ImmutableList.toImmutableList());
        return new VisitorMobEntity.WorkToUndo(
                JobID.fromTag(tag.getCompound(NBT_JOB)),
                BlockPos.of(tag.getLong(NBT_POS)),
                items
        );
    }
}
