package ca.bradj.questown.town.entity;

import ca.bradj.questown.QT;
import ca.bradj.questown.core.VillagerUUID;
import ca.bradj.questown.core.advancements.RoomTrigger;
import ca.bradj.questown.core.init.AdvancementsInit;
import ca.bradj.questown.gui.FlagMenus;
import ca.bradj.questown.gui.QuestCompletion;
import ca.bradj.questown.gui.QuestScreenSummary;
import ca.bradj.questown.gui.TownQuestsContainer;
import ca.bradj.questown.gui.TownRemoveQuestsContainer;
import ca.bradj.questown.gui.UIQuest;
import ca.bradj.questown.gui.VillagerListBehaviour;
import ca.bradj.questown.jobs.JobID;
import ca.bradj.questown.integration.minecraft.MCTownItem;
import ca.bradj.questown.mc.Compat;
import ca.bradj.questown.town.UnsafeTown;
import ca.bradj.questown.town.interfaces.QuestsHolder;
import ca.bradj.questown.town.interfaces.TownInterface;
import ca.bradj.questown.town.quests.LootDeliveries;
import ca.bradj.questown.town.quests.MCQuest;
import ca.bradj.questown.town.quests.MCQuestBatch;
import ca.bradj.questown.town.quests.MCReward;
import ca.bradj.questown.town.quests.QuestOrdinals;
import ca.bradj.questown.town.rewards.AddBatchOfQuestsForVisitorReward;
import ca.bradj.questown.town.rewards.AddRandomUpgradeQuest;
import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableSet;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.*;

public class TownQuestsHandle implements QuestsHolder {

    private UnsafeTown town = new UnsafeTown(TownQuestsHandle.class);

    public void initialize(TownFlagBlockEntity t) {
        this.town.initialize(t);
    }

    /**
     * Only safe to call after initialize
     * @deprecated Use this.town directly.
     */
    private @NotNull TownFlagBlockEntity unsafeGetTown() {
        return town.getUnsafe();
    }

