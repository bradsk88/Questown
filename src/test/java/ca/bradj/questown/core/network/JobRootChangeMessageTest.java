package ca.bradj.questown.core.network;

import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.UUID;

class JobRootChangeMessageTest {

    @Test
    void aPickedRoot_roundTripsOverTheWire() {
        JobRootChangeMessage msg = new JobRootChangeMessage(
                new BlockPos(-2177, 64, -2288), UUID.randomUUID(),
                true, "gatherer"
        );
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());

        JobRootChangeMessage.encode(msg, buf);
        JobRootChangeMessage back = JobRootChangeMessage.decode(buf);

        Assertions.assertEquals(msg, back);
    }
}
