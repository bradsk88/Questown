package ca.bradj.questown.town.entity;

import com.google.common.collect.ImmutableMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Map;
import java.util.UUID;

class TownVillagerHandlerSerializerTest {

    private final TownVillagerHandlerSerializer serializer =
            new TownVillagerHandlerSerializer();

    @Test
    void latch_survivesDiskRoundTrip_soTheEarnedBlockIsStillDeposited()
            throws IOException {
        Map<UUID, Boolean> latches = Map.of(UUID.randomUUID(), true);

        Map<UUID, Boolean> loaded = roundTripThroughDisk(latches);

        Assertions.assertEquals(latches, loaded);
    }

    @Test
    void latches_ofSeveralVillagers_loadPerVillager_soOnlyEarnersDeposit()
            throws IOException {
        Map<UUID, Boolean> latches = Map.of(
                UUID.randomUUID(), true,
                UUID.randomUUID(), true,
                UUID.randomUUID(), false
        );

        Map<UUID, Boolean> loaded = roundTripThroughDisk(latches);

        Assertions.assertEquals(latches, loaded);
    }

    @Test
    void saveWithNoLatchKey_loadsNoLatches_becauseNoneWereRecorded() {
        ImmutableMap<UUID, Boolean> loaded =
                serializer.deserializeBlockOfProgressLatches(new CompoundTag());

        Assertions.assertEquals(ImmutableMap.of(), loaded);
    }

    private Map<UUID, Boolean> roundTripThroughDisk(
            Map<UUID, Boolean> latches
    ) throws IOException {
        CompoundTag saved = new CompoundTag();
        serializer.serializeBlockOfProgressLatches(saved, latches);
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        NbtIo.writeCompressed(saved, bytes);
        CompoundTag read = NbtIo.readCompressed(
                new ByteArrayInputStream(bytes.toByteArray()), net.minecraft.nbt.NbtAccounter.unlimitedHeap()
        );
        return serializer.deserializeBlockOfProgressLatches(read);
    }
}
