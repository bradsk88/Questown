package ca.bradj.questown.gui;

import ca.bradj.questown.core.network.OpenFlagMenuMessage;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

class FlagTabsTest {

    private static final BlockPos FLAG = new BlockPos(-2177, 64, -2288);

    private static FlagTabsEmbedding.FlagInfo emptiedByATake(
            boolean questsDot,
            boolean bonusFood
    ) {
        return new FlagTabsEmbedding.FlagInfo(
                FLAG, true, true, true, false,
                questsDot, false, bonusFood, false, false
        );
    }

    private static FlagTabsEmbedding.FlagInfo holdingUnseenBlocks() {
        return new FlagTabsEmbedding.FlagInfo(
                FLAG, true, true, true, true,
                true, false, false, false, true
        );
    }

    static Stream<Arguments> cases() {
        return Stream.of(
                Arguments.of(
                        "emptied flag with an open quest: quests",
                        emptiedByATake(true, false), true,
                        OpenFlagMenuMessage.QUESTS
                ),
                Arguments.of(
                        "emptied flag with free food: economics",
                        emptiedByATake(false, true), true,
                        OpenFlagMenuMessage.ECONOMICS
                ),
                Arguments.of(
                        "emptied flag with no dots: villagers overview",
                        emptiedByATake(false, false), true,
                        OpenFlagMenuMessage.VILLAGERS
                ),
                Arguments.of(
                        "blocks the player has not seen: their tab",
                        holdingUnseenBlocks(), true,
                        OpenFlagMenuMessage.BOP
                ),
                Arguments.of(
                        "blocks the player has seen: the next dot",
                        holdingUnseenBlocks(), false,
                        OpenFlagMenuMessage.QUESTS
                )
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("cases")
    void initialFlagTab_followsTheDots_soAnEmptiedFlagLeavesItsBopTab(
            String name,
            FlagTabsEmbedding.FlagInfo info,
            boolean bopTabUnseenByPlayer,
            String expected
    ) {
        assertEquals(
                expected,
                FlagTabs.initialFlagTab(info, bopTabUnseenByPlayer)
        );
    }
}
