package ca.bradj.questown.town;

import ca.bradj.questown.jobs.JobID;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

class SkillRoomKnownTest {

    private static final JobID STOCK_FOOD = new JobID("cook", "stock_food");
    private static final JobID BREAD = new JobID("baker", "bread");
    private static final JobID GATHER = new JobID("gatherer", "any");
    private static final ResourceLocation STOCK_KITCHEN = new ResourceLocation("questown", "stock_kitchen");
    private static final ResourceLocation BAKERY = new ResourceLocation("questown", "bakery");

    @Test
    void aLockedSkillWhoseRoomTheTownNeverHad_isUnknown() {
        // Dev 2026-12-22 22:16: stock food shown though the town never had a stockable kitchen.
        Set<JobID> unknown = SkillRoomKnown.unknown(
                List.of(STOCK_FOOD, BREAD, GATHER),
                j -> false,
                Map.of(STOCK_FOOD, STOCK_KITCHEN, BREAD, BAKERY)::get,
                Set.of(BAKERY)::contains
        );
        Assertions.assertEquals(Set.of(STOCK_FOOD), unknown);
    }

    @Test
    void anUnlockedSkill_isNeverUnknown() {
        Assertions.assertEquals(Set.of(), SkillRoomKnown.unknown(
                List.of(STOCK_FOOD),
                STOCK_FOOD::equals,
                j -> STOCK_KITCHEN,
                r -> false
        ));
    }
}
