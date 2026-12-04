package ca.bradj.questown.town.interfaces;

import org.jetbrains.annotations.Nullable;

public interface WorkStatusHandle<POS, ITEM> extends ImmutableWorkStateContainer<POS, Boolean> {

    boolean canInsertItem(
            ITEM item,
            POS bp
    );

    @Nullable Integer getTimeToNextState(POS bp);

    void drainAllTimers();

    /** The state at which the job working this block holds a finished product, which the stuck reset leaves alone. */
    void rememberMaxState(POS bp, int maxState);
}
