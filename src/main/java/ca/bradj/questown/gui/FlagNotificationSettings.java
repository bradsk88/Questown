package ca.bradj.questown.gui;

import ca.bradj.questown.core.Config;
import ca.bradj.questown.mc.Compat;
import net.minecraft.network.FriendlyByteBuf;

/**
 * Whether the viewing player gets this flag's notifications, and how many
 * players the flag notifies.
 */
record FlagNotificationSettings(boolean on, int notifyPlayers) {

    static FlagNotificationSettings forViewer(boolean on) {
        return new FlagNotificationSettings(
                on, Compat.configGet(Config.FLAG_NOTIFY_PLAYERS).get()
        );
    }

    static FlagNotificationSettings read(FriendlyByteBuf buf) {
        return new FlagNotificationSettings(
                buf.readBoolean(), buf.readVarInt()
        );
    }

    void write(FriendlyByteBuf buf) {
        buf.writeBoolean(on);
        buf.writeVarInt(notifyPlayers);
    }
}
