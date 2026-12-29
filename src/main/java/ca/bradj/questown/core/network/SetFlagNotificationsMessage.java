package ca.bradj.questown.core.network;

import ca.bradj.questown.QT;
import ca.bradj.questown.loader.Channel;
import ca.bradj.questown.mc.Compat;
import ca.bradj.questown.town.entity.TownFlagBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;

/** Turns this flag's notifications on or off for the sender. */
public record SetFlagNotificationsMessage(BlockPos flagPos, boolean on) {

    public static void encode(
            SetFlagNotificationsMessage msg,
            FriendlyByteBuf buffer
    ) {
        buffer.writeBlockPos(msg.flagPos());
        buffer.writeBoolean(msg.on());
    }

    public static SetFlagNotificationsMessage decode(FriendlyByteBuf buffer) {
        return new SetFlagNotificationsMessage(
                buffer.readBlockPos(), buffer.readBoolean()
        );
    }

    public void handle(Channel.Context ctx) {
        ctx.enqueueWork(() -> {
            ServerPlayer sender = (ServerPlayer) ctx.sender();
            if (sender == null) {
                return;
            }
            if (!(sender.serverLevel().getBlockEntity(flagPos)
                    instanceof TownFlagBlockEntity flag)) {
                QT.GUI_LOGGER.error(
                        "No flag at position {}. Notifications not changed.",
                        flagPos
                );
                return;
            }
            if (on) {
                flag.optIntoNotifications(sender.getUUID());
            } else {
                flag.optOutOfNotifications(sender.getUUID());
            }
            sender.sendSystemMessage(Compat.translatable(confirmationKey()));
        });
    }

    private String confirmationKey() {
        if (on) {
            return "message.questown.notifications.on";
        }
        return "message.questown.notifications.off";
    }
}
