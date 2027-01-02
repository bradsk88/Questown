package ca.bradj.questown.core.network;

import ca.bradj.questown.QT;
import ca.bradj.questown.town.entity.TownFlagBlockEntity;
import ca.bradj.questown.loader.Channel;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * Asks the server to claim the town's free gift at {@code flagPos}, then
 * reopens the flag menu on the tab a flag click would open. Only a player
 * within container reach of the flag can claim.
 */
public record ClaimFreeGiftMessage(BlockPos flagPos) {

    private static final double MAX_CLAIM_DISTANCE_SQR = 8 * 8;

    public static void encode(
            ClaimFreeGiftMessage msg,
            FriendlyByteBuf buffer
    ) {
        buffer.writeBlockPos(msg.flagPos);
    }

    public static ClaimFreeGiftMessage decode(FriendlyByteBuf buffer) {
        return new ClaimFreeGiftMessage(buffer.readBlockPos());
    }

    public void handle(
            Channel.Context ctx
    ) {
        ctx.enqueueWork(() -> {
            ServerPlayer sender = (ServerPlayer) ctx.sender();
            if (!(sender.serverLevel().getBlockEntity(flagPos)
                    instanceof TownFlagBlockEntity flag)) {
                QT.GUI_LOGGER.error(
                        "{} claimed the free gift at {}, but no town flag is"
                                + " there (removed while its menu was open?)."
                                + " Claim ignored.",
                        sender.getScoreboardName(), flagPos
                );
                return;
            }
            if (isOutOfReach(sender)) {
                QT.GUI_LOGGER.warn(
                        "{} claimed the free gift at {} from out of reach."
                                + " Claim ignored.",
                        sender.getScoreboardName(), flagPos
                );
                return;
            }
            flag.claimFreeGift(sender);
            flag.showFlagMenu(sender);
        });
    }

    private boolean isOutOfReach(ServerPlayer sender) {
        double distanceSqr = sender.distanceToSqr(Vec3.atCenterOf(flagPos));
        return distanceSqr > MAX_CLAIM_DISTANCE_SQR;
    }
}
