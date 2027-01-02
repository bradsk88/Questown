package ca.bradj.questown.town.rewards;

import ca.bradj.questown.QT;
import ca.bradj.questown.core.init.RewardsInit;
import ca.bradj.questown.town.interfaces.TownInterface;
import ca.bradj.questown.town.quests.MCReward;
import net.minecraft.nbt.CompoundTag;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;

/** Once posted the empty-room batch; kept so saved towns load. */
public class AddEmptyRoomBatchReward extends MCReward {

    public static final String ID = "add_empty_room_batch";

    public AddEmptyRoomBatchReward(RewardType<? extends MCReward> rType) {
        super(rType);
    }

    /**
     * A town on this build never saves this reward: the onboarding file
     * posts the empty-room beat. One saved by an older build does nothing,
     * and that town's onboarding stops, since old saves are not converted.
     */
    @Override
    protected @NotNull RewardApplier getApplier() {
        return () -> QT.QUESTS_LOGGER.warn(
                "Saved empty-room reward from an older build applied; old"
                        + " saves' onboarding is not converted, so it stops"
                        + " here"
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
        return "AddEmptyRoomBatchReward{}";
    }

    @Override
    public String toNiceString() {
        return "AddEmptyRoomBatch";
    }

    @Override
    public boolean contains(@NotNull RewardType<?> reward) {
        return Objects.equals(RewardsInit.EMPTY_ROOM_BATCH.get().id, reward.id);
    }
}
