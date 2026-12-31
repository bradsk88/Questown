package ca.bradj.questown.town.entity;

import ca.bradj.questown.jobs.Signals;
import com.google.common.collect.ImmutableMap;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

class SimpleVillagerHandleHungerTest {

    private static final int BASE_FULLNESS = 100;
    private static final int HUNGRY_FULLNESS = 20;

    private static SimpleVillagerHandle.Configs configs(
            int hungryFullness,
            boolean hungerEnabled
    ) {
        return configs(hungryFullness, hungerEnabled, 1);
    }

    private static SimpleVillagerHandle.Configs configs(
            int hungryFullness,
            boolean hungerEnabled,
            long flagTickInterval   // fullness drained per hunger tick
    ) {
        return new SimpleVillagerHandle.Configs(
                BASE_FULLNESS, hungryFullness, hungerEnabled, flagTickInterval,
                1, 100, 10, 100, 0.5f, 100, 100, 23000
        );
    }

    private static SimpleVillagerHandle<String, UUID> handleAtFullness(
            SimpleVillagerHandle.Configs configs,
            UUID villager,
            int fullness
    ) {
        SimpleVillagerHandle<String, UUID> handle = new SimpleVillagerHandle<>(
                new SimpleVillagerHandleTest.TestDelegator(), configs
        );
        handle.initialize(
                ImmutableMap.of(villager, fullness),
                ImmutableMap.of(),
                ImmutableMap.of(),
                ImmutableMap.of(),
                ImmutableMap.of(),
                configs.hungerEnabled()
        );
        handle.register(villager);
        return handle;
    }

    private static SimpleVillagerHandle<String, UUID> handleAtFullness(
            UUID villager,
            int fullness
    ) {
        return handleAtFullness(
                configs(HUNGRY_FULLNESS, true), villager, fullness
        );
    }

    @ParameterizedTest(name = "{2}")
    @CsvSource({
            "20, true, at the hungry fullness counts as hungry",
            "21, false, one above the hungry fullness is still fed",
            "0, true, at zero is starving and so hungry",
            "-5, true, below zero is starving and so hungry"
    })
    void isHungry_atOrBelowTheHungryFullness(
            int fullness,
            boolean expectedHungry,
            String reason
    ) {
        UUID villager = UUID.randomUUID();
        SimpleVillagerHandle<String, UUID> handle = handleAtFullness(
                villager, fullness
        );

        Assertions.assertEquals(
                expectedHungry, handle.isHungry(villager), reason
        );
    }

    @Test
    void atTheHungryFullness_isNotStarving_becauseStarvingStartsAtZero() {
        UUID villager = UUID.randomUUID();
        SimpleVillagerHandle<String, UUID> handle = handleAtFullness(
                villager, HUNGRY_FULLNESS
        );

        Assertions.assertFalse(handle.isStarving(villager));
    }

    @Test
    void starvingVillager_isHungry_evenAboveTheHungryFullness() {
        UUID villager = UUID.randomUUID();
        SimpleVillagerHandle<String, UUID> handle = handleAtFullness(
                villager, BASE_FULLNESS
        );
        handle.setStarving(villager, true);

        Assertions.assertTrue(handle.isHungry(villager));
    }

    @Test
    void hungerDisabled_isNeverHungry() {
        UUID villager = UUID.randomUUID();
        SimpleVillagerHandle<String, UUID> handle = handleAtFullness(
                configs(HUNGRY_FULLNESS, false), villager, 0
        );

        Assertions.assertFalse(handle.isHungry(villager));
    }

    @Test
    void hungryFullnessAtTheBase_fullVillagerIsNotHungry() {
        UUID villager = UUID.randomUUID();
        SimpleVillagerHandle<String, UUID> handle = handleAtFullness(
                configs(BASE_FULLNESS, true), villager, BASE_FULLNESS
        );

        Assertions.assertFalse(handle.isHungry(villager));
    }

    @Test
    void hungryVillager_isFlaggedStarvingAtZero() {
        UUID villager = UUID.randomUUID();
        SimpleVillagerHandle<String, UUID> handle = handleAtFullness(
                villager, HUNGRY_FULLNESS
        );

        for (int i = 0; i < HUNGRY_FULLNESS - 1; i++) {
            handle.tick(Signals.NOON);
        }
        Assertions.assertFalse(handle.isStarving(villager));
        handle.tick(Signals.NOON);
        Assertions.assertTrue(handle.isStarving(villager));
    }

    @Test
    void hungerListener_isToldAtTheHungryFullness_withoutMarkingStarving() {
        UUID villager = UUID.randomUUID();
        SimpleVillagerHandle<String, UUID> handle = handleAtFullness(
                villager, HUNGRY_FULLNESS + 1
        );
        AtomicReference<UUID> hungryInformed = new AtomicReference<>(null);
        handle.addHungryListener(hungryInformed::set);

        handle.tick(Signals.NOON);

        Assertions.assertEquals(villager, hungryInformed.get());
        Assertions.assertFalse(handle.isStarving(villager));
    }

    @Test
    void hungerListener_staysSilentAboveTheHungryFullness() {
        UUID villager = UUID.randomUUID();
        SimpleVillagerHandle<String, UUID> handle = handleAtFullness(
                villager, HUNGRY_FULLNESS + 11
        );
        AtomicReference<UUID> hungryInformed = new AtomicReference<>(null);
        handle.addHungryListener(hungryInformed::set);

        handle.tick(Signals.NOON);

        Assertions.assertNull(hungryInformed.get());
    }

    @ParameterizedTest(name = "{2}")
    @CsvSource({
            "1, true, fullness 1 (makeAllTotallyHungry) drains to -9",
            "25, true, fullness 25 drains to 15",
            "30, true, fullness 30 drains to exactly the hungry fullness",
            "35, false, fullness 35 drains to 25, still above it"
    })
    void hungerListener_isToldAtOrBelowHungry_fromAnyFullness(
            int fullness,
            boolean expectedTold,
            String reason
    ) {
        UUID villager = UUID.randomUUID();
        SimpleVillagerHandle<String, UUID> handle = handleAtFullness(
                configs(HUNGRY_FULLNESS, true, 10), villager, fullness
        );
        AtomicReference<UUID> hungryInformed = new AtomicReference<>(null);
        handle.addHungryListener(hungryInformed::set);

        handle.tick(Signals.NOON);

        UUID expected = expectedTold ? villager : null;
        Assertions.assertEquals(expected, hungryInformed.get(), reason);
    }

    @Test
    void hungerListener_repeatsEachTick_untilTheVillagerEats() {
        UUID villager = UUID.randomUUID();
        SimpleVillagerHandle<String, UUID> handle = handleAtFullness(
                configs(HUNGRY_FULLNESS, true, 10), villager, 1
        );
        AtomicInteger timesTold = new AtomicInteger();
        handle.addHungryListener(e -> timesTold.incrementAndGet());

        handle.tick(Signals.NOON);
        handle.tick(Signals.NOON);

        Assertions.assertEquals(2, timesTold.get());
    }
}
