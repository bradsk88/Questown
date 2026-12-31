package ca.bradj.questown.core.network;

import ca.bradj.questown.QT;
import ca.bradj.questown.gui.BopTransactionSyncer;
import ca.bradj.questown.gui.JobChangeConfirmMenu;
import ca.bradj.questown.gui.RootChoices;
import ca.bradj.questown.jobs.JobID;
import ca.bradj.questown.jobs.PickableRoots;
import ca.bradj.questown.jobs.ServerJobsRegistry;
import ca.bradj.questown.loader.Channel;
import ca.bradj.questown.town.SchoolRooms;
import ca.bradj.questown.town.entity.TownFlagBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * A player's pick on the change-profession screen. The server checks the
 * pick against the menu it opened, so the packet carries only the choice.
 *
 * @param fromFlag the panel offers the flag's Blocks of Progress; see
 *                 {@link JobChangeConfirmMenu#bopSource(boolean)}
 * @param root     the root to switch to: a root the menu's change-root tab
 *                 offers, or {@link PickableRoots#RANDOM} for a random new
 *                 one at a school
 */
public record JobRootChangeMessage(
        BlockPos flagPos,
        UUID villagerUUID,
        boolean fromFlag,
        String root
) {

    private static final int MAX_ROOT_LENGTH = 32;

    public static void encode(
            JobRootChangeMessage msg,
            FriendlyByteBuf buffer
    ) {
        buffer.writeBlockPos(msg.flagPos);
        buffer.writeUUID(msg.villagerUUID);
        buffer.writeBoolean(msg.fromFlag());
        buffer.writeUtf(msg.root(), MAX_ROOT_LENGTH);
    }

    public static JobRootChangeMessage decode(FriendlyByteBuf buffer) {
        BlockPos flagPos = buffer.readBlockPos();
        UUID uuid = buffer.readUUID();
        boolean fromFlag = buffer.readBoolean();
        String root = buffer.readUtf(MAX_ROOT_LENGTH);
        return new JobRootChangeMessage(flagPos, uuid, fromFlag, root);
    }

    public void handle(
            Channel.Context ctx
    ) {
        ctx.enqueueWork(() -> {
            ServerPlayer sender = (ServerPlayer) ctx.sender();
            Optional<JobChangeConfirmMenu> menu = openMenu(sender);
            if (menu.isEmpty()) {
                QT.GUI_LOGGER.error(
                        "{} has no change-profession menu open for {}; "
                                + "job root not changed",
                        sender.getName().getString(), villagerUUID
                );
                return;
            }
            if (!(sender.getLevel().getBlockEntity(flagPos)
                    instanceof TownFlagBlockEntity flag)) {
                QT.GUI_LOGGER.error(
                        "No flag at position {}. Job root will not be changed.",
                        flagPos
                );
                return;
            }
            if (!canPick(flag, menu.get())) {
                return;
            }
            if (PickableRoots.RANDOM.equals(root)) {
                spendBopAndRequest(sender, flag, menu.get(), Optional.empty());
                return;
            }
            Optional<JobID> picked = PickableRoots.find(
                    root, ServerJobsRegistry.getAllRootJobs()
            );
            if (picked.isEmpty()) {
                QT.GUI_LOGGER.error(
                        "No root job {} in the job registry; "
                                + "job root of {} not changed",
                        root, villagerUUID
                );
                return;
            }
            spendBopAndRequest(sender, flag, menu.get(), picked);
        });
    }

    private void spendBopAndRequest(
            ServerPlayer sender,
            TownFlagBlockEntity flag,
            JobChangeConfirmMenu menu,
            Optional<JobID> picked
    ) {
        if (!spendBop(sender, flag, menu)) {
            QT.GUI_LOGGER.info(
                    "No Block of Progress to spend; "
                            + "job root of {} not changed",
                    villagerUUID
            );
            return;
        }
        flag.requestJobRootChange(villagerUUID, sender.isCreative(), picked);
    }

    /**
     * False when the client, out of sync, sent a root its tab doesn't offer,
     * or when the town lost its school while a lectern menu was open.
     */
    private boolean canPick(
            TownFlagBlockEntity flag,
            JobChangeConfirmMenu menu
    ) {
        String current = menu.currentRoot();
        RootChoices choices = menu.changeRootTab.rootChoices();
        if (choices == RootChoices.DISCOVERED_OR_RANDOM) {
            return canPickAtSchool(flag, current);
        }
        if (PickableRoots.canPickStarter(root, current)) {
            return true;
        }
        QT.GUI_LOGGER.error(
                "Root {} is not a starter root on offer for {} "
                        + "(current {}); job root not changed",
                root, villagerUUID, current
        );
        return false;
    }

    private boolean canPickAtSchool(
            TownFlagBlockEntity flag,
            String currentRoot
    ) {
        boolean townHasSchool = SchoolRooms.hasSchool(flag);
        List<String> discovered = flag.discoveredAtSchool(currentRoot);
        if (PickableRoots.canPickAtSchool(root, discovered, townHasSchool)) {
            return true;
        }
        QT.GUI_LOGGER.error(
                "Root {} is not on offer at the school for {} (town {} "
                        + "has a school: {}, discovered {}); "
                        + "job root not changed",
                root, villagerUUID, flagPos, townHasSchool, discovered
        );
        return false;
    }

    private Optional<JobChangeConfirmMenu> openMenu(ServerPlayer sender) {
        if (!(sender.containerMenu instanceof JobChangeConfirmMenu menu)) {
            return Optional.empty();
        }
        boolean sameFlag = menu.getFlagPos().equals(flagPos);
        boolean sameVillager = menu.getVillagerUUID().equals(villagerUUID);
        if (!sameFlag || !sameVillager) {
            return Optional.empty();
        }
        return Optional.of(menu);
    }

    private boolean spendBop(
            ServerPlayer sender,
            TownFlagBlockEntity flag,
            JobChangeConfirmMenu menu
    ) {
        return switch (menu.bopSource(fromFlag)) {
            case SLOT -> !BopTransactionSyncer.syncConsumedBOP(sender)
                    .isEmpty();
            case HAND -> menu.takeHandBop();
            case FLAG -> flag.takeOldestBop().isPresent();
            case NONE -> false;
        };
    }
}
