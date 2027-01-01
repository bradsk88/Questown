package ca.bradj.questown.town.rewards;

import ca.bradj.questown.QT;
import ca.bradj.questown.core.init.RewardsInit;
import ca.bradj.questown.town.interfaces.TownInterface;
import ca.bradj.questown.town.quests.MCReward;
import net.minecraft.nbt.CompoundTag;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;

/** Once posted the basics batch (job board and storeroom); kept so saved towns load. */
public class AddBasicsBatchReward extends MCReward {

    public static final String ID = "add_basics_batch";

    private final TownInterface town;

    public AddBasicsBatchReward(
            RewardType<? extends MCReward> rType,
            @NotNull TownInterface entity
    ) {
        super(rType);
        this.town = entity;
    }

    /** The onboarding file posts the basics beat, so a saved reward does nothing. */
    @Override
    protected @NotNull RewardApplier getApplier() {
        return () -> QT.QUESTS_LOGGER.debug(
                "Saved basics reward applied; the onboarding file posts"
                        + " that beat"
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
        return "AddBasicsBatchReward{town=" + town + '}';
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