    @Override
    public void requestRemovalOfQuestAtIndex(
            UUID batchID,
            ServerPlayer sender,
            boolean promptUser
    ) {
        // Only procedural batches can be discarded; refuse others from a stale client.
        boolean discardable = unsafeGetTown().quests.questBatches.getAllBatches().stream()
                .filter(v -> batchID.equals(v.getBatchUUID()))
                .anyMatch(v -> v.getAll().stream().anyMatch(MCQuest::isDiscardable));
        if (!discardable) {
            QT.QUESTS_LOGGER.warn("Refusing to remove quest batch {}: it is not discardable", batchID);
            return;
        }
        if (promptUser) {
            Optional<MCQuestBatch> first = unsafeGetTown().quests.questBatches.getAllBatches()
                                                                              .stream()
                                                                              .filter(v -> batchID.equals(v.getBatchUUID()))
                                                                              .findFirst();
            if (first.isEmpty()) {
                QT.QUESTS_LOGGER.error("Received request to remove non-existent batch. Doing nothing. [{}]", batchID);
                return;
            }
            showConfirmUI(sender, first.get());
        } else {
            doRemove(batchID, sender);
        }
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    @Override
    public void showQuestsUI(ServerPlayer player) {
        @NotNull TownFlagBlockEntity t = unsafeGetTown();
        t.playerInteracted(player);
        ImmutableList<HashMap.SimpleEntry<MCQuest, MCReward>> aQ = unsafeGetTown().getAllQuestsWithRewards();
        @SuppressWarnings("DataFlowIssue") List<UIQuest> quests = UIQuest.fromLevel(
                t.getServerLevel(),
                aQ,
                t.quests.openQuestProgress(),
                t.lockedSkillQuestLevels()
        );

        QuestScreenSummary summary = new QuestScreenSummary(
                QuestCompletion.allComplete(quests.stream().map(q -> q.status).toList()),
                t.hasPendingMorningReward()
        );

        Collection entities = t.getVillagerHandle().entities();
        Compat.openScreen(
                player, new MenuProvider() {
                    @Override
                    public @NotNull Component getDisplayName() {
                        return Compat.literal("");
                    }

                    @Override
                    public @NotNull AbstractContainerMenu createMenu(
                            int windowId,
                            @NotNull Inventory inv,
                            @NotNull Player p
                    ) {
                        return new TownQuestsContainer(
                                windowId,
                                quests,
                                t.getInfo(),
                                summary,
                                () -> triggerAdvancement(player, t)
                        );
                    }

                    private void triggerAdvancement(
                            ServerPlayer player,
                            @NotNull TownFlagBlockEntity t
                    ) {
                        if (t.getVillagerHandle().entities().isEmpty()
                                || !t.hasNotificationsOn(player)) {
                            return;
                        }
                        AdvancementsInit.ROOM_TRIGGER.trigger(
                                player, RoomTrigger.Triggers.FirstOpenFlagMenu
                        );
                    }
                }, data ->
                        FlagMenus.writeAndLink(data, quests, t.getInfo(), player, entities, t.depositedBopRootJobs(),
                                () -> t.hasVillagerArrivingInMorning(), summary,
                                t.getVillagerHandle().displayNamesForAll(),
                                t.pastOnboarding(),
                                t.hasNotificationsOn(player),
                                VillagerListBehaviour.DEFAULT)
        );
    }

    @Override
    public List<AbstractMap.SimpleEntry<MCQuest, MCReward>> getQuestsWithRewardsForVillager(UUID uuid) {
        return unsafeGetTown().quests.getAllForVillagerWithRewards(uuid);
    }

    @Override
    public ImmutableSet<VillagerUUID> getVillagersWithQuests() {
        return TownQuests.getVillagers(unsafeGetTown().quests);
    }

    @Override
    public Collection<MCQuest> getQuestsForVillager(UUID uuid) {
        return unsafeGetTown().quests.getAllForVillager(VillagerUUID.from(uuid));
    }

    @Override
    public void addBatchOfQuestsForVisitor(@Nullable VillagerUUID visitorUUID) {
        TownFlagBlockEntity t = unsafeGetTown();
        TownQuests.addBatchForVisitor(t, t.quests, visitorUUID);
        t.setChanged();
    }

    @Override
    public void addEmptyRoomBatch() {
        TownFlagBlockEntity t = unsafeGetTown();
        t.quests.addEmptyRoomBatch();
        t.setChanged();
    }

    @Override
    public void provisionBedsOnArrival() {
        TownFlagBlockEntity t = unsafeGetTown();
        t.quests.provisionBedsOnArrival(t);
        t.setChanged();
    }

    @Override
    public void addBasicsBatch() {
        TownFlagBlockEntity t = unsafeGetTown();
        t.quests.addBasicsBatch();
        t.setChanged();
    }

    @Override
    public void addFirstWorkRequestBatch() {
        TownFlagBlockEntity t = unsafeGetTown();
        t.quests.addFirstWorkRequestBatch();
        t.setChanged();
    }

    @Override
    public void addRandomUpgradeQuestForVisitor(VillagerUUID visitorUUID, Set<ResourceLocation> declinedFrom) {
        TownFlagBlockEntity t = unsafeGetTown();
        TownQuests.addUpgradeQuest(t, t.quests, visitorUUID, declinedFrom);
        t.setChanged();
    }

    @Override
    public void addItemQuest(
            ResourceLocation itemId,
            int count
    ) {
        TownFlagBlockEntity t = unsafeGetTown();
        TownQuests.addItemQuest(t, t.quests, itemId, count);
    }

    @Override
    public void addLootQuest(
            ResourceLocation itemId,
            int count
    ) {
        TownFlagBlockEntity t = unsafeGetTown();
        TownQuests.addLootQuest(t, t.quests, itemId, count);
    }

    @Override
    public void processLootQuests(MCTownItem extracted) {
        TownFlagBlockEntity t = unsafeGetTown();
        LootDeliveries.beforeDelivery(t, extracted);
        t.quests.processLootQuests(extracted);
    }

    @Override
    public Map<ResourceLocation, Integer> openQuestProgress() {
        return unsafeGetTown().quests.openQuestProgress();
    }

    @Override
    public ImmutableSet<ResourceLocation> openItemQuestWants() {
        return unsafeGetTown().quests.openItemQuestWants();
    }

    @Override
    public Optional<JobID> overnightJobOverride() {
        if (town.getUnsafe().quests.isWaitingForHunterGathererTutorial()) {
            return Optional.of(new JobID("hunter", "sword"));
        }
        return Optional.empty();
    }

    @Override
    public Collection<MCQuestBatch> getAllBatchesForVillager(UUID uuid) {
        @NotNull TownFlagBlockEntity t = unsafeGetTown();
        return t.quests.getBatches().stream().filter(
                v -> uuid.equals(v.getOwner())
        ).toList();
    }

    private void showConfirmUI(
            ServerPlayer sp,
            MCQuestBatch batch
    ) {
        final TownInterface t = unsafeGetTown();
        Map<MCQuest, Integer> ordinals = QuestOrdinals.of(getAllQuestsWithRewards().stream()
                                                              .map(AbstractMap.SimpleEntry::getKey).toList());
        List<UIQuest> quests = UIQuest.fromLevel(sp.getLevel(), batch, ordinals);
        Compat.openScreen(
                sp, new MenuProvider() {
                    @Override
                    public @NotNull Component getDisplayName() {
                        return Compat.literal("");
                    }

                    @Override
                    public @NotNull AbstractContainerMenu createMenu(
                            int windowId,
                            @NotNull Inventory inv,
                            @NotNull Player p
                    ) {
                        return new TownRemoveQuestsContainer(
                                windowId,
                                quests,
                                t.getTownFlagBasePos(),
                                batch.getBatchUUID(),
                                ((TownFlagBlockEntity) t).getVillagerHandle().displayNamesForAll()
                        );
                    }
                }, data ->
                        TownRemoveQuestsContainer.write(
                                data, quests, t.getTownFlagBasePos(), batch.getBatchUUID(),
                                ((TownFlagBlockEntity) t).getVillagerHandle().displayNamesForAll()
                        )
        );
    }

    private void doRemove(
            UUID batchID,
            ServerPlayer sender
    ) {
        if (!removeBatch(batchID)) {
            return;
        }
        if (!unsafeGetTown().getAllQuests().isEmpty()) {
            showQuestsUI(sender);
            return;
        }
        sender.closeContainer();
    }

    @Override
    public boolean removeBatch(UUID batchID) {
        @NotNull TownFlagBlockEntity t = unsafeGetTown();
        for (MCQuestBatch b : t.quests.getBatches()) {
            if (!batchID.equals(b.getBatchUUID())) {
                continue;
            }
            if (!t.quests.questBatches.decline(b)) {
                return false;
            }
            t.quests.playerDiscardedLastBatch = true;
            QT.QUESTS_LOGGER.debug("Quest batch removed: {}", b);
            addReplacementQuestBatch(t, b);
            t.setChanged();
            t.messages.batchRemoved();
            return true;
        }
        return false;
    }

    private void addReplacementQuestBatch(
            @NotNull TownFlagBlockEntity t,
            MCQuestBatch b
    ) {
        if (Compat.getRandomBool(t.getServerLevel())) {
            t.addMorningReward(new AddBatchOfQuestsForVisitorReward(t, null));
            return;
        }

        // The replacement must not repost what was just declined.
        ImmutableSet<ResourceLocation> declinedFrom = b.getAll().stream()
                .map(MCQuest::fromRecipeID)
                .flatMap(Optional::stream)
                .collect(ImmutableSet.toImmutableSet());
        if (b.getOwner() != null) {
            t.addMorningReward(new AddRandomUpgradeQuest(t, b.getOwner(), declinedFrom));
            return;
        }

        QT.QUESTS_LOGGER.error("Quest batch owner was null, assigning next batch to someone else.");
        UUID owner = t.getRandomVillager();
        if (owner != null) {
            t.addMorningReward(new AddRandomUpgradeQuest(t, VillagerUUID.from(owner), declinedFrom));
            return;
        }

        QT.QUESTS_LOGGER.error("No villagers to assign next upgrade quest batch to, falling back to randdom");
        t.addMorningReward(new AddBatchOfQuestsForVisitorReward(t, null));
    }

    @Override
    public ImmutableList<AbstractMap.SimpleEntry<MCQuest, MCReward>> getAllQuestsWithRewards() {
        return unsafeGetTown().getAllQuestsWithRewards();
    }


}
