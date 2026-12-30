package ca.bradj.questown.core.network;

import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.UUID;

class OpenSchoolPickMessageTest {

    @Test
    void decodedRequest_namesTheTownAndVillagerThePlayerClicked() {
        OpenSchoolPickMessage msg = new OpenSchoolPickMessage(
                new BlockPos(-2177, 64, -2288), UUID.randomUUID()
        );
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());

        OpenSchoolPickMessage.encode(msg, buf);
        OpenSchoolPickMessage back = OpenSchoolPickMessage.decode(buf);

        Assertions.assertEquals(msg, back);
        Assertions.assertEquals(0, buf.readableBytes());
    }
}
