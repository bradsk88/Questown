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

import java.util.Optional;
import java.util.UUID;

/**
 * A player's pick on the change-profession screen. The server checks the
 * pick against the menu it opened, so the packet carries only the choice.
 *
 * @param fromFlag spend the flag's oldest Block of Progress instead of the
 *                 one in the menu's slot
 * @param root     the root to switch to; one of {@link PickableRoots#ROOTS},
 *                 or {@link PickableRoots#SCHOOL} from a promised-or-random
 *                 change-root tab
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
            if (!(sender.serverLevel().getBlockEntity(flagPos)
                    instanceof TownFlagBlockEntity flag)) {
                QT.GUI_LOGGER.error(
                        "No flag at position {}. Job root will not be changed.",
                        flagPos
                );
                return;
            }
            if (offersPromisedOrRandom(menu.get())) {
                requestPromisedOrRandom(sender, flag);
                return;
            }
            if (!canPickStarterRoot(flag, menu.get())) {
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
            spendBopAndRequest(sender, flag, picked);
        });
    }

    private void spendBopAndRequest(
            ServerPlayer sender,
            TownFlagBlockEntity flag,
            Optional<JobID> picked
    ) {
        if (!spendBop(sender, flag)) {
            QT.GUI_LOGGER.info(
                    "No Block of Progress to spend; "
                            + "job root of {} not changed",
                    villagerUUID
            );
            return;
        }
        flag.requestJobRootChange(villagerUUID, sender.isCreative(), picked);
    }

    private static boolean offersPromisedOrRandom(JobChangeConfirmMenu menu) {
        return menu.changeRootTab.rootChoices()
                == RootChoices.PROMISED_OR_RANDOM;
    }

    private void requestPromisedOrRandom(
            ServerPlayer sender,
            TownFlagBlockEntity flag
    ) {
        if (!canPickPromisedOrRandom(flag)) {
            return;
        }
        spendBopAndRequest(sender, flag, Optional.empty());
    }

    /**
     * False when the town lost its school while the menu was open, or when
     * the client, out of sync, sent a root other than the one button's.
     */
    private boolean canPickPromisedOrRandom(TownFlagBlockEntity flag) {
        boolean townHasSchool = SchoolRooms.hasSchool(flag);
        if (PickableRoots.canPickAtSchool(root, townHasSchool)) {
            return true;
        }
        QT.GUI_LOGGER.error(
                "Promised-or-random menu sent root {} for {} (town {} "
                        + "has a school: {}); job root not changed",
                root, villagerUUID, flagPos, townHasSchool
        );
        return false;
    }

    private boolean canPickStarterRoot(
            TownFlagBlockEntity flag,
            JobChangeConfirmMenu menu
    ) {
        Optional<String> promised = flag.promisedJobChange(villagerUUID)
                .map(JobID::rootId);
        String current = menu.currentRoot();
        if (PickableRoots.canPick(root, promised, current)) {
            return true;
        }
        QT.GUI_LOGGER.error(
                "Root {} is not on offer for {} (promised {}, "
                        + "current {}); job root not changed",
                root, villagerUUID, promised, current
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
            TownFlagBlockEntity flag
    ) {
        if (fromFlag) {
            return flag.takeOldestBop().isPresent();
        }
        return !BopTransactionSyncer.syncConsumedBOP(sender).isEmpty();
    }
}
