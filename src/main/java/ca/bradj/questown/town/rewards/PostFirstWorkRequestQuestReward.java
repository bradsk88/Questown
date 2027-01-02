package ca.bradj.questown.town.rewards;

import ca.bradj.questown.QT;
import ca.bradj.questown.core.init.RewardsInit;
import ca.bradj.questown.town.interfaces.TownInterface;
import ca.bradj.questown.town.quests.MCReward;
import net.minecraft.nbt.CompoundTag;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;

/** Once posted day 2's first-work-request quest; kept so saved towns load. */
public class PostFirstWorkRequestQuestReward extends MCReward {

    public static final String ID = "post_first_work_request_quest";

    public PostFirstWorkRequestQuestReward(
            RewardType<? extends MCReward> rType
    ) {
        super(rType);
    }

    /**
     * A town on this build never saves this reward: the onboarding file
     * posts the first-work-request beat. One saved by an older build, one
     * waiting in a morning's rewards too, does nothing, and that town's
     * onboarding stops, since old saves are not converted.
     */
    @Override
    protected @NotNull RewardApplier getApplier() {
        return () -> QT.QUESTS_LOGGER.warn(
                "Saved first-work-request reward from an older build"
                        + " applied; old saves' onboarding is not converted,"
                        + " so it stops here"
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
        return "PostFirstWorkRequestQuestReward{}";
    }

    @Override
    public String toNiceString() {
        return "PostFirstWorkRequestQuest";
    }

    @Override
    public boolean contains(@NotNull RewardType<?> reward) {
        return Objects.equals(RewardsInit.FIRST_WORK_REQUEST.get().id, reward.id);
    }
}
