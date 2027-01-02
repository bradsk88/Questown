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

    static Stream<Arguments> schoolButtons() {
        return Stream.of(
                Arguments.of(
                        "a starters tab in a town with a school",
                        ChangeRootTabBehaviour.DEFAULT, true, true
                ),
                Arguments.of(
                        "a town without a school has nothing to open",
                        ChangeRootTabBehaviour.DEFAULT, false, false
                ),
                Arguments.of(
                        "the school pick never shows its own button",
                        ChangeRootTabBehaviour.DISCOVERED_OR_RANDOM,
                        true, false
                ),
                Arguments.of(
                        "starters without villager tabs still offer it",
                        new ChangeRootTabBehaviour(
                                false, RootChoices.STARTERS
                        ),
                        true, true
                )
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("schoolButtons")
    void showsSchoolButton_onlyWhereItOpensSomethingNew(
            String why,
            ChangeRootTabBehaviour tab,
            boolean canChooseJobAtSchool,
            boolean expected
    ) {
        Assertions.assertEquals(
                expected, tab.showsSchoolButton(canChooseJobAtSchool), why
        );
    }
}
