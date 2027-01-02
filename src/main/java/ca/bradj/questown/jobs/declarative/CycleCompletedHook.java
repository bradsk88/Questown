package ca.bradj.questown.jobs.declarative;

import ca.bradj.questown.integration.SpecialRulesRegistry;
import ca.bradj.questown.integration.jobs.AfterCycleEvent;
import ca.bradj.questown.integration.jobs.JobPhaseModifier;
import ca.bradj.questown.integration.minecraft.MCHeldItem;
import com.google.common.collect.ImmutableList;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.function.BiFunction;

import static ca.bradj.questown.jobs.declarative.PrePostHooks.processMulti;

public class CycleCompletedHook {

    public static <TOWN> @Nullable TOWN run(
            TOWN town,
            Collection<String> rules,
            ImmutableList<MCHeldItem> consumedItems,
            BiFunction<TOWN, Float, TOWN> hungerUpdater
    ) {
        ImmutableList<JobPhaseModifier> appliers =
                SpecialRulesRegistry.getRuleAppliers(rules);
        AfterCycleEvent<TOWN> event =
                new AfterCycleEvent<>(consumedItems, hungerUpdater);
        return processMulti(
                town,
                appliers,
                (o, a) -> a.afterCycleCompleted(o, event)
        );
    }
}
