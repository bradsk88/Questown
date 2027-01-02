package ca.bradj.questown.town;

import ca.bradj.questown.QT;
import ca.bradj.questown.core.UtilClean;
import ca.bradj.questown.core.advancements.RoomTrigger;
import ca.bradj.questown.core.advancements.TutorialTrigger;
import ca.bradj.questown.core.advancements.VisitorTrigger;
import ca.bradj.questown.core.init.AdvancementsInit;
import ca.bradj.questown.core.network.EconomicsUpdate;
import ca.bradj.questown.core.network.OpenFlagMenuMessage;
import ca.bradj.questown.core.network.QuestownNetwork;
import ca.bradj.questown.gui.*;
import ca.bradj.questown.mc.Compat;
import ca.bradj.questown.mobs.visitor.VisitorMobEntity;
import ca.bradj.questown.town.entity.TownFlagBlockEntity;
import java.util.function.Supplier;
import ca.bradj.questown.town.interfaces.TownInterface;
import ca.bradj.questown.town.quests.MCQuest;
import ca.bradj.questown.town.quests.MCReward;
import ca.bradj.questown.town.quests.Quest;
import ca.bradj.roomrecipes.recipes.RecipesInit;
import ca.bradj.roomrecipes.recipes.RoomRecipe;
import ca.bradj.questown.mc.RecipeRef;
import ca.bradj.questown.mc.Util;
import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import org.apache.commons.lang3.function.TriFunction;
import org.jetbrains.annotations.NotNull;

