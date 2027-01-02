package ca.bradj.questown.core.network;

import ca.bradj.questown.QT;
import ca.bradj.questown.gui.ChangeRootTabBehaviour;
import ca.bradj.questown.gui.JobChangeConfirmMenu;
import ca.bradj.questown.loader.Channel;
import ca.bradj.questown.mobs.visitor.VisitorMobEntity;
import ca.bradj.questown.town.SchoolRooms;
import ca.bradj.questown.town.entity.TownFlagBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;

import java.util.Optional;
import java.util.UUID;

/**
 * A player's request, from a villager's change-root tab, to open that
 * villager's school pick: its change-root tab with
 * {@link ChangeRootTabBehaviour#DISCOVERED_OR_RANDOM}. Opening the pick
 * changes nothing; the root picked there is checked when it is sent.
 */
public record OpenSchoolPickMessage(
        BlockPos flagPos,
        UUID villagerUUID
) {

    public static void encode(
            OpenSchoolPickMessage msg,
            FriendlyByteBuf buffer
    ) {
        buffer.writeBlockPos(msg.flagPos);
        buffer.writeUUID(msg.villagerUUID);
    }

    public static OpenSchoolPickMessage decode(FriendlyByteBuf buffer) {
        BlockPos flagPos = buffer.readBlockPos();
        UUID villager = buffer.readUUID();
        return new OpenSchoolPickMessage(flagPos, villager);
    }

    public void handle(Channel.Context ctx) {
        ctx.enqueueWork(() -> open((ServerPlayer) ctx.sender()))
           .exceptionally(ex -> {
               QT.GUI_LOGGER.error("Failed to open the school pick", ex);
               return null;
           });
    }

    private void open(ServerPlayer sender) {
        Optional<TownFlagBlockEntity> flag = flagAt(sender);
        if (flag.isEmpty()) {
            return;
        }
        Optional<JobChangeConfirmMenu> changeTab =
                changeTabForSchoolJob(sender);
        Optional<VisitorMobEntity> villager = villager(sender);
        SchoolPickCheck check = SchoolPickCheck.of(
                changeTab.isPresent(),
                flagPos,
                villager.map(VisitorMobEntity::getFlagPos),
                villager.map(v -> flag.get().hidesJobChangeFrom(v.getJobId()))
                        .orElse(false),
                SchoolRooms.hasSchool(flag.get())
        );
        if (check != SchoolPickCheck.OPENS) {
            logRefusal(check);
            return;
        }
        flag.get().showChangeRootTab(
                sender,
                villagerUUID,
                changeTab.get().showInventoryTab(),
                ChangeRootTabBehaviour.DISCOVERED_OR_RANDOM
        );
    }

    private Optional<TownFlagBlockEntity> flagAt(ServerPlayer sender) {
        if (sender.serverLevel().getBlockEntity(flagPos)
                instanceof TownFlagBlockEntity flag) {
            return Optional.of(flag);
        }
        QT.GUI_LOGGER.error(
                "School pick asked for at {} for {}, but no flag is there; "
                        + "the flag may have been removed with the tab open",
                flagPos, villagerUUID
        );
        return Optional.empty();
    }

    private Optional<JobChangeConfirmMenu> changeTabForSchoolJob(
            ServerPlayer sender
    ) {
        if (!(sender.containerMenu instanceof JobChangeConfirmMenu menu)) {
            return Optional.empty();
        }
        boolean sameFlag = menu.getFlagPos().equals(flagPos);
        boolean sameVillager = menu.getVillagerUUID().equals(villagerUUID);
        if (!sameFlag || !sameVillager || !menu.canChooseJobAtSchool()) {
            return Optional.empty();
        }
        return Optional.of(menu);
    }

    private Optional<VisitorMobEntity> villager(ServerPlayer sender) {
        if (sender.serverLevel().getEntity(villagerUUID)
                instanceof VisitorMobEntity villager) {
            return Optional.of(villager);
        }
        return Optional.empty();
    }

    private void logRefusal(SchoolPickCheck check) {
        if (check == SchoolPickCheck.NO_SCHOOL) {
            QT.GUI_LOGGER.info(
                    "School pick for {} not opened: town {} has no school "
                            + "now; it may have been broken with the tab open",
                    villagerUUID, flagPos
            );
            return;
        }
        QT.GUI_LOGGER.error(
                "School pick for {} at town {} not opened: {}. The tab "
                        + "showed a school button the server does not allow",
                villagerUUID, flagPos, check
        );
    }
}
