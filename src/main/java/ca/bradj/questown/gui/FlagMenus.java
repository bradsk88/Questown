package ca.bradj.questown.gui;

import ca.bradj.questown.QT;
import ca.bradj.questown.core.network.QuestownNetwork;
import ca.bradj.questown.gui.town.status.MultiStatusScreen;
import ca.bradj.questown.gui.town.status.MultiStatusScreenSyncMessage;
import ca.bradj.questown.jobs.IStatus;
import ca.bradj.questown.jobs.LeaverReturn;
import ca.bradj.questown.jobs.ServerJobsRegistry;
import ca.bradj.questown.jobs.StatusListener;
import ca.bradj.questown.mobs.visitor.VisitorMobEntity;
import com.google.common.collect.ImmutableList;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;

import ca.bradj.questown.jobs.JobID;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.world.item.crafting.Ingredient;
import ca.bradj.questown.town.quests.Quest;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Supplier;

public class FlagMenus {
    TownQuestsContainer questsMenu;
    MultiStatusMenu villagersMenu;
    TownEconomicsMenu econMenu;
    TownBlockofProgressMenu bopMenu;
    FlagCraftingMenu craftingMenu;
    FlagSettingsMenu settingsMenu;
    FlagGiftMenu giftMenu;

    public FlagMenus() {
    }

    public static FlagMenus fromNetwork(
            int windowId,
            Player player,
            FriendlyByteBuf buf
    ) {
        try {
            // Buffer reads - order must match write()
            Collection<UIQuest> quests = VillagerQuestsContainer.readQuests(buf);
            BlockPos flagPos = VillagerQuestsContainer.readFlagPos(buf);
            QuestScreenSummary summary = new QuestScreenSummary(buf.readBoolean(), buf.readBoolean());
            Map<UUID, String> villagerDisplayNames = AbstractQuestsContainer.readVillagerNames(buf);
            TownBlockofProgressMenu.ReadResult bopResult = TownBlockofProgressMenu.readWithFlagInfo(buf);
            FlagTabsEmbedding.FlagInfo flagInfo = bopResult.flagInfo();
            boolean pastOnboarding = buf.readBoolean();
            FlagNotificationSettings notifications =
                    FlagNotificationSettings.read(buf);
            VillagerListBehaviour listBehaviour =
                    VillagerListBehaviour.read(buf);
            ImmutableList<ItemStack> giftContents = ImmutableList.copyOf(
                    buf.readList(ca.bradj.questown.mc.Compat::readItem)
            );

            FlagMenus menus = new FlagMenus();
            // Never provide these initializers with the entity, itself. Instead, pass the entity's UUID.
            // It tends to cause client-side-only bugs that don't show up in the dev environment.
            menus.initQuestsMenuClientSide(windowId, quests, flagInfo, summary, villagerDisplayNames);
            menus.initMultiVillagerStatusMenuClientSide(
                    windowId, flagInfo, listBehaviour
            );
            menus.initEconClientSide(windowId, flagInfo);
            menus.initBlocksOfProgress(windowId, flagInfo, bopResult.bopRootJobs());
            menus.initCrafting(windowId, flagInfo, quests.stream().map(UIQuest::getWantedId).filter(java.util.Objects::nonNull).toList(),
                    postedRoomIngredients(quests),
                    bopResult.bopRootJobs().size(), pastOnboarding);
            menus.settingsMenu =
                    new FlagSettingsMenu(windowId, flagInfo, notifications);
            menus.giftMenu =
                    new FlagGiftMenu(windowId, flagInfo, giftContents);
            return menus;
        } catch (Exception e) {
            QT.GUI_LOGGER.error("Failed to open town quests container: {}", e.getMessage());
            throw e;
        }
    }

    public static void writeAndLink(
            FriendlyByteBuf buf,
            List<UIQuest> quests,
            FlagTabsEmbedding.FlagInfo flagInfo,
            ServerPlayer player,
            Iterable<? extends VisitorMobEntity> es,
            ImmutableList<String> bopRootJobs,
            Supplier<Boolean> morningSpawnPending,
            QuestScreenSummary summary,
            Map<UUID, String> villagerDisplayNames,
            boolean pastOnboarding,
            boolean notificationsOn,
            VillagerListBehaviour listBehaviour,
            List<ItemStack> giftContents
    ) {
        TownQuestsContainer.write(buf, quests, flagInfo.flagPos(), summary, villagerDisplayNames);
        MultiStatusScreenSyncMessage msg = new MultiStatusScreenSyncMessage(makeSyncData(es, morningSpawnPending.get()));
        QuestownNetwork.sendToPlayer(player, msg);
        for (VisitorMobEntity e : es) {
            e.addStatusListener(new StatusListener() {
                @Override
                public Runnable jobChanged(Function<StatusListener, Runnable> listenToNewJob) {
                    return listenToNewJob.apply(this);
                }

                @Override
                public void statusChanged(IStatus<?> newStatus) {
                    MultiStatusScreen.SyncedData data1 = makeSyncData(es, morningSpawnPending.get());
                    QuestownNetwork.sendToPlayer(player,
                            new MultiStatusScreenSyncMessage(data1)
                    );
                }
            });
        }
        TownBlockofProgressMenu.write(buf, flagInfo, bopRootJobs);
        buf.writeBoolean(pastOnboarding);
        FlagNotificationSettings.forViewer(notificationsOn).write(buf);
        listBehaviour.write(buf);
        buf.writeCollection(giftContents, ca.bradj.questown.mc.Compat::writeItem);
    }

