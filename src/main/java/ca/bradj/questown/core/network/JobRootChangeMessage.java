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

import java.util.List;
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
        Optional<PickableRoots.Pick> pick = resolvePick();
        if (pick.isEmpty()) {
            return;
        }
        spendBopAndRequest(sender, flag, menu.get(), pick.get().job());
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
        if (!spendBop(sender, flag, menu)) {
            return;
        }
        flag.requestJobRootChange(villagerUUID, sender.isCreative(), picked);
    }

    /**
     * False when the villager left the town, when its change-profession tab
     * is hidden, when the client, out of sync, sent a root its tab doesn't
     * offer, or when the town lost its school while a lectern menu was open.
     */
    private boolean canPick(
            TownFlagBlockEntity flag,
            JobChangeConfirmMenu menu
    ) {
        if (!flag.hasVillager(villagerUUID)) {
            QT.GUI_LOGGER.error(
                    "Villager {} is not in town {}; job root not changed",
                    villagerUUID, flagPos
            );
            return false;
        }
        boolean atSchool = menu.changeRootTab.rootChoices()
                == RootChoices.DISCOVERED_OR_RANDOM;
        if (!atSchool && flag.hidesJobChangeFrom(menu.currentJob())) {
            QT.GUI_LOGGER.error(
                    "The change-profession tab is hidden from {}; "
                            + "job root not changed",
                    villagerUUID
            );
            return false;
        }
        return isOffered(flag, menu.currentRoot(), atSchool);
    }

    private boolean isOffered(
            TownFlagBlockEntity flag,
            String currentRoot,
            boolean atSchool
    ) {
        boolean townHasSchool = SchoolRooms.hasSchool(flag);
        List<String> discovered = flag.discoveredAtSchool(currentRoot);
        boolean offered = PickableRoots.isOffered(
                root, atSchool, currentRoot, discovered, townHasSchool
        );
        if (!offered) {
            QT.GUI_LOGGER.error(
                    "Root {} is not on offer for {} (at school: {}, "
                            + "current {}, school stands: {}, "
                            + "discovered {}); job root not changed",
                    root, villagerUUID, atSchool, currentRoot,
                    townHasSchool, discovered
            );
        }
        return offered;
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

    /**
     * Spends the Block of Progress the server's menu picks; refuses when that
     * is not the one the screen showed, so a pick never pays from a source
     * the player didn't see.
     */
    private boolean spendBop(
            ServerPlayer sender,
            TownFlagBlockEntity flag,
            JobChangeConfirmMenu menu
    ) {
        BopSource source = menu.bopSource();
        if (source != shownBopSource) {
            QT.GUI_LOGGER.error(
                    "The screen showed a Block of Progress from {} but the "
                            + "server has one from {}; job root of {} "
                            + "not changed",
                    shownBopSource, source, villagerUUID
            );
            return false;
        }
        return switch (source) {
            case SLOT -> !BopTransactionSyncer.syncConsumedBOP(sender)
                    .isEmpty();
            case HAND -> menu.takeHandBop();
            case FLAG -> flag.takeOldestBop().isPresent();
            case NONE -> false;
        };
    }
}
