package ca.bradj.questown.town.rewards;

import ca.bradj.questown.QT;
import ca.bradj.questown.core.init.RewardsInit;
import ca.bradj.questown.town.interfaces.TownInterface;
import ca.bradj.questown.town.quests.MCReward;
import net.minecraft.nbt.CompoundTag;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;

/**
 * Once posted the basics batch (job board and storeroom); kept so saved
 * towns load.
 */
public class AddBasicsBatchReward extends MCReward {

    public static final String ID = "add_basics_batch";

    public AddBasicsBatchReward(RewardType<? extends MCReward> rType) {
        super(rType);
    }

    /**
     * A town on this build never saves this reward: the onboarding file
     * posts the basics beat. One saved by an older build does nothing, and
     * that town's onboarding stops, since old saves are not converted.
     */
    @Override
    protected @NotNull RewardApplier getApplier() {
        return () -> QT.QUESTS_LOGGER.warn(
                "Saved basics reward from an older build applied; old saves'"
                        + " onboarding is not converted, so it stops here"
        );
    }

    @Override
    public boolean addsQuestsWhenApplied() {
        return false;
    }

    @Override
    protected CompoundTag serializeNbt() {
        return new CompoundTag();
    }

    @Override
    protected void deserializeNbt(
            TownInterface entity,
            CompoundTag tag
    ) {
    }

    @Override
    public String toString() {
        return "AddBasicsBatchReward{}";
    }

    @Override
    public String toNiceString() {
        return "AddBasicsBatch[job_board+store_room]";
    }

    @Override
    public boolean contains(@NotNull RewardType<?> reward) {
        return Objects.equals(RewardsInit.BASICS_BATCH.get().id, reward.id);
    }
}
