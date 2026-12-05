package ca.bradj.questown.jobs.declarative;

import ca.bradj.questown.integration.SpecialRulesRegistry;
import ca.bradj.questown.integration.jobs.BeforeChooseWorkSpotEvent;
import ca.bradj.questown.integration.jobs.JobPhaseModifier;
import ca.bradj.questown.jobs.WorkPosition;
import ca.bradj.questown.world.QTWorldAccess;
import com.google.common.collect.ImmutableList;
import net.minecraft.core.BlockPos;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;

import static ca.bradj.questown.jobs.declarative.PrePostHooks.processMulti;

public class PreChooseWorkSpotHook {

    private static final Comparator<BlockPos> NO_ORDER = (a, b) -> 0;

    /**
     * The order the job's rules ask for in {@link JobPhaseModifier#beforeChooseWorkSpot}. An earlier rule's order
     * wins; a later rule's only breaks its ties. Without a world, or with no rule asking, every block ties.
     */
    public static Comparator<BlockPos> run(
            Collection<String> rules,
            @Nullable QTWorldAccess world
    ) {
        if (world == null || rules.isEmpty()) {
            return NO_ORDER;
        }
        ImmutableList<JobPhaseModifier> appliers = SpecialRulesRegistry.getRuleAppliers(rules);
        ArrayList<Comparator<BlockPos>> orders = new ArrayList<>();
        BeforeChooseWorkSpotEvent evt = new BeforeChooseWorkSpotEvent(world, orders::add);
        processMulti(false, appliers, (o, a) -> {
            a.beforeChooseWorkSpot(evt);
            return true;
        });
        return orders.stream().reduce(Comparator::thenComparing).orElse(NO_ORDER);
    }

    /** Stable-sorts {@code spots} by their job blocks in the rules' order, so tied spots keep their order. */
    public static ArrayList<WorkPosition<BlockPos>> sort(
            ArrayList<WorkPosition<BlockPos>> spots,
            Collection<String> rules,
            @Nullable QTWorldAccess world
    ) {
        if (spots.size() < 2) {
            return spots;
        }
        spots.sort(Comparator.comparing(WorkPosition::jobBlock, run(rules, world)));
        return spots;
    }
}
