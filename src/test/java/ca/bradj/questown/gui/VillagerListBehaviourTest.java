package ca.bradj.questown.gui;

import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.stream.Stream;

class VillagerListBehaviourTest {

    static Stream<Arguments> behaviours() {
        return Stream.of(
                Arguments.of(VillagerListBehaviour.DEFAULT),
                Arguments.of(VillagerListBehaviour.CHANGE_ROOT),
                Arguments.of(new VillagerListBehaviour(
                        VillagerListBehaviour.TabStrip.FLAG,
                        VillagerListBehaviour.Cards.CHANGE_ROOT,
                        ChangeRootTabBehaviour.DEFAULT
                )),
                Arguments.of(new VillagerListBehaviour(
                        VillagerListBehaviour.TabStrip.SCHOOL,
                        VillagerListBehaviour.Cards.STATUS,
                        ChangeRootTabBehaviour.DEFAULT
                ))
        );
    }

    @ParameterizedTest
    @MethodSource("behaviours")
    void readsBackWhatWasWritten_soTheClientListMatchesTheServers(
            VillagerListBehaviour written
    ) {
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        written.write(buf);

        Assertions.assertEquals(written, VillagerListBehaviour.read(buf));
        Assertions.assertEquals(0, buf.readableBytes());
    }
}
