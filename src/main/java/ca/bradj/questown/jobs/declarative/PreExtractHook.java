package ca.bradj.questown.jobs.declarative;

import ca.bradj.questown.integration.SpecialRulesRegistry;
import ca.bradj.questown.integration.jobs.BeforeExtractEvent;
import ca.bradj.questown.integration.jobs.JobPhaseModifier;
import ca.bradj.questown.mobs.visitor.ItemAcceptor;
import ca.bradj.questown.world.QTWorldAccess;
import com.google.common.collect.ImmutableList;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.Item;

import java.util.Collection;
import java.util.function.Supplier;

import static ca.bradj.questown.jobs.declarative.PrePostHooks.processMulti;

public class PreExtractHook {

    public static <TOWN> TOWN run(
            TOWN town,
            Collection<String> rules,
            QTWorldAccess world,
            ItemAcceptor<TOWN> itemAcceptor,
            BlockPos position,
            Item lastInsertedItem,
            Runnable clearPoses,
            Supplier<Collection<BlockPos>> jobBlockPositions
    ) {
        ImmutableList<JobPhaseModifier> appliers = SpecialRulesRegistry.getRuleAppliers(rules);
        BeforeExtractEvent<TOWN> bxEvent = new BeforeExtractEvent<>(
                world, itemAcceptor, position, lastInsertedItem, clearPoses, jobBlockPositions
        );
        return processMulti(town, appliers, (o, a) -> a.beforeExtract(o, bxEvent));
    }
}
