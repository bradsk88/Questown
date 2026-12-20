package ca.bradj.questown.jobs.declarative;

import ca.bradj.questown.integration.SpecialRulesRegistry;
import ca.bradj.questown.integration.jobs.AfterGenerateResultsEvent;
import ca.bradj.questown.integration.jobs.JobPhaseModifier;
import ca.bradj.questown.integration.minecraft.MCHeldItem;
import ca.bradj.questown.jobs.gatherer.LootTrip;
import ca.bradj.questown.town.entity.TownFlagBlockEntity;
import com.google.common.collect.ImmutableList;
import net.minecraft.server.level.ServerLevel;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;

import static ca.bradj.questown.jobs.declarative.PrePostHooks.processMulti;

public class PostGenerateResultsHook {

    /**
     * {@code generated}, after each rule's {@link JobPhaseModifier#afterGenerateResults} in the order the job
     * lists them. Each rule sees the results the previous rule left.
     */
    public static Iterable<MCHeldItem> run(
            Collection<String> rules,
            @Nullable TownFlagBlockEntity flag,
            ServerLevel level,
            Iterable<MCHeldItem> generated,
            @Nullable LootTrip trip,
            Supplier<Iterable<MCHeldItem>> reroll
    ) {
        if (rules.isEmpty()) {
            return generated;
        }
        ImmutableList<JobPhaseModifier> appliers = SpecialRulesRegistry.getRuleAppliers(rules);
        Iterable<MCHeldItem> out = processMulti(generated, appliers, (current, a) -> {
            AtomicReference<Iterable<MCHeldItem>> results = new AtomicReference<>(current);
            a.afterGenerateResults(new AfterGenerateResultsEvent(
                    flag, level, ImmutableList.copyOf(current), trip, reroll, results::set));
            return results.get();
        });
        return out == null ? generated : out;
    }
}