    /** Re-sends the villagers tab's statuses. The open menu does this about once a second, since work progress moves without a status change. */
    public static void resendStatuses(
            ServerPlayer player,
            Iterable<? extends VisitorMobEntity> es,
            Supplier<Boolean> morningSpawnPending
    ) {
        QuestownNetwork.sendToPlayer(player, new MultiStatusScreenSyncMessage(makeSyncData(es, morningSpawnPending.get())));
    }

    private static MultiStatusScreen.@NotNull SyncedData makeSyncData(
            Iterable<? extends VisitorMobEntity> es,
            boolean morningSpawnPending
    ) {
        HashMap<UUID, StatusPacket> b = new HashMap<>();
        HashMap<UUID, ImmutableList<Item>> b2 = new HashMap<>();
        HashSet<UUID> pending = new HashSet<>();
        HashMap<UUID, JobID> afterTrip = new HashMap<>();
        for (VisitorMobEntity v : es) {
            if (v.getTown() != null && v.getTown().getVillagerHandle().isJobChangePending(v.getVUID())) {
                pending.add(v.getUUID());
            }
            JobID becomes = v.getTown() == null ? null : v.getTown().getVillagerHandle().getSwitchAfterTrip(v.getVUID());
            if (becomes != null) {
                afterTrip.put(v.getUUID(), becomes);
            }
            if (b.containsKey(v.getUUID()) || b2.containsKey(v.getUUID())) {
                QT.FLAG_LOGGER.error("Villager {} detected twice. This is probably a bug!", v.getUUID());
            }
            IStatus<?> vStatus = v.getStatusForServer();
            StatusPacket value = createStatusPacket(v, vStatus);
            b.put(v.getUUID(), value);
            List<Item> list = v.getJobJournalSnapshot()
                               .items()
                               .stream()
                               .map(z -> z.get().get())
                               .toList();
            b2.put(v.getUUID(), ImmutableList.copyOf(list));
        }
        return new MultiStatusScreen.SyncedData(b, b2, morningSpawnPending, pending, afterTrip);
    }

    private static @NotNull StatusPacket createStatusPacket(
            VisitorMobEntity v,
            IStatus<?> vStatus
    ) {
        ResourceLocation tex = ServerJobsRegistry.getTexture(v.getJobId(), vStatus);
        ImmutableList<Component> texts = ServerJobsRegistry.getStatusText(v.getJobId(), vStatus, v);
        LeaverReturn leaverReturn = v.getLeaverReturn();
        StatusPacket value = new StatusPacket(
                v.getJobId(),
                texts,
                tex,
                leaverReturn == null ? 0L : leaverReturn.returnTick(),
                leaverReturn == null ? 0 : leaverReturn.totalTicks(),
                v.getWorkProgress()
        );
        return value;
    }

    public void initQuestsMenuClientSide(
            int windowId,
            Collection<UIQuest> quests,
            FlagTabsEmbedding.FlagInfo flag,
            QuestScreenSummary summary,
            Map<UUID, String> villagerDisplayNames
    ) {
        questsMenu = new TownQuestsContainer(
                windowId, quests, flag, summary, () -> {}, villagerDisplayNames
        );
    }

    public void initMultiVillagerStatusMenuClientSide(
            int windowId,
            FlagTabsEmbedding.FlagInfo flag,
            VillagerListBehaviour listBehaviour
    ) {
        villagersMenu = new MultiStatusMenu(
                windowId, flag, () -> {
        }, null, listBehaviour
        );
    }

    private void initEconClientSide(
            int windowId,
            FlagTabsEmbedding.FlagInfo flag
    ) {
        econMenu = new TownEconomicsMenu(windowId, flag);
    }

    private void initBlocksOfProgress(
            int windowId,
            FlagTabsEmbedding.FlagInfo flagPos,
            ImmutableList<String> bopRootJobs
    ) {
        bopMenu = new TownBlockofProgressMenu(windowId, flagPos, bopRootJobs);
    }

    private static Map<ResourceLocation, Collection<Ingredient>>
    postedRoomIngredients(Collection<UIQuest> quests) {
        Map<ResourceLocation, Collection<Ingredient>> rooms =
                new LinkedHashMap<>();
        for (UIQuest q : quests) {
            if (isPostedRoom(q)) {
                rooms.putIfAbsent(q.getWantedId(), q.getIngredients());
            }
        }
        return rooms;
    }

    private static boolean isPostedRoom(UIQuest q) {
        return q.getType() == Quest.QuestType.ROOM && q.getWantedId() != null;
    }

    private void initCrafting(
            int windowId,
            FlagTabsEmbedding.FlagInfo flagInfo,
            Collection<ResourceLocation> postedQuests,
            Map<ResourceLocation, ? extends Collection<Ingredient>> postedRooms,
            int flagBops,
            boolean pastOnboarding
    ) {
        craftingMenu = new FlagCraftingMenu(
                windowId, flagInfo, postedQuests, postedRooms, flagBops,
                pastOnboarding
        );
    }
}
