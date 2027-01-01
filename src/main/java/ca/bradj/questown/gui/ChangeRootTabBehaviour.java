package ca.bradj.questown.gui;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import org.jetbrains.annotations.Nullable;

/**
 * How a villager's change-root tab ({@link JobChangeConfirmMenu}) behaves:
 * whether it draws the other villager tabs, and which roots it offers. The
 * fields are separate inputs so a caller can combine them freely; the presets
 * are {@link #DEFAULT} and {@link #DISCOVERED_OR_RANDOM}.
 */
public record ChangeRootTabBehaviour(
        boolean showsVillagerTabs,
        RootChoices rootChoices
) {

    public static final ChangeRootTabBehaviour DEFAULT =
            new ChangeRootTabBehaviour(true, RootChoices.STARTERS);

    /** The school's pick: no villager tabs, discovered or random roots. */
    public static final ChangeRootTabBehaviour DISCOVERED_OR_RANDOM =
            new ChangeRootTabBehaviour(
                    false, RootChoices.DISCOVERED_OR_RANDOM
            );

    /**
     * This behaviour for a villager of the town whose flag is at
     * {@code ownFlagPos}; {@link #DEFAULT} for any other town's villager, so
     * a menu at one town never changes how another town's villagers change
     * root.
     */
    public ChangeRootTabBehaviour forVillagerOf(
            BlockPos ownFlagPos,
            @Nullable BlockPos villagerFlagPos
    ) {
        if (!ownFlagPos.equals(villagerFlagPos)) {
            return DEFAULT;
        }
        return this;
    }

    /**
     * True when this tab shows the button that opens the school pick: the
     * villager can choose a job at the school, and this tab is not
     * {@link RootChoices#DISCOVERED_OR_RANDOM} (the school pick itself).
     */
    public boolean showsSchoolButton(boolean canChooseJobAtSchool) {
        return canChooseJobAtSchool
                && rootChoices != RootChoices.DISCOVERED_OR_RANDOM;
    }

    void write(FriendlyByteBuf buf) {
        buf.writeBoolean(showsVillagerTabs);
        buf.writeEnum(rootChoices);
    }

    static ChangeRootTabBehaviour read(FriendlyByteBuf buf) {
        return new ChangeRootTabBehaviour(
                buf.readBoolean(),
                buf.readEnum(RootChoices.class)
        );
    }
}
