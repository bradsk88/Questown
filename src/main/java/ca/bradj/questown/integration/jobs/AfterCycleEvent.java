package ca.bradj.questown.integration.jobs;

import ca.bradj.questown.integration.minecraft.MCHeldItem;
import com.google.common.collect.ImmutableList;

import java.util.function.BiFunction;

/**
 * A finished work cycle: the items the villager used up during it, and a way
 * to feed the villager.
 */
public record AfterCycleEvent<CONTEXT>(
        ImmutableList<MCHeldItem> consumedItems,
        BiFunction<CONTEXT, Float, CONTEXT> hungerUpdater
) {
}
