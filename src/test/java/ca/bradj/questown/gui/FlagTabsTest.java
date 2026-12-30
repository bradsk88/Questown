package ca.bradj.questown.gui;

import ca.bradj.questown.core.network.OpenFlagMenuMessage;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.Optional;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

class FlagTabsTest {

    private static final BlockPos FLAG = new BlockPos(-2177, 64, -2288);
    private static final boolean PRESELECT_BOP = true;
    private static final boolean NO_PRESELECT_BOP = false;

    private static FlagTabsEmbedding.FlagInfo info(
            boolean holdsBlocks,
            boolean full,
            boolean unreadQuests,
            boolean economicsShown,
            boolean freeFood,
            boolean unreadBlocks
    ) {
        return new FlagTabsEmbedding.FlagInfo(
                FLAG, true, true, economicsShown, holdsBlocks,
                unreadQuests, full, freeFood, false, unreadBlocks
        );
    }

    private static FlagTabsEmbedding.FlagInfo emptiedFlag() {
        return info(false, false, false, true, false, false);
    }

    private static FlagTabsEmbedding.FlagInfo emptiedFlagWithUnreadQuests() {
        return info(false, false, true, true, false, false);
    }

    private static FlagTabsEmbedding.FlagInfo emptiedFlagWithFreeFood() {
        return info(false, false, false, true, true, false);
    }

    private static FlagTabsEmbedding.FlagInfo freeFoodButNoEconomicsTab() {
        return info(false, false, false, false, true, false);
    }

    private static FlagTabsEmbedding.FlagInfo unreadBlocksAndQuests() {
        return info(true, false, true, true, false, true);
    }

    private static FlagTabsEmbedding.FlagInfo fullFlagWithUnreadQuests() {
        return info(true, true, true, true, false, false);
    }

    static Stream<Arguments> initialTabCases() {
        return Stream.of(
                Arguments.of(
                        "no blocks, unread quests: Quests, the first "
                                + "tab with an unread marker",
                        emptiedFlagWithUnreadQuests(), PRESELECT_BOP,
                        OpenFlagMenuMessage.QUESTS
                ),
                Arguments.of(
                        "no blocks, free food: Economics, the only "
                                + "tab with an unread marker",
                        emptiedFlagWithFreeFood(), PRESELECT_BOP,
                        OpenFlagMenuMessage.ECONOMICS
                ),
                Arguments.of(
                        "free food with no Economics tab: Villagers, "
                                + "since a hidden tab can't open",
                        freeFoodButNoEconomicsTab(), PRESELECT_BOP,
                        OpenFlagMenuMessage.VILLAGERS
                ),
                Arguments.of(
                        "no unread markers: Villagers, the overview",
                        emptiedFlag(), PRESELECT_BOP,
                        OpenFlagMenuMessage.VILLAGERS
                ),
                Arguments.of(
                        "unread blocks: Blocks of Progress, which "
                                + "outranks Quests",
                        unreadBlocksAndQuests(), PRESELECT_BOP,
                        OpenFlagMenuMessage.BOP
                ),
                Arguments.of(
                        "blocks already viewed: Quests, since viewed "
                                + "blocks no longer outrank it",
                        unreadBlocksAndQuests(), NO_PRESELECT_BOP,
                        OpenFlagMenuMessage.QUESTS
                ),
                Arguments.of(
                        "full flag: Blocks of Progress, since more "
                                + "blocks would be lost",
                        fullFlagWithUnreadQuests(), NO_PRESELECT_BOP,
                        OpenFlagMenuMessage.BOP
                )
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("initialTabCases")
    void initialFlagTab_opensTheFirstTabWithAnUnreadMarker(
            String name,
            FlagTabsEmbedding.FlagInfo info,
            boolean preSelectBopTab,
            String expected
    ) {
        assertEquals(expected, FlagTabs.initialFlagTab(info, preSelectBopTab));
    }

    static Stream<Arguments> tabAfterTakeCases() {
        return Stream.of(
                Arguments.of(
                        "2 blocks left: stay, the tab still has blocks",
                        2, unreadBlocksAndQuests(), Optional.empty()
                ),
                Arguments.of(
                        "1 block left: stay, the tab still has a block",
                        1, unreadBlocksAndQuests(), Optional.empty()
                ),
                Arguments.of(
                        "none left, unread quests: open Quests, the "
                                + "flag's initial tab",
                        0, emptiedFlagWithUnreadQuests(),
                        Optional.of(OpenFlagMenuMessage.QUESTS)
                ),
                Arguments.of(
                        "none left, no unread markers: open Villagers, "
                                + "the flag's initial tab",
                        0, emptiedFlag(),
                        Optional.of(OpenFlagMenuMessage.VILLAGERS)
                )
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("tabAfterTakeCases")
    void tabAfterTake_leavesTheBlocksOfProgressTabOnlyOnceItIsEmpty(
            String name,
            int blocksLeft,
            FlagTabsEmbedding.FlagInfo info,
            Optional<String> expected
    ) {
        assertEquals(
                expected,
                FlagTabs.tabAfterTake(blocksLeft, info, PRESELECT_BOP)
        );
    }

    @Test
    void bothTabsHaveDots_bopGetsInitialFocus() {
        assertEquals(
                OpenFlagMenuMessage.BOP,
                FlagTabs.initialFlagTab(false, false, true, true, false)
        );
    }

    @Test
    void onlyQuestsDot_questsGetsInitialFocus() {
        assertEquals(
                OpenFlagMenuMessage.QUESTS,
                FlagTabs.initialFlagTab(false, false, false, true, false)
        );
    }

    @Test
    void fullFlag_opensBop() {
        assertEquals(
                OpenFlagMenuMessage.BOP,
                FlagTabs.initialFlagTab(true, true, false, true, false)
        );
    }

    @Test
    void villagersDot_beatsBopAndQuests() {
        assertEquals(
                OpenFlagMenuMessage.VILLAGERS,
                FlagTabs.initialFlagTab(false, true, true, true, true)
        );
    }

    @Test
    void onlyEconomicsDot_opensEconomics() {
        assertEquals(
                OpenFlagMenuMessage.ECONOMICS,
                FlagTabs.initialFlagTab(false, false, false, false, true)
        );
    }

    @Test
    void questsDot_beatsEconomics() {
        assertEquals(
                OpenFlagMenuMessage.QUESTS,
                FlagTabs.initialFlagTab(false, false, false, true, true)
        );
    }

    @Test
    void nothingToSee_villagersOverview() {
        assertEquals(
                OpenFlagMenuMessage.VILLAGERS,
                FlagTabs.initialFlagTab(false, false, false, false, false)
        );
    }
}
