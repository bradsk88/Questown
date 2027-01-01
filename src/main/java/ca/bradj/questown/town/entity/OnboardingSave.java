package ca.bradj.questown.town.entity;

import ca.bradj.questown.QT;
import com.google.common.collect.ImmutableSet;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;

import java.util.Set;

/**
 * Whether a town's onboarding is in onboarding.json's terms yet, and which
 * of its beats count as done with no batch of their own. A town saved
 * before the file has no format and needs conversion.
 */
final class OnboardingSave {

    private static final String NBT_FORMAT = "onboarding_format";
    private static final String NBT_SKIPPED = "onboarding_skipped";

    /** Beats known only by their quests' shapes. */
    private static final int SHAPES = 1;
    /** Beats carry their onboarding.json batch's tag. */
    private static final int FILE_TAGS = 2;

    private int format = SHAPES;
    private ImmutableSet<String> skipped = ImmutableSet.of();

    boolean needsConversion() {
        return format < FILE_TAGS;
    }

    void markConverted(Set<String> skippedBeats) {
        format = FILE_TAGS;
        skipped = ImmutableSet.copyOf(skippedBeats);
    }

    ImmutableSet<String> skipped() {
        return skipped;
    }

    void save(CompoundTag tag) {
        tag.putInt(NBT_FORMAT, format);
        ListTag ids = new ListTag();
        skipped.forEach(id -> ids.add(StringTag.valueOf(id)));
        tag.put(NBT_SKIPPED, ids);
    }

    /**
     * A tag with no format is a town saved before the file: it keeps
     * {@link #SHAPES}.
     */
    void load(CompoundTag tag) {
        if (!tag.contains(NBT_FORMAT)) {
            return;
        }
        format = tag.getInt(NBT_FORMAT);
        logIfUnknown(format);
        ImmutableSet.Builder<String> ids = ImmutableSet.builder();
        for (Tag t : tag.getList(NBT_SKIPPED, Tag.TAG_STRING)) {
            ids.add(t.getAsString());
        }
        skipped = ids.build();
    }

    private static void logIfUnknown(int savedFormat) {
        if (savedFormat >= SHAPES && savedFormat <= FILE_TAGS) {
            return;
        }
        QT.QUESTS_LOGGER.error(
                "Unknown saved onboarding format {} (known: {} to {})",
                savedFormat, SHAPES, FILE_TAGS
        );
    }
}
