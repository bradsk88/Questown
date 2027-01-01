package ca.bradj.questown.town.entity;

import ca.bradj.questown.town.quests.paths.OnboardingPaths;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

class OnboardingSaveTest {

    private static CompoundTag convertedWith(Set<String> skipped) {
        OnboardingSave converted = new OnboardingSave();
        converted.markConverted(skipped);
        CompoundTag tag = new CompoundTag();
        converted.save(tag);
        return tag;
    }

    static Stream<Arguments> savedTags() {
        return Stream.of(
                Arguments.of("converted, with a beat counted done",
                        convertedWith(Set.of(OnboardingPaths.EMPTY_ROOM_BATCH)),
                        false, Set.of(OnboardingPaths.EMPTY_ROOM_BATCH)),
                Arguments.of("converted, with no beat counted done",
                        convertedWith(Set.of()), false, Set.of()),
                Arguments.of("saved before the file, so it needs converting",
                        new CompoundTag(), true, Set.of())
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("savedTags")
    void load_readsWhatWasSaved_andAnOlderTagNeedsConversion(
            String reason,
            CompoundTag saved,
            boolean needsConversion,
            Set<String> skipped
    ) {
        OnboardingSave loaded = new OnboardingSave();

        loaded.load(saved);

        assertEquals(needsConversion, loaded.needsConversion(), reason);
        assertEquals(skipped, loaded.skipped(), reason);
    }
}