import java.util.AbstractMap;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class TownFlagMenus {


    public void showUI(
            ServerPlayer sender,
            String type,
            FlagTabsEmbedding.FlagInfo inputFlagInfo,
            int blocksOfProgress
    ) {
        showUI(
                sender, type, inputFlagInfo, blocksOfProgress,
                VillagerListBehaviour.DEFAULT
        );
    }

    public void showUI(
            ServerPlayer sender,
            String type,
            FlagTabsEmbedding.FlagInfo inputFlagInfo,
            int blocksOfProgress,
            VillagerListBehaviour listBehaviour
    ) {
        BlockPos flagPos = inputFlagInfo.flagPos();
        TownFlagBlockEntity flagEntity = (TownFlagBlockEntity) sender.serverLevel().getBlockEntity(flagPos);
        TownInterface flag = flagEntity;
        flagEntity.playerInteracted(sender);
        if (OpenFlagMenuMessage.VILLAGERS.equals(type)) {
            // Clear the villagers tab's red dot before building the screen's data.
            flagEntity.markVillagersTabSeen();
        }
        if (OpenFlagMenuMessage.QUESTS.equals(type)) {
            flagEntity.markQuestsSeen();
        }
        FlagTabsEmbedding.FlagInfo realFlagInfo = flagEntity.getInfo();

        @SuppressWarnings("DataFlowIssue")
        ImmutableList<AbstractMap.SimpleEntry<MCQuest, MCReward>> quests = flag.getQuestHandle()
                                                                               .getAllQuestsWithRewards();
        List<UIQuest> uiQuests = UIQuest.fromLevel(
                sender.serverLevel(),
                quests,
                flagEntity.getQuestHandle().openQuestProgress(),
                flagEntity.lockedSkillQuestLevels()
        );

        QuestScreenSummary summary = new QuestScreenSummary(
                QuestCompletion.allComplete(uiQuests.stream().map(q -> q.status).toList()),
                flagEntity.hasPendingMorningReward()
        );

        @SuppressWarnings("rawtypes") Collection entities = flag.getVillagerHandle().entities();

        @SuppressWarnings("unchecked") ImmutableMap<String, Runnable> showers = ImmutableMap.of(
                OpenFlagMenuMessage.GIFT,
                () -> openMenu(
                        sender, (windowId, inv, p) -> new FlagGiftMenu(
                                windowId, realFlagInfo
                        ), uiQuests, realFlagInfo, entities,
                        flagEntity.depositedBopRootJobs(),
                        flagEntity::hasVillagerArrivingInMorning,
                        summary, listBehaviour
                ),
                OpenFlagMenuMessage.QUESTS,
                () -> {
                    triggerAdvancementForAnyFarms(
                            flagEntity, sender, UtilClean.keys(quests)
                    );
                    openMenu(
                            sender, (windowId, inv, p) -> new TownQuestsContainer(
                                    windowId, uiQuests, realFlagInfo, summary,
                                    () -> triggerAdvancement(flagEntity, sender)
                            ), uiQuests, realFlagInfo, entities, flagEntity.depositedBopRootJobs(),
                            flagEntity::hasVillagerArrivingInMorning,
                            summary, listBehaviour
                    );
                },
                OpenFlagMenuMessage.VILLAGERS,
                () -> openMenu(
                        sender, (windowId, inv, p) -> new MultiStatusMenu(
                                windowId, realFlagInfo, () -> {
                                    // The flag opens on this overview before anyone has arrived; the
                                    // first-flag-menu advancement waits for a villager.
                                    if (!entities.isEmpty()) {
                                        triggerAdvancement(flagEntity, sender);
                                    }
                                },
                                () -> FlagMenus.resendStatuses(
                                        sender, entities,
                                        flagEntity::hasVillagerArrivingInMorning
                                ),
                                listBehaviour
                        ), uiQuests, realFlagInfo, entities, flagEntity.depositedBopRootJobs(),
                        flagEntity::hasVillagerArrivingInMorning,
                        summary, listBehaviour
                ),
                OpenFlagMenuMessage.ECONOMICS,
                () -> {
                    if (UnmetNeedsAwareness.shouldGrant(flagEntity.getEconomicsHandle().getAggregatedItems(null))) {
                        AdvancementsInit.VISITOR_TRIGGER.trigger(sender, VisitorTrigger.Triggers.FirstUnmetNeeds);
                    }
                    EconomicsUpdate economics = new EconomicsUpdate(
                            flag.getEconomicsHandle().getAllTimeItems(),
                            flag.getEconomicsHandle().getPastDayItems(
                                    Util.getTick(sender.serverLevel())
                            ),
                            TownNeededForQuest.keys(flagEntity, entities)
                    );
                    QuestownNetwork.sendToPlayer(sender, economics);
                    openMenu(
                            sender, (windowId, inv, p) -> new TownEconomicsMenu(
                                    windowId, realFlagInfo
                            ), uiQuests, realFlagInfo, entities, flagEntity.depositedBopRootJobs(),
                            flagEntity::hasVillagerArrivingInMorning,
                            summary, listBehaviour
                    );
                },
                OpenFlagMenuMessage.BOP,
                () -> {
                    openMenu(
                            sender, (windowId, inv, p) -> new TownBlockofProgressMenu(
                                    windowId, realFlagInfo, flagEntity.depositedBopRootJobs()
                            ), uiQuests, realFlagInfo, entities, flagEntity.depositedBopRootJobs(),
                            flagEntity::hasVillagerArrivingInMorning,
                            summary, listBehaviour
                    );
                    triggerBopViewAdvancement(flagEntity, sender);
                },
                OpenFlagMenuMessage.CRAFTING,
                () -> openMenu(
                        sender, (windowId, inv, p) -> new FlagCraftingMenu(
                                windowId, realFlagInfo
                        ), uiQuests, realFlagInfo, entities, flagEntity.depositedBopRootJobs(),
                        flagEntity::hasVillagerArrivingInMorning,
                        summary, listBehaviour
                ),
                OpenFlagMenuMessage.SETTINGS,
                () -> openMenu(
                        sender, (windowId, inv, p) -> new FlagSettingsMenu(
                                windowId, realFlagInfo
                        ), uiQuests, realFlagInfo, entities, flagEntity.depositedBopRootJobs(),
                        flagEntity::hasVillagerArrivingInMorning,
                        summary, listBehaviour
                )
        );

        Runnable runnable = showers.get(type);
        if (runnable == null) {
            // The type comes from the client: reject an unknown one.
            QT.GUI_LOGGER.error("Unexpected menu type: \"{}\"", type);
            return;
        }
        QT.GUI_LOGGER.info("Opening flag menu: {}", type);
        runnable.run();
    }


    private void triggerAdvancementForAnyFarms(
            TownFlagBlockEntity flag,
            ServerPlayer p,
            Collection<? extends Quest<ResourceLocation, ?>> q
    ) {
        if (!flag.hasNotificationsOn(p)) {
            return;
        }
        for (Quest<ResourceLocation, ?> mcQuest : q) {
            ResourceLocation wanted = mcQuest.getWantedId();
            RecipeRef.RecipePair<RoomRecipe> pair = wanted == null
                    ? null
                    : RecipeRef.findById(p.level().getRecipeManager(), RecipesInit.ROOM, wanted);
            if (pair == null || !pair.value().isFarmRecipe()) {
                continue;
            }
            AdvancementsInit.VISITOR_TRIGGER.trigger(p, VisitorTrigger.Triggers.FirstFarmQuest);
            return;
        }
    }

    private void triggerAdvancement(
            TownFlagBlockEntity flag,
            ServerPlayer opener
    ) {
        if (flag.hasNotificationsOn(opener)) {
            AdvancementsInit.ROOM_TRIGGER.trigger(
                    opener, RoomTrigger.Triggers.FirstOpenFlagMenu
            );
        }
    }

    private static void triggerBopViewAdvancement(
            TownFlagBlockEntity flag,
            ServerPlayer viewer
    ) {
        if (flag.hasNotificationsOn(viewer)) {
            AdvancementsInit.TUTORIAL_TRIGGER.trigger(
                    viewer, TutorialTrigger.Triggers.FirstBopView
            );
        }
    }

    private static void openMenu(
            ServerPlayer sender,
            TriFunction<Integer, Inventory, Player, AbstractContainerMenu> shower,
            List<UIQuest> quests,
            FlagTabsEmbedding.FlagInfo flagPos,
            Iterable<? extends VisitorMobEntity> entities,
            com.google.common.collect.ImmutableList<String> bopRootJobs,
            Supplier<Boolean> morningSpawnPending,
            QuestScreenSummary summary,
            VillagerListBehaviour listBehaviour
    ) {
        Compat.openScreen(
                sender, new MenuProvider() {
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
                        return shower.apply(windowId, inv, p);
                    }
                }, data -> {
                    Map<UUID, String> displayNames = Map.of();
                    boolean pastOnboarding = false;
                    boolean notificationsOn = true;
                    ImmutableList<ItemStack> giftContents = ImmutableList.of();
                    if (sender.serverLevel().getBlockEntity(flagPos.flagPos())
                            instanceof TownFlagBlockEntity flag) {
                        displayNames = flag.getVillagerHandle().displayNamesForAll();
                        pastOnboarding = flag.pastOnboarding();
                        notificationsOn = flag.hasNotificationsOn(sender);
                        giftContents = flag.rollGiftTabContents();
                    }
                    FlagMenus.writeAndLink(
                            data, quests, flagPos, sender, entities, bopRootJobs, morningSpawnPending,
                            summary, displayNames, pastOnboarding,
                            notificationsOn,
                            listBehaviour,
                            giftContents
                    );
                }
        );
    }

}
