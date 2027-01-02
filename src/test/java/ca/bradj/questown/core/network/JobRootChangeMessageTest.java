package ca.bradj.questown.core.network;

import ca.bradj.questown.gui.BopSource;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.UUID;

class JobRootChangeMessageTest {

    @ParameterizedTest
    @EnumSource(BopSource.class)
    void aPickedRoot_roundTripsOverTheWire(BopSource shown) {
        JobRootChangeMessage msg = new JobRootChangeMessage(
                new BlockPos(-2177, 64, -2288), UUID.randomUUID(),
                shown, "gatherer"
        );
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());

        JobRootChangeMessage.encode(msg, buf);
        JobRootChangeMessage back = JobRootChangeMessage.decode(buf);

        Assertions.assertEquals(msg, back);
    }
}
