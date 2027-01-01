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

    private final TownInterface town;

    public AddEmptyRoomBatchReward(
            RewardType<? extends MCReward> rType,
            @NotNull TownInterface entity
    ) {
        super(rType);
        this.town = entity;
    }

    /** The onboarding file posts the empty-room beat, so a saved reward does nothing. */
    @Override
    protected @NotNull RewardApplier getApplier() {
        return () -> QT.QUESTS_LOGGER.debug(
                "Saved empty-room reward applied; the onboarding file posts"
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
        return "AddEmptyRoomBatchReward{town=" + town + '}';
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
