package ca.bradj.questown.jobs;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ItemProducerJobsTest {

    private static final JobID SWORD_QUARTER_DAY =
            new JobID("hunter", "sword");
    private static final JobID SWORD_HALF_DAY =
            new JobID("hunter", "sword_half_day");
    private static final JobID TANNER = new JobID("crafter", "tanner");

    @Test
    void toShow_addsVillagerSkillThatProducesItem_whenNoJobIsKnownToMakeIt() {
        List<JobID> shown = ItemProducerJobs.toShow(
                List.of(),
                List.of(SWORD_QUARTER_DAY, SWORD_HALF_DAY),
                SWORD_HALF_DAY::equals
        );
        assertEquals(List.of(SWORD_HALF_DAY), shown);
    }

    @Test
    void toShow_isEmpty_whenNeitherKnownJobsNorVillagerSkillsMakeItem() {
        List<JobID> shown = ItemProducerJobs.toShow(
                List.of(),
                List.of(SWORD_QUARTER_DAY, SWORD_HALF_DAY),
                job -> false
        );
        assertEquals(List.of(), shown);
    }

    @Test
    void toShow_listsKnownProducersBeforeVillagerSkills() {
        List<JobID> shown = ItemProducerJobs.toShow(
                List.of(TANNER),
                List.of(SWORD_HALF_DAY),
                job -> true
        );
        assertEquals(List.of(TANNER, SWORD_HALF_DAY), shown);
    }

    @Test
    void toShow_listsSkillOnce_whenItIsAlsoKnownToMakeItem() {
        List<JobID> shown = ItemProducerJobs.toShow(
                List.of(SWORD_HALF_DAY),
                List.of(SWORD_HALF_DAY),
                job -> true
        );
        assertEquals(List.of(SWORD_HALF_DAY), shown);
    }

    @Test
    void toShow_keepsKnownProducer_evenIfItsSkillDetailsLackTheItem() {
        List<JobID> shown = ItemProducerJobs.toShow(
                List.of(TANNER),
                List.of(),
                job -> false
        );
        assertEquals(List.of(TANNER), shown);
    }
}
