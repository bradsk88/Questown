package ca.bradj.questown.gui;

import ca.bradj.questown.jobs.JobID;
import com.google.common.collect.ImmutableList;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

class UIJobLearnerTest {

    private static final UUID HUNTER = UUID.randomUUID();
    private static final UUID SECOND_HUNTER = UUID.randomUUID();
    private static final UUID VETERAN = UUID.randomUUID();

    static Stream<Arguments> learners() {
        return Stream.of(
                Arguments.of(
                        "nobody picked, so the first who can learn is taught",
                        List.of(knows(VETERAN), canLearn(HUNTER),
                                canLearn(SECOND_HUNTER)),
                        null, HUNTER
                ),
                Arguments.of(
                        "a picked villager who can learn is taught",
                        List.of(canLearn(HUNTER), canLearn(SECOND_HUNTER)),
                        SECOND_HUNTER, SECOND_HUNTER
                ),
                Arguments.of(
                        "a pick who already knows it falls back to the first"
                                + " who can learn",
                        List.of(knows(VETERAN), canLearn(HUNTER)),
                        VETERAN, HUNTER
                ),
                Arguments.of(
                        "everyone knows the job, so Unlock teaches nobody",
                        List.of(knows(VETERAN), knows(HUNTER)),
                        null, null
                )
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("learners")
    void learner_isWhoTheUnlockButtonTeaches(
            String why,
            List<UIJob.Face> faces,
            UUID picked,
            UUID expected
    ) {
        UIJob.Face learner = card(faces).learner(picked);
        UUID actual = Optional.ofNullable(learner)
                .map(UIJob.Face::villager)
                .orElse(null);
        assertEquals(expected, actual);
    }

    private static UIJob card(List<UIJob.Face> faces) {
        return new UIJob(
                new JobID("hunter", "sword_half_day"),
                ImmutableList.copyOf(faces),
                ImmutableList.of(),
                ImmutableList.of(),
                new ResourceLocation("questown", "town_gate"),
                ImmutableList.of(),
                ImmutableList.of(),
                null
        );
    }

    private static UIJob.Face canLearn(UUID v) {
        return new UIJob.Face(v, "Villager", false);
    }

    private static UIJob.Face knows(UUID v) {
        return new UIJob.Face(v, "Villager", true);
    }
}
