package ca.bradj.questown.town.interfaces;

import ca.bradj.questown.QT;
import ca.bradj.questown.core.VillagerUUID;
import ca.bradj.questown.integration.minecraft.MCContainer;
import ca.bradj.questown.integration.minecraft.MCHeldItem;
import ca.bradj.questown.integration.minecraft.MCTownItem;
import ca.bradj.questown.jobs.ImmutableSnapshot;
import ca.bradj.questown.jobs.JobID;
import ca.bradj.questown.jobs.leaver.ContainerTarget;
import ca.bradj.questown.town.HealingStore;
import ca.bradj.questown.town.TownHealingHandle;
import ca.bradj.questown.town.TownPossibleWork;
import ca.bradj.questown.town.WorkHandle;
import ca.bradj.questown.town.econ.NoMCEconomics;
import ca.bradj.questown.town.quests.MCReward;
import ca.bradj.questown.town.quests.QuestBatches;
import ca.bradj.roomrecipes.serialization.MCRoom;
import com.google.common.collect.ImmutableList;
import net.minecraft.network.chat.Component;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.Optional;
import java.util.UUID;

public interface TownInterface extends QuestBatches.VillagerProvider<MCRoom> {
    TownPossibleWork getPossibleWork();

    @Nullable
    ServerLevel getServerLevel();

    /** The online players on this flag's notification list. */
    ImmutableList<ServerPlayer> notificationRecipients();

    BlockPos getTownFlagBasePos();

    void addImmediateReward(MCReward child);

    void addMorningReward(MCReward ev);

    Vec3 getVisitorJoinPos();

    /** Tells the players a villager took a lethal hit and is recovering in bed. */
    void announceVillagerHurt(Component deathMessage);

    Collection<BlockPos> getTownAnchors();

    /** The saved state a returning villager respawns with, taken once; empty for a new arrival. */
    Optional<ImmutableSnapshot<MCHeldItem, ?>> takeRespawnJournal(VillagerUUID villager);

    BlockPos getRandomWanderTarget(BlockPos avoiding);

    /**
     * @deprecated Use TownContainers static function
     */
    @Nullable
    @Deprecated(forRemoval = true)
    ContainerTarget<MCContainer, MCTownItem> findMatchingContainer(ContainerTarget.CheckFn<MCTownItem> c);

    void addRandomJobQuestForVisitor(UUID visitorUUID);

    boolean changeJobForVisitorFromBoard(
            UUID ownerUUID,
            JobID currentJob
    );

    Collection<String> getAvailableRootJobs();

    boolean hasEnoughBeds();

    int missingBeds();

    int missingBedsWithArrivals(int arrivals);

    boolean isInitialized();

    UUID getUUID();

    WorkStatusHandle<BlockPos, MCHeldItem> getWorkStatusHandle(@Nullable UUID ownerIDOrNullForGlobal);

    WorkHandle getWorkHandle();

    KnowledgeHolder<ResourceLocation, MCHeldItem, MCTownItem> getKnowledgeHandle();

    QuestsHolder getQuestHandle();

    RoomsHolder getRoomHandle();

    /** Seats for this town wherever they are, not only inside rooms. */
    ImmutableList<BlockPos> getSeatingMarkers();

    void registerSeatingMarker(BlockPos pos);

    void removeSeatingMarker(BlockPos pos);

    Optional<ResourceLocation> roomRecipeHolding(BlockPos pos);

    VillagerHolder getVillagerHandle();

    TownHealingHandle getHealHandle();

    HealingStore<BlockPos> getHealingHandle();

    NoMCEconomics getEconomicsHandle();

    int getBlocksOfProgress();

    interface DebugLogger {
        void log(String message, Object... params);
    }

    DebugLogger getDebugLogger(QT.QTLogger logger, String logId);

    interface MatchRecipe {
        boolean doesMatch(Block item);
    }
}
