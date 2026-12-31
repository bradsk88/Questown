package ca.bradj.questown.town.entity;

import ca.bradj.questown.jobs.Signals;
import com.google.common.collect.ImmutableMap;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

class SimpleVillagerHandleHungerTest {

    private static final int BASE_FULLNESS = 100;
    private static final int HUNGRY_FULLNESS = 20;

    private static SimpleVillagerHandle.Configs configs(
            int hungryFullness,
            boolean hungerEnabled
    ) {
        return new SimpleVillagerHandle.Configs(
                BASE_FULLNESS, hungryFullness, hungerEnabled, 1, 1, 100, 10,
                100, 0.5f, 100, 100, 23000
        );
    }

    private static final int LIVE_FLAG_TICK_INTERVAL = 10;

    private static SimpleVillagerHandle.Configs liveDrainConfigs() {
        return new SimpleVillagerHandle.Configs(
                BASE_FULLNESS, HUNGRY_FULLNESS, true, LIVE_FLAG_TICK_INTERVAL,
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

    @ParameterizedTest(name = "{1}")
    @CsvSource({
            "1, the dawn reset to 1 drains to -9",
            "25, a partial meal drains to 15"
    })
    void hungerListener_isToldOnTheFirstHungryTick_whenFullnessIsOffTheStepGrid(
            int fullness,
            String reason
    ) {
        UUID villager = UUID.randomUUID();
        SimpleVillagerHandle<String, UUID> handle = handleAtFullness(
                liveDrainConfigs(), villager, fullness
        );
        AtomicReference<UUID> hungryInformed = new AtomicReference<>(null);
        handle.addHungryListener(hungryInformed::set);

        handle.tick(Signals.NOON);

        Assertions.assertEquals(villager, hungryInformed.get(), reason);
    }
}
