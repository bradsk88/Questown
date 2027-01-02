package ca.bradj.questown.jobs.declarative;

import ca.bradj.questown.integration.SpecialRulesRegistry;
import ca.bradj.questown.integration.jobs.AfterInsertItemEvent;
import ca.bradj.questown.integration.jobs.JobPhaseModifier;
import ca.bradj.questown.jobs.WorkedSpot;
import ca.bradj.questown.world.QTWorldAccess;
import com.google.common.collect.ImmutableList;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;

import java.util.Collection;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Function;

import static ca.bradj.questown.jobs.declarative.PrePostHooks.processMulti;

public class PostInsertHook {

    public static <TOWN> TOWN run(
            TOWN town,
            Collection<String> rules,
            QTWorldAccess world,
            WorkedSpot<BlockPos> position,
            ItemStack item,
            Function<TOWN, TOWN> bopClearer,
            Function<TOWN, TOWN> refuseInsert,
            UUID inserter
    ) {
        ImmutableList<JobPhaseModifier> appliers = SpecialRulesRegistry.getRuleAppliers(rules);
        AtomicBoolean refused = new AtomicBoolean();
        Function<TOWN, TOWN> refuse = current -> {
            refused.set(true);
            return refuseInsert.apply(current);
        };
        AfterInsertItemEvent<TOWN> event = new AfterInsertItemEvent<>(
                world, item, position, bopClearer, refuse, inserter);
        return processMulti(town, appliers, (current, rule) ->
                refused.get() ? null : rule.afterInsertItem(current, event));
    }
}
