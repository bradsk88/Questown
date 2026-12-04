package ca.bradj.questown.core.network;

import ca.bradj.questown.gui.ClientAccess;
import ca.bradj.questown.loader.Channel;
import net.minecraft.network.FriendlyByteBuf;

/** Server to client: the town finished its quest path, and more paths are coming in a later update. */
public record OpenPathsComingSoonMessage() implements ClientRunnable {

    public static void encode(
            OpenPathsComingSoonMessage msg,
            FriendlyByteBuf buffer
    ) {
    }

    public static OpenPathsComingSoonMessage decode(FriendlyByteBuf buffer) {
        return new OpenPathsComingSoonMessage();
    }

    public void handle(Channel.Context ctx) {
        ToClientMessage.handle(ctx, this);
    }

    @Override
    public void runOnClient() {
        ClientAccess.openPathsComingSoon();
    }
}
