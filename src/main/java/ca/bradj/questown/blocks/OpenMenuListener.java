package ca.bradj.questown.blocks;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;

public interface OpenMenuListener {
    void openMenuRequested(ServerPlayer sp, boolean skipToAdd);

    /** True for the town whose job board is at {@code board}. */
    boolean ownsBoard(BlockPos board);
}
