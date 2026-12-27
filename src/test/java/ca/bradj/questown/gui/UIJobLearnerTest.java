package ca.bradj.questown.gui;

import ca.bradj.questown.jobs.JobID;
import com.google.common.collect.ImmutableList;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

// Who the job card's Unlock button teaches.
class UIJobLearnerTest {

    private static final UUID HUNTER = UUID.randomUUID();
    private static final UUID SECOND_HUNTER = UUID.randomUUID();
    private static final UUID VETERAN = UUID.randomUUID();

    private static UIJob card(UIJob.Face... faces) {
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

    @Test
    void nobodyPicked_teachesTheFirstWhoCanLearn() {
        UIJob job = card(knows(VETERAN), canLearn(HUNTER), canLearn(SECOND_HUNTER));
        assertEquals(HUNTER, job.learner(null).villager());
    }

    @Test
    void aPickedLearner_isTaught() {
        UIJob job = card(canLearn(HUNTER), canLearn(SECOND_HUNTER));
        assertEquals(SECOND_HUNTER, job.learner(SECOND_HUNTER).villager());
    }

    // A pick from another card (or a villager who already knows it) falls back to the first learner.
    @Test
    void aPickThatCannotLearn_fallsBackToTheFirst() {
        UIJob job = card(knows(VETERAN), canLearn(HUNTER));
        assertEquals(HUNTER, job.learner(VETERAN).villager());
    }

    @Test
    void everyoneKnowsTheJob_noLearner() {
        UIJob job = card(knows(VETERAN), knows(HUNTER));
        assertNull(job.learner(null));
    }
}
