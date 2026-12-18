package ca.bradj.questown.town;

import ca.bradj.questown.core.VillagerUUID;
import ca.bradj.questown.jobs.JobID;
import ca.bradj.questown.jobs.Signals.DayTime;
import ca.bradj.questown.town.entity.TownFlagState;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;

/** {@link PostDowntimeWarper} cycles through its own villager's jobs, so a warp never runs a job that villager hasn't unlocked. */
class PostDowntimeWarperVillagerJobsTest {

    private static final JobID FALLBACK = new JobID("cook", "seeking_work");
    private static final JobID PORKCHOP = new JobID("cook", "porkchop");
    private static final VillagerUUID SKILLED = VillagerUUID.random();
    private static final VillagerUUID UNSKILLED = VillagerUUID.random();

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void villagerWithoutTheSkill_fallsBack() {
        Assertions.assertEquals(FALLBACK, warperFor(UNSKILLED).resolveJob(1));
    }

    @Test
    void warper_asksForItsOwnVillagersJobs() {
        OnlySkilledCooksPorkchop work = new OnlySkilledCooksPorkchop();
        warperFor(work, UNSKILLED).resolveJob(1);
        Assertions.assertEquals(UNSKILLED, work.askedFor);
    }

    private static PostDowntimeWarper warperFor(VillagerUUID vuid) {
        return warperFor(new OnlySkilledCooksPorkchop(), vuid);
    }

    private static PostDowntimeWarper warperFor(TownFlagState.Work work, VillagerUUID vuid) {
        return new PostDowntimeWarper(work, FALLBACK, 0, vuid, new BlockPos(0, 64, 0), List.of(), null);
    }

    /** Offers porkchop only to the villager that unlocked it, as the town's unlock filter does. */
    private static class OnlySkilledCooksPorkchop implements TownFlagState.Work {
        private VillagerUUID askedFor;

        @Override
        public void recomputeNow() {
        }

        @Override
        public JobID getRandomFinishableWork(JobID jobID, VillagerUUID vuid, DayTime dayTime, long ticksElapsed) {
            return null;
        }

        @Override
        public List<JobID> getPreselectedJobs(JobID currentJob, VillagerUUID vuid) {
            askedFor = vuid;
            return SKILLED.equals(vuid) ? List.of(PORKCHOP) : List.of();
        }

        @Override
        public long getTotalDuration(JobID jobID, VillagerUUID vuid) {
            return 0;
        }

        @Override
        public int getWarpTicksPerCycle(JobID jobID, VillagerUUID vuid) {
            return 0;
        }
    }
}
