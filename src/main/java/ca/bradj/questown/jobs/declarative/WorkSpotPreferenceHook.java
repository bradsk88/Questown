package ca.bradj.questown.jobs.declarative;

import ca.bradj.questown.integration.SpecialRulesRegistry;
import ca.bradj.questown.integration.jobs.JobPhaseModifier;
import ca.bradj.questown.integration.jobs.WorkSpotPreferenceEvent;
import ca.bradj.questown.jobs.WorkPosition;
import ca.bradj.questown.world.QTWorldAccess;
import com.google.common.collect.ImmutableList;
import net.minecraft.core.BlockPos;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;

public class WorkSpotPreferenceHook {

    /** The job's rules' total preference for {@code jobBlock}; 0 without a world. */
    public static int score(
            Collection<String> rules,
            @Nullable QTWorldAccess world,
            BlockPos jobBlock
    ) {
        if (world == null || rules.isEmpty()) {
            return 0;
        }
        return score(SpecialRulesRegistry.getRuleAppliers(rules), world, jobBlock);
    }

    private static int score(
            ImmutableList<JobPhaseModifier> appliers,
            QTWorldAccess world,
            BlockPos jobBlock
    ) {
        WorkSpotPreferenceEvent evt = new WorkSpotPreferenceEvent(world, jobBlock);
        int total = 0;
        for (JobPhaseModifier a : appliers) {
            total += a.workSpotPreference(evt);
        }
        return total;
    }

    /** Stable-sorts {@code spots} highest preference first, so equal spots keep their order. */
    public static ArrayList<WorkPosition<BlockPos>> sort(
            ArrayList<WorkPosition<BlockPos>> spots,
            Collection<String> rules,
            @Nullable QTWorldAccess world
    ) {
        if (world == null || rules.isEmpty() || spots.size() < 2) {
            return spots;
        }
        ImmutableList<JobPhaseModifier> appliers = SpecialRulesRegistry.getRuleAppliers(rules);
        Map<BlockPos, Integer> scores = new HashMap<>();
        spots.sort(Comparator.comparingInt((WorkPosition<BlockPos> s) ->
                scores.computeIfAbsent(s.jobBlock(), p -> score(appliers, world, p))).reversed());
        return spots;
    }
}
