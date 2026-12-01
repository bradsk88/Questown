package ca.bradj.questown.jobs.declarative;

import ca.bradj.questown.integration.SpecialRulesRegistry;
import ca.bradj.questown.integration.jobs.JobPhaseModifier;
import ca.bradj.questown.integration.jobs.TripResultsEvent;
import ca.bradj.questown.integration.minecraft.MCHeldItem;
import ca.bradj.questown.town.entity.TownFlagBlockEntity;
import net.minecraft.server.level.ServerLevel;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.function.Supplier;

public class TripResultsHook {

    /** {@code rolled}, passed through each rule's {@link JobPhaseModifier#adjustTripResults} in order. */
    public static Iterable<MCHeldItem> run(
            Collection<String> rules,
            @Nullable TownFlagBlockEntity flag,
            ServerLevel level,
            Iterable<MCHeldItem> rolled,
            Supplier<Iterable<MCHeldItem>> reroll
    ) {
        if (rules.isEmpty()) {
            return rolled;
        }
        TripResultsEvent evt = new TripResultsEvent(flag, level, reroll);
        Iterable<MCHeldItem> out = rolled;
        for (JobPhaseModifier a : SpecialRulesRegistry.getRuleAppliers(rules)) {
            out = a.adjustTripResults(out, evt);
        }
        return out;
    }
}
