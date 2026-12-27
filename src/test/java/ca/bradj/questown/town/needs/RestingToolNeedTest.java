package ca.bradj.questown.town.needs;

import ca.bradj.questown.jobs.JobID;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

class RestingToolNeedTest {

    private static final JobID HALF_DAY = new JobID("hunter", "sword_half_day");
    private static final JobID FULL_DAY = new JobID("hunter", "sword_full_day");
    private static final String SWORDS = "#questown:swords";

    @Test
    void aRestingHunterWithNoSword_namesTheSword() {
        // Dev 2026-12-22 21:42: "Status should say they need swords to work tomorrow".
        Assertions.assertEquals(SWORDS, RestingToolNeed.pick(
                Map.of(SWORDS, Set.of(HALF_DAY, FULL_DAY)),
                List.of(),
                HALF_DAY::equals
        ));
    }

    @Test
    void aJobTheVillagerCanRunNow_namesNoTool() {
        Assertions.assertNull(RestingToolNeed.pick(
                Map.of(SWORDS, Set.of(FULL_DAY)),
                List.of(HALF_DAY),
                j -> true
        ));
    }

    @Test
    void aToolOnlyAnotherVillagersJobNeeds_isNotNamed() {
        Assertions.assertNull(RestingToolNeed.pick(
                Map.of(SWORDS, Set.of(FULL_DAY)),
                List.of(),
                HALF_DAY::equals
        ));
    }

    @Test
    void onlyAToolGateHasAToolKey() {
        Assertions.assertEquals(SWORDS, RestingToolNeed.toolKey(new GateReason.Blocked(0, List.of(), List.of(SWORDS))));
        Assertions.assertNull(RestingToolNeed.toolKey(new GateReason.Blocked(1, List.of("#questown:villager_food"), List.of(SWORDS))));
    }
}
