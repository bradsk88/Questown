package ca.bradj.questown.gui;

import ca.bradj.questown.core.network.OpenFlagMenuMessage;
import com.google.common.collect.ImmutableList;
import io.netty.buffer.Unpooled;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GiftTabTest {

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private static FlagTabsEmbedding.FlagInfo info(boolean showGiftTab) {
        return new FlagTabsEmbedding.FlagInfo(
                BlockPos.ZERO, true, true, true, false, true, false,
                showGiftTab, true, false
        );
    }

    @Test
    void unclaimedGift_isTheFirstTabWithARedDotSoItIsHardToMiss() {
        FlagTabs.TabDecision first =
                FlagTabs.computeTabDecisions(info(true)).get(0);
        assertEquals(FlagTabs.GIFT_TAB_KEY, first.titleKey());
        assertTrue(first.visible());
        assertTrue(first.hasNotification());
    }

    @Test
    void claimedGift_tabIsHiddenBecauseNothingIsLeftToClaim() {
        FlagTabs.TabDecision gift =
                decision(info(false), FlagTabs.GIFT_TAB_KEY);
        assertFalse(gift.visible());
        assertFalse(gift.hasNotification());
    }

    @Test
    void economicsTab_hasNoRedDotBecauseTheGiftTabCarriesTheFreeGift() {
        String economics = "tooltips.economics";
        assertFalse(decision(info(true), economics).hasNotification());
        assertFalse(decision(info(false), economics).hasNotification());
    }

    @Test
    void giftTabFlag_readsBackAsWritten() {
        assertTrue(roundTrip(info(true)).showGiftTab());
        assertFalse(roundTrip(info(false)).showGiftTab());
    }

    @Test
    void otherTabs_canOpenTheGiftTab() {
        assertTrue(FlagTabs.allExcept(OpenFlagMenuMessage.SETTINGS)
                .contains(OpenFlagMenuMessage.GIFT));
        assertFalse(FlagTabs.allExcept(OpenFlagMenuMessage.GIFT)
                .contains(OpenFlagMenuMessage.GIFT));
    }

    private static FlagTabs.TabDecision decision(
            FlagTabsEmbedding.FlagInfo fi,
            String key
    ) {
        ImmutableList<FlagTabs.TabDecision> all =
                FlagTabs.computeTabDecisions(fi);
        return all.stream()
                .filter(d -> d.titleKey().equals(key))
                .findFirst()
                .orElseThrow();
    }

    private static FlagTabsEmbedding.FlagInfo roundTrip(
            FlagTabsEmbedding.FlagInfo fi
    ) {
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        fi.write(buf);
        return FlagTabsEmbedding.FlagInfo.read(buf);
    }
}
