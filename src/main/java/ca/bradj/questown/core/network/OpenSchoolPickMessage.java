package ca.bradj.questown.core.network;

import ca.bradj.questown.QT;
import ca.bradj.questown.gui.ChangeRootTabBehaviour;
import ca.bradj.questown.loader.Channel;
import ca.bradj.questown.mobs.visitor.VisitorMobEntity;
import ca.bradj.questown.town.SchoolRooms;
import ca.bradj.questown.town.entity.TownFlagBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * A player's request to open the school's pick for a villager: its
 * change-root tab with {@link ChangeRootTabBehaviour#PROMISED_OR_RANDOM}.
 * The pick itself is checked again by {@link JobRootChangeMessage}.
 *
 * @param showInventoryTab false spends the flag's Blocks of Progress
 */
public record OpenSchoolPickMessage(
        BlockPos flagPos,
        UUID villagerUUID,
        boolean showInventoryTab
) {

    /** Whether the server opens the school's pick, or why not. */
    public enum Check {
        OPENS,
        VILLAGER_OF_ANOTHER_TOWN,
        NO_SCHOOL
    }

    /**
     * The school's pick opens only for a villager of the town whose flag
     * is at {@code flagPos}, and only while that town has a school.
     */
    public static Check check(
            BlockPos flagPos,
            @Nullable BlockPos villagerFlagPos,
            boolean townHasSchool
    ) {
        if (!flagPos.equals(villagerFlagPos)) {
            return Check.VILLAGER_OF_ANOTHER_TOWN;
        }
        if (!townHasSchool) {
            return Check.NO_SCHOOL;
        }
        return Check.OPENS;
    }

    public static void encode(
            OpenSchoolPickMessage msg,
            FriendlyByteBuf buffer
    ) {
        buffer.writeBlockPos(msg.flagPos);
        buffer.writeUUID(msg.villagerUUID);
        buffer.writeBoolean(msg.showInventoryTab);
    }

    public static OpenSchoolPickMessage decode(FriendlyByteBuf buffer) {
        BlockPos flagPos = buffer.readBlockPos();
        UUID villager = buffer.readUUID();
        boolean showInventoryTab = buffer.readBoolean();
        return new OpenSchoolPickMessage(flagPos, villager, showInventoryTab);
    }

    public void handle(Channel.Context ctx) {
        ctx.enqueueWork(() -> open((ServerPlayer) ctx.sender()));
    }

    private void open(ServerPlayer sender) {
        if (!(sender.getLevel().getBlockEntity(flagPos)
                instanceof TownFlagBlockEntity flag)) {
            QT.GUI_LOGGER.error(
                    "No flag at {}; school pick for {} not opened",
                    flagPos, villagerUUID
            );
            return;
        }
        Check check = check(
                flagPos, villagerFlagPos(sender), SchoolRooms.hasSchool(flag)
        );
        if (check != Check.OPENS) {
            QT.GUI_LOGGER.error(
                    "School pick for {} at town {} not opened: {}",
                    villagerUUID, flagPos, check
            );
            return;
        }
        flag.getVillagerUIs().showChangeRootTab(
                sender,
                villagerUUID,
                showInventoryTab,
                ChangeRootTabBehaviour.PROMISED_OR_RANDOM
        );
    }

    private @Nullable BlockPos villagerFlagPos(ServerPlayer sender) {
        if (sender.getLevel().getEntity(villagerUUID)
                instanceof VisitorMobEntity villager) {
            return villager.getFlagPos();
        }
        return null;
    }
}
