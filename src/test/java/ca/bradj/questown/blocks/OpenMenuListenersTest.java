package ca.bradj.questown.blocks;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

class OpenMenuListenersTest {

    private static final BlockPos TOWNS_BOARD = new BlockPos(0, 64, 0);
    private static final BlockPos OTHER_TOWNS_BOARD = new BlockPos(100, 64, 0);
    private static final OpenMenuListener TOWN = townWithBoard(TOWNS_BOARD);
    private static final OpenMenuListener OTHER_TOWN = townWithBoard(OTHER_TOWNS_BOARD);

    private static OpenMenuListener townWithBoard(BlockPos board) {
        return new OpenMenuListener() {
            @Override
            public void openMenuRequested(ServerPlayer sp, boolean skipToAdd) {
            }

            @Override
            public boolean ownsBoard(BlockPos pos) {
                return board.equals(pos);
            }
        };
    }

    private static List<OpenMenuListener> answering(OpenMenuListeners listeners, BlockPos board) {
        List<OpenMenuListener> out = new ArrayList<>();
        listeners.forOwnersOf(board, out::add);
        return out;
    }

    @Test
    void aTownWithTwoBoards_isNotifiedOnce() {
        OpenMenuListeners listeners = new OpenMenuListeners();
        listeners.add(TOWN);
        listeners.add(TOWN);

        Assertions.assertEquals(List.of(TOWN), answering(listeners, TOWNS_BOARD));
    }

    @Test
    void aRemovedTown_isNotNotified() {
        OpenMenuListeners listeners = new OpenMenuListeners();
        listeners.add(TOWN);
        listeners.add(OTHER_TOWN);

        listeners.remove(TOWN);

        Assertions.assertEquals(List.of(), answering(listeners, TOWNS_BOARD));
    }

    /** On a server, clicking your board must not open another player's town. */
    @Test
    void aBoardClick_reachesOnlyTheTownThatOwnsIt() {
        OpenMenuListeners listeners = new OpenMenuListeners();
        listeners.add(TOWN);
        listeners.add(OTHER_TOWN);

        Assertions.assertEquals(List.of(TOWN), answering(listeners, TOWNS_BOARD));
    }
}
