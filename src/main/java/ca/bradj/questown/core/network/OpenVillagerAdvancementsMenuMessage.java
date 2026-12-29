package ca.bradj.questown.core.network;

import ca.bradj.questown.gui.ClientAccess;
import ca.bradj.questown.jobs.JobID;
import net.minecraft.core.BlockPos;
import ca.bradj.questown.loader.Channel;
import net.minecraft.network.FriendlyByteBuf;

import java.util.Collection;
import java.util.Objects;
import java.util.UUID;

public final class OpenVillagerAdvancementsMenuMessage {
    private final BlockPos flagPos;
    private final UUID villagerUUID;
    private final Collection<JobID> unlockedJobs;
    private final Collection<JobID> unlockableJobs;
    private final Collection<JobID> stockedLockedJobs;
    private final Collection<JobID> unknownJobs;
    private final JobID currentJob;
    private final boolean showBlockOfProgressTab;
    private final boolean showInventoryTab;

    public OpenVillagerAdvancementsMenuMessage(
            BlockPos flagPos,
            UUID villagerUUID,
            Collection<JobID> unlockedJobs,
            Collection<JobID> unlockableJobs,
            Collection<JobID> stockedLockedJobs,
            Collection<JobID> unknownJobs,
            JobID currentJob,
            boolean showBlockOfProgressTab,
            boolean showInventoryTab
    ) {
        this.flagPos = flagPos;
        this.villagerUUID = villagerUUID;
        this.unlockedJobs = unlockedJobs;
        this.unlockableJobs = unlockableJobs;
        this.stockedLockedJobs = stockedLockedJobs;
        this.unknownJobs = unknownJobs;
        this.currentJob = currentJob;
        this.showBlockOfProgressTab = showBlockOfProgressTab;
        this.showInventoryTab = showInventoryTab;
    }

    public static void encode(
            OpenVillagerAdvancementsMenuMessage msg,
            FriendlyByteBuf buffer
    ) {
        buffer.writeInt(msg.flagPos.getX());
        buffer.writeInt(msg.flagPos.getY());
        buffer.writeInt(msg.flagPos.getZ());
        buffer.writeUUID(msg.villagerUUID);
        buffer.writeCollection(msg.unlockedJobs, NetworkCompat::toNetwork);
        buffer.writeCollection(msg.unlockableJobs, NetworkCompat::toNetwork);
        buffer.writeCollection(msg.stockedLockedJobs, NetworkCompat::toNetwork);
        buffer.writeCollection(msg.unknownJobs, NetworkCompat::toNetwork);
        NetworkCompat.toNetwork(buffer, msg.currentJob());
        buffer.writeBoolean(msg.showBlockOfProgressTab);
        buffer.writeBoolean(msg.showInventoryTab);
    }

    public static OpenVillagerAdvancementsMenuMessage decode(FriendlyByteBuf buffer) {
        return new OpenVillagerAdvancementsMenuMessage(
                new BlockPos(buffer.readInt(), buffer.readInt(), buffer.readInt()),
                buffer.readUUID(),
                buffer.readList(NetworkCompat::fromNetworkJobID),
                buffer.readList(NetworkCompat::fromNetworkJobID),
                buffer.readList(NetworkCompat::fromNetworkJobID),
                buffer.readList(NetworkCompat::fromNetworkJobID),
                NetworkCompat.fromNetworkJobID(buffer),
                buffer.readBoolean(),
                buffer.readBoolean()
        );
    }

    public void handle(
            Channel.Context ctx
    ) {
        ToClientMessage.handle(
                ctx,
                () -> ClientAccess.openVillagerAdvancements(
                        flagPos,
                        villagerUUID,
                        unlockedJobs,
                        unlockableJobs,
                        stockedLockedJobs,
                        unknownJobs,
                        currentJob,
                        showBlockOfProgressTab,
                        showInventoryTab
                )
        );
    }

    public BlockPos flagPos() {
        return flagPos;
    }

    public UUID villagerUUID() {
        return villagerUUID;
    }

    public JobID currentJob() {
        return currentJob;
    }

    public boolean showInventoryTab() {
        return showInventoryTab;
    }

    @Override
    public boolean equals(Object obj) {
        if (obj == this) return true;
        if (obj == null || obj.getClass() != this.getClass()) return false;
        var that = (OpenVillagerAdvancementsMenuMessage) obj;
        return Objects.equals(this.flagPos, that.flagPos) && Objects.equals(
                this.villagerUUID,
                that.villagerUUID
        ) && Objects.equals(
                this.unlockedJobs,
                that.unlockedJobs
        ) && Objects.equals(this.currentJob, that.currentJob);
    }

    @Override
    public int hashCode() {
        return Objects.hash(flagPos, villagerUUID, unlockedJobs, currentJob);
    }

    @Override
    public String toString() {
        return "OpenVillagerAdvancementsMenuMessage[" + "flagPos=" + flagPos + ", " + "villagerUUID=" + villagerUUID + ", " + "unlockedJobs=" + unlockedJobs + ", " + "currentJob=" + currentJob + ']';
    }

}
