package ca.bradj.questown.gui;

import io.netty.buffer.Unpooled;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The Blocks of Progress tab's red dot clears after the first withdrawal. */
class BopTabAttentionTest {

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private static FlagTabsEmbedding.FlagInfo info(boolean bopAttention) {
        return new FlagTabsEmbedding.FlagInfo(
                BlockPos.ZERO, true, true, true, true, true, false, false, false, bopAttention
        );
    }

    private static boolean bopDot(FlagTabsEmbedding.FlagInfo fi) {
        return FlagTabs.computeTabDecisions(fi).stream()
                .filter(d -> d.titleKey().equals("tooltips.blocks_of_progress"))
                .findFirst().orElseThrow().hasNotification();
    }

    @Test
    void bopNeverWithdrawn_redDot() {
        assertTrue(bopDot(info(true)));
    }

    @Test
    void bopWithdrawn_noRedDot() {
        assertFalse(bopDot(info(false)));
    }

    @Test
    void bopAttention_survivesTheWire() {
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        info(false).write(buf);
        assertFalse(FlagTabsEmbedding.FlagInfo.read(buf).bopTabAttention());

        FriendlyByteBuf buf2 = new FriendlyByteBuf(Unpooled.buffer());
        info(true).write(buf2);
        assertTrue(FlagTabsEmbedding.FlagInfo.read(buf2).bopTabAttention());
    }
}
