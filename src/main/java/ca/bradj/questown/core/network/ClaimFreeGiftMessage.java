package ca.bradj.questown.core.network;

import ca.bradj.questown.QT;
import ca.bradj.questown.blocks.TownFlagBlock;
import ca.bradj.questown.town.entity.TownFlagBlockEntity;
import ca.bradj.questown.loader.Channel;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;

/**
 * The gift tab's claim button. The flag menu then reopens on the tab a flag
 * click would open.
 */
public record ClaimFreeGiftMessage(BlockPos flagPos) {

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
            if (!(sender.getLevel().getBlockEntity(flagPos)
                    instanceof TownFlagBlockEntity flag)) {
                QT.GUI_LOGGER.error(
                        "No flag at position {}. The gift cannot be claimed.",
                        flagPos
                );
                return;
            }
            flag.claimFreeGift(sender);
            TownFlagBlock.showFlagMenu(flag, sender);
        });
    }
}
