package ca.bradj.questown.town.entity;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TownFlagsTest {

    private final List<TownFlagBlockEntity> registered = new ArrayList<>();

    @AfterEach
    void forgetAll() {
        registered.forEach(TownFlags::unregister);
    }

    private TownFlagBlockEntity register(UUID uuid) {
        TownFlagBlockEntity flag = Mockito.mock(TownFlagBlockEntity.class);
        Mockito.when(flag.getUUID()).thenReturn(uuid);
        TownFlags.register(uuid, flag);
        registered.add(flag);
        return flag;
    }

    @Test
    void reloadedFlag_leavesOnlyTheNewInstance() {
        TownFlagBlockEntity beforeUnload = register(UUID.randomUUID());
        TownFlags.unregister(beforeUnload);
        TownFlagBlockEntity afterReload = register(UUID.randomUUID());

        assertEquals(List.of(afterReload), List.copyOf(TownFlags.all()));
    }

    @Test
    void relocatedFlag_removingTheOldInstanceKeepsTheNewOne() {
        UUID town = UUID.randomUUID();
        TownFlagBlockEntity oldSpot = register(town);
        TownFlagBlockEntity newSpot = register(town);

        TownFlags.unregister(oldSpot);

        assertEquals(List.of(newSpot), List.copyOf(TownFlags.all()));
    }

    /** onChunkUnloaded and then setRemoved both unregister the same flag. */
    @Test
    void unregisteringTwice_leavesTheOtherFlags() {
        TownFlagBlockEntity unloaded = register(UUID.randomUUID());
        TownFlagBlockEntity other = register(UUID.randomUUID());

        TownFlags.unregister(unloaded);
        TownFlags.unregister(unloaded);

        assertEquals(List.of(other), List.copyOf(TownFlags.all()));
    }
}
