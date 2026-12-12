package ca.bradj.questown.town;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FlagWakeTest {

    private static final long DAY = 24000;

    @Test
    void reload_waitsForRooms_thenWarps() {
        // A world reload: the flag object is new, the NBT reference tick is a day old.
        FlagWake wake = new FlagWake();
        assertEquals(FlagWake.Action.WAIT_FOR_ROOMS, wake.onTick(DAY, 1000, false));
        assertEquals(FlagWake.Action.WAIT_FOR_ROOMS, wake.onTick(DAY + 1, 1050, false));
        // The rooms are back: the absence is still an absence, not mistaken for a time jump.
        assertEquals(FlagWake.Action.ABSENCE, wake.onTick(DAY + 2, 1100, true));
    }

    @Test
    void reload_hasNotWoken_untilTheRoomsAreBack() {
        FlagWake wake = new FlagWake();
        assertFalse(wake.hasWoken(), "a reloaded flag had woken before its first tick");
        wake.onTick(DAY, 1000, false);
        assertFalse(wake.hasWoken(), "the flag had woken while waiting for rooms");
        wake.onTick(DAY + 1, 1050, true);
        assertTrue(wake.hasWoken(), "the flag had not woken after the absence");
    }

    @Test
    void reload_roomsAlreadyScanned_warpsAtOnce() {
        FlagWake wake = new FlagWake();
        assertEquals(FlagWake.Action.ABSENCE, wake.onTick(DAY, 1000, true));
    }

    @Test
    void reload_smallGap_stillWaitsForRooms() {
        // A new flag object is waking even with no game time gone: its first tick must not run on empty rooms.
        FlagWake wake = new FlagWake();
        assertEquals(FlagWake.Action.WAIT_FOR_ROOMS, wake.onTick(0, 1000, false));
        assertEquals(FlagWake.Action.ABSENCE, wake.onTick(1, 1050, true));
    }

    @Test
    void awakeTown_timeJump_doesNotWaitForRooms() {
        // A sleep or /time set while the town ticks: no warp, so rooms don't matter.
        FlagWake wake = new FlagWake();
        wake.onFirstTick(1000);
        assertEquals(FlagWake.Action.TIME_JUMP, wake.onTick(DAY, 1050, false));
    }

    @Test
    void normalTick_keepsTime() {
        FlagWake wake = new FlagWake();
        wake.onFirstTick(1000);
        assertEquals(FlagWake.Action.KEEP_TIME, wake.onTick(1, 1050, false));
    }

    @Test
    void longWallClockGap_isAnAbsence() {
        // The flag's chunk unloaded and came back: the wall clock moved on as well as the game time.
        FlagWake wake = new FlagWake();
        wake.onFirstTick(1000);
        assertEquals(FlagWake.Action.ABSENCE, wake.onTick(DAY, 60_000, true));
    }
}
