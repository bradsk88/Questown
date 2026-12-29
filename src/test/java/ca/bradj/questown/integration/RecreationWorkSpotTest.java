package ca.bradj.questown.integration;

import ca.bradj.questown.integration.jobs.UnsafeVillagerData;
import ca.bradj.questown.town.recreation.RecreationContext;
import ca.bradj.questown.town.recreation.RecreationSites;
import ca.bradj.questown.town.recreation.Seat;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

class RecreationWorkSpotTest {

    private static final Seat SEAT = new Seat(
            new BlockPos(10, 64, 10), Seat.Height.MARKER, Direction.NORTH
    );
    private static final BlockPos FAR = new BlockPos(40, 64, 40);

    private static class MapData implements UnsafeVillagerData {
        final Map<String, String> m = new HashMap<>();

        @Override
        public String get(String key) {
            return m.get(key);
        }

        @Override
        public void write(String key, String value) {
            m.put(key, value);
        }

        @Override
        public void clear(String key) {
            m.remove(key);
        }
    }

    private static class FakeTown implements RecreationContext {
        final RecreationSites sites;
        long now = 1000;
        int scans = 0;
        boolean seatsStand = true;
        final List<String> calls = new ArrayList<>();

        FakeTown(RecreationSites sites) {
            this.sites = sites;
        }

        @Override
        public RecreationSites sites() {
            scans++;
            return sites;
        }

        @Override
        public long now() {
            return now;
        }

        @Override
        public int random(int bound) {
            // Always the first share: sit, on the first free seat.
            return 0;
        }

        @Override
        public Set<BlockPos> claimedSeats() {
            return Set.of();
        }

        @Override
        public boolean isStillASeat(BlockPos pos) {
            return seatsStand;
        }

        @Override
        public void sit(Seat seat) {
            calls.add("sit " + seat.pos().toShortString());
        }

        @Override
        public void standUp() {
            calls.add("stand");
        }
    }

    private static FakeTown oneSeat() {
        return new FakeTown(new RecreationSites(List.of(SEAT)));
    }

    private static void putOnTheTownWander(MapData data, BlockPos spot) {
        data.write(
                RandomShortLivedWorkSpot.DATA_KEY_WORKSPOT_OVERRIDE,
                Long.toString(spot.asLong())
        );
    }

    @Test
    void aTownWithNoSeats_leavesItToTheWander() {
        MapData data = new MapData();
        FakeTown town = new FakeTown(RecreationSites.NONE);
        Assertions.assertFalse(RecreationWorkSpot.step(data, FAR, town));
        Assertions.assertEquals(
                "1100", data.get(RecreationWorkSpot.WANDER_UNTIL)
        );
    }

    @Test
    void whileWandering_theTownIsNotScannedAgain() {
        MapData data = new MapData();
        FakeTown town = new FakeTown(RecreationSites.NONE);
        RecreationWorkSpot.step(data, FAR, town);
        town.now += RecreationWorkSpot.WANDER_FOR - 1;
        Assertions.assertFalse(RecreationWorkSpot.step(data, FAR, town));
        Assertions.assertEquals(1, town.scans);
    }

    @Test
    void aFreeSeat_isTheTarget_andTheVillagerWalksFirst() {
        MapData data = new MapData();
        FakeTown town = oneSeat();
        Assertions.assertTrue(RecreationWorkSpot.step(data, FAR, town));
        Assertions.assertEquals(SEAT.pos(), RecreationWorkSpot.claimedSeat(data));
        Assertions.assertTrue(
                RecreationWorkSpot.hasTargetChanged(data, FAR)
        );
        Assertions.assertEquals(List.of(), town.calls);
    }

    @Test
    void arriving_sitsAWhile_thenStandsAndClears() {
        MapData data = new MapData();
        FakeTown town = oneSeat();
        RecreationWorkSpot.step(data, FAR, town);
        RecreationWorkSpot.step(data, SEAT.pos(), town);
        Assertions.assertEquals(List.of("sit 10, 64, 10"), town.calls);

        town.now += RecreationWorkSpot.SIT_FOR - 1;
        RecreationWorkSpot.step(data, SEAT.pos(), town);
        Assertions.assertEquals(List.of("sit 10, 64, 10"), town.calls);

        town.now += 1;
        RecreationWorkSpot.step(data, SEAT.pos(), town);
        Assertions.assertEquals(List.of("sit 10, 64, 10", "stand"), town.calls);
        Assertions.assertNull(RecreationWorkSpot.claimedSeat(data));
        Assertions.assertEquals(Map.of(), data.m);
    }

    @Test
    void aSeatBrokenMidSit_standsTheVillagerUp() {
        MapData data = new MapData();
        FakeTown town = oneSeat();
        RecreationWorkSpot.step(data, FAR, town);
        RecreationWorkSpot.step(data, SEAT.pos(), town);
        town.seatsStand = false;
        town.now += 1;
        RecreationWorkSpot.step(data, SEAT.pos(), town);
        Assertions.assertEquals(List.of("sit 10, 64, 10", "stand"), town.calls);
        Assertions.assertNull(RecreationWorkSpot.claimedSeat(data));
    }

    @Test
    void aSeatOutOfReach_isGivenUpAfterAWhile() {
        MapData data = new MapData();
        FakeTown town = oneSeat();
        RecreationWorkSpot.step(data, FAR, town);
        town.now += RecreationWorkSpot.GIVE_UP_WALKING - 1;
        RecreationWorkSpot.step(data, FAR, town);
        Assertions.assertEquals(SEAT.pos(), RecreationWorkSpot.claimedSeat(data));

        town.now += 1;
        RecreationWorkSpot.step(data, FAR, town);
        Assertions.assertNull(RecreationWorkSpot.claimedSeat(data));
        Assertions.assertEquals(List.of(), town.calls);
    }

    @Test
    void aVillagerAlreadyOnTheTownWander_isLeftToIt() {
        MapData data = new MapData();
        putOnTheTownWander(data, FAR);
        FakeTown town = oneSeat();
        Assertions.assertFalse(RecreationWorkSpot.step(data, FAR, town));
        Assertions.assertEquals(0, town.scans);
    }
}
