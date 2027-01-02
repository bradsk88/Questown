package ca.bradj.questown.core.network;

import ca.bradj.questown.QT;
import ca.bradj.questown.gui.BopSource;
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
 * pick and its Block of Progress against the menu it opened.
 *
 * @param shownBopSource the Block of Progress the screen showed the pick
 *                       spending; the server rejects a pick whose own
 *                       choice differs
 * @param root           the root to switch to: a root the menu's
 *                       change-root tab offers, or
 *                       {@link PickableRoots#RANDOM} for a random new one
 *                       at a school
 */
public record JobRootChangeMessage(
        BlockPos flagPos,
        UUID villagerUUID,
        BopSource shownBopSource,
        String root
) {

    private static final int MAX_ROOT_LENGTH = 32;

    public static void encode(
            JobRootChangeMessage msg,
            FriendlyByteBuf buffer
    ) {
        buffer.writeBlockPos(msg.flagPos);
        buffer.writeUUID(msg.villagerUUID);
        buffer.writeEnum(msg.shownBopSource());
        buffer.writeUtf(msg.root(), MAX_ROOT_LENGTH);
    }

    public static JobRootChangeMessage decode(FriendlyByteBuf buffer) {
        BlockPos flagPos = buffer.readBlockPos();
        UUID uuid = buffer.readUUID();
        BopSource shown = buffer.readEnum(BopSource.class);
        String root = buffer.readUtf(MAX_ROOT_LENGTH);
        return new JobRootChangeMessage(flagPos, uuid, shown, root);
    }

    public void handle(
            Channel.Context ctx
    ) {
        ctx.enqueueWork(() -> handleOnServer((ServerPlayer) ctx.sender()));
    }

    private void handleOnServer(ServerPlayer sender) {
        Optional<JobChangeConfirmMenu> menu = openMenu(sender);
        if (menu.isEmpty()) {
            QT.GUI_LOGGER.error(
                    "{} has no change-profession menu open for {}; "
                            + "job root not changed",
                    sender.getName().getString(), villagerUUID
            );
            return;
        }
        Optional<TownFlagBlockEntity> flag = flagAt(sender);
        if (flag.isEmpty()) {
            return;
        }
        JobRootPickCheck check = check(flag.get(), menu.get());
        if (check != JobRootPickCheck.TAKEN) {
            logRefusal(check, flag.get(), menu.get());
            return;
        }
        Optional<PickableRoots.Pick> pick = resolvePick();
        if (pick.isEmpty()) {
            return;
        }
        spendBopAndRequest(sender, flag.get(), menu.get(), pick.get().job());
    }

    private Optional<TownFlagBlockEntity> flagAt(ServerPlayer sender) {
        if (sender.serverLevel().getBlockEntity(flagPos)
                instanceof TownFlagBlockEntity flag) {
            return Optional.of(flag);
        }
        QT.GUI_LOGGER.error(
                "No flag at {} for {}'s job change; the flag may have been "
                        + "removed with the menu open. Job root not changed",
                flagPos, villagerUUID
        );
        return Optional.empty();
    }

    private Optional<PickableRoots.Pick> resolvePick() {
        Optional<PickableRoots.Pick> pick = PickableRoots.resolve(
                root, ServerJobsRegistry.getAllRootJobs()
        );
        if (pick.isEmpty()) {
            QT.GUI_LOGGER.error(
                    "No root job {} in the job registry; "
                            + "job root of {} not changed",
                    root, villagerUUID
            );
        }
        return pick;
    }

    private void spendBopAndRequest(
            ServerPlayer sender,
            TownFlagBlockEntity flag,
            JobChangeConfirmMenu menu,
            Optional<JobID> picked
    ) {
        if (!spendBop(sender, flag, menu.bopSource(), menu)) {
            QT.GUI_LOGGER.info(
                    "No Block of Progress to spend from {}; "
                            + "job root of {} not changed",
                    shownBopSource, villagerUUID
            );
            return;
        }
        flag.requestJobRootChange(villagerUUID, sender.isCreative(), picked);
    }

    private JobRootPickCheck check(
            TownFlagBlockEntity flag,
            JobChangeConfirmMenu menu
    ) {
        boolean atSchool = isAtSchool(menu);
        return JobRootPickCheck.of(
                flag.hasVillager(villagerUUID),
                atSchool,
                flag.hidesJobChangeFrom(menu.currentJob()),
                isOffered(flag, menu.currentRoot(), atSchool),
                shownBopSource,
                menu.bopSource()
        );
    }

    private static boolean isAtSchool(JobChangeConfirmMenu menu) {
        return menu.changeRootTab.rootChoices()
                == RootChoices.DISCOVERED_OR_RANDOM;
    }

    private boolean isOffered(
            TownFlagBlockEntity flag,
            String currentRoot,
            boolean atSchool
    ) {
        if (!atSchool) {
            return PickableRoots.canPickStarter(root, currentRoot);
        }
        return PickableRoots.canPickAtSchool(
                root,
                flag.discoveredAtSchool(currentRoot),
                SchoolRooms.hasSchool(flag)
        );
    }

    private void logRefusal(
            JobRootPickCheck check,
            TownFlagBlockEntity flag,
            JobChangeConfirmMenu menu
    ) {
        switch (check) {
            case VILLAGER_NOT_IN_TOWN -> QT.GUI_LOGGER.error(
                    "Job change asked for {}, who is no longer in town {} "
                            + "(left with the menu open?); "
                            + "job root not changed",
                    villagerUUID, flagPos
            );
            case CHANGE_TAB_HIDDEN -> QT.GUI_LOGGER.error(
                    "Client sent a root pick for {} but the server hides its "
                            + "change-profession tab (client out of sync); "
                            + "job root not changed",
                    villagerUUID
            );
            case ROOT_NOT_OFFERED -> logRootNotOffered(flag, menu);
            case BOP_SOURCE_CHANGED -> QT.GUI_LOGGER.error(
                    "The screen showed a Block of Progress from {} but the "
                            + "server has one from {}, so the pick would pay "
                            + "from a source the player didn't see; job root "
                            + "of {} not changed",
                    shownBopSource, menu.bopSource(), villagerUUID
            );
            case TAKEN -> {
            }
        }
    }

    private void logRootNotOffered(
            TownFlagBlockEntity flag,
            JobChangeConfirmMenu menu
    ) {
        String currentRoot = menu.currentRoot();
        QT.GUI_LOGGER.error(
                "Root {} is not on offer for {} (at school: {}, current {}, "
                        + "has a school: {}, discovered {}); the client's "
                        + "buttons are out of sync. Job root not changed",
                root, villagerUUID, isAtSchool(menu), currentRoot,
                SchoolRooms.hasSchool(flag),
                flag.discoveredAtSchool(currentRoot)
        );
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

    private static boolean spendBop(
            ServerPlayer sender,
            TownFlagBlockEntity flag,
            BopSource source,
            JobChangeConfirmMenu menu
    ) {
        return switch (source) {
            case SLOT -> !BopTransactionSyncer.syncConsumedBOP(sender)
                    .isEmpty();
            case HAND -> menu.takeHandBop();
            case FLAG -> flag.takeOldestBop().isPresent();
            case NONE -> false;
        };
    }
}
