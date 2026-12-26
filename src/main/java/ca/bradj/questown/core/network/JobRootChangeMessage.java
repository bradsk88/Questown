package ca.bradj.questown.core.network;

import ca.bradj.questown.town.SchoolRooms;
import ca.bradj.questown.jobs.ServerJobsRegistry;
import ca.bradj.questown.jobs.JobID;
import java.util.List;
import ca.bradj.questown.QT;
import ca.bradj.questown.gui.BopTransactionSyncer;
import ca.bradj.questown.town.entity.TownFlagBlockEntity;
import net.minecraft.core.BlockPos;
import ca.bradj.questown.loader.Channel;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;

import java.util.Optional;
import java.util.UUID;

public record JobRootChangeMessage(BlockPos flagPos, UUID villagerUUID, boolean instant,
                                   /** Spend the flag's oldest Block of Progress (opened from the flag). */
                                   boolean fromFlag,
                                   /** The root picked on the change-profession screen: one of {@link #PICKABLE}. */
                                   String root) {

    /** The roots the change-profession screen offers; every other root comes from the school. */
    public static final List<String> PICKABLE = List.of("hunter", "gatherer", "cook");
    /** Sent from a school's lectern: the onboarding path's promised profession, else a random new one. */
    public static final String SCHOOL = "school";

    public static void encode(
            JobRootChangeMessage msg,
            FriendlyByteBuf buffer
    ) {
        buffer.writeBlockPos(msg.flagPos);
        buffer.writeUUID(msg.villagerUUID);
        buffer.writeBoolean(msg.instant());
        buffer.writeBoolean(msg.fromFlag());
        buffer.writeUtf(msg.root());
    }

    public static JobRootChangeMessage decode(FriendlyByteBuf buffer) {
        BlockPos flagPos = buffer.readBlockPos();
        UUID uuid = buffer.readUUID();
        boolean instant = buffer.readBoolean();
        boolean fromFlag = buffer.readBoolean();
        return new JobRootChangeMessage(flagPos, uuid, instant, fromFlag, buffer.readUtf());
    }

    public void handle(
            Channel.Context ctx
    ) {
        ctx.enqueueWork(() -> {
            ServerPlayer sender = (ServerPlayer) ctx.sender();
            if (!(sender.getLevel().getBlockEntity(flagPos) instanceof TownFlagBlockEntity flag)) {
                QT.GUI_LOGGER.error("No flag at position {}. Job root will not be changed.", flagPos);
                return;
            }
            boolean fromSchool = SCHOOL.equals(root);
            if (fromSchool && !SchoolRooms.hasSchool(flag)) {
                QT.GUI_LOGGER.error("Town at {} has no school; {} not changed", flagPos, villagerUUID);
                return;
            }
            Optional<JobID> picked = PICKABLE.contains(root)
                    ? ServerJobsRegistry.getAllRootJobs().stream().filter(j -> j.rootId().equals(root)).findFirst()
                    : Optional.empty();
            if (picked.isEmpty() && !fromSchool) {
                QT.GUI_LOGGER.error("Root {} can't be picked on the change-profession screen; {} not changed", root, villagerUUID);
                return;
            }
            if (fromFlag) {
                if (flag.takeOldestBop().isEmpty()) {
                    QT.GUI_LOGGER.info("Flag has no Block of Progress; job root of {} not changed", villagerUUID);
                    return;
                }
            } else {
                BopTransactionSyncer.syncConsumedBOP(sender);
            }
            flag.requestJobRootChange(villagerUUID, instant, picked);
        });

    }
}
