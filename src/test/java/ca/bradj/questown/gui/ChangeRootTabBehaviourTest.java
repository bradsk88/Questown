package ca.bradj.questown.gui;

import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.stream.Stream;

class ChangeRootTabBehaviourTest {

    private static final BlockPos OWN_FLAG = new BlockPos(10, 64, -20);
    private static final BlockPos OTHER_FLAG = new BlockPos(500, 70, 300);
    private static final ChangeRootTabBehaviour DISCOVERED_OR_RANDOM =
            VillagerListBehaviour.CHANGE_ROOT.changeRootTab();

    static Stream<Arguments> behaviours() {
        return Stream.of(
                Arguments.of(ChangeRootTabBehaviour.DEFAULT),
                Arguments.of(DISCOVERED_OR_RANDOM),
                Arguments.of(new ChangeRootTabBehaviour(
                        true, RootChoices.DISCOVERED_OR_RANDOM
                )),
                Arguments.of(new ChangeRootTabBehaviour(
                        false, RootChoices.STARTERS
                ))
        );
    }

    @ParameterizedTest
    @MethodSource("behaviours")
    void readsBackWhatWasWritten_soTheClientTabMatchesTheServers(
            ChangeRootTabBehaviour written
    ) {
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        written.write(buf);

        Assertions.assertEquals(written, ChangeRootTabBehaviour.read(buf));
        Assertions.assertEquals(0, buf.readableBytes());
    }

    static Stream<Arguments> villagerFlags() {
        return Stream.of(
                Arguments.of(
                        DISCOVERED_OR_RANDOM, OWN_FLAG, DISCOVERED_OR_RANDOM
                ),
                Arguments.of(
                        DISCOVERED_OR_RANDOM, OTHER_FLAG,
                        ChangeRootTabBehaviour.DEFAULT
                ),
                Arguments.of(
                        DISCOVERED_OR_RANDOM, null,
                        ChangeRootTabBehaviour.DEFAULT
                ),
                Arguments.of(
                        ChangeRootTabBehaviour.DEFAULT, OWN_FLAG,
                        ChangeRootTabBehaviour.DEFAULT
                )
        );
    }

    @ParameterizedTest
    @MethodSource("villagerFlags")
    void forVillagerOf_passesOnOnlyToItsOwnTownsVillagers(
            ChangeRootTabBehaviour own,
            BlockPos villagerFlag,
            ChangeRootTabBehaviour expected
    ) {
        Assertions.assertEquals(
                expected, own.forVillagerOf(OWN_FLAG, villagerFlag)
        );
    }
}
