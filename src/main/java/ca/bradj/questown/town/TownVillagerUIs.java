package ca.bradj.questown.town;

import net.minecraft.core.BlockPos;
import ca.bradj.questown.jobs.Works;
import ca.bradj.questown.QT;
import ca.bradj.questown.blocks.RoomBlock;
import ca.bradj.questown.core.UtilClean;
import ca.bradj.questown.core.VillagerUUID;
import ca.bradj.questown.core.network.*;
import ca.bradj.questown.gui.*;
import ca.bradj.questown.integration.minecraft.MCTownItem;
import ca.bradj.questown.jobs.*;
import ca.bradj.questown.jobs.declarative.DeclarativeJob;
import ca.bradj.questown.logic.KnownRooms;
import ca.bradj.questown.mc.Compat;
import ca.bradj.questown.mobs.visitor.VisitorMobEntity;
import ca.bradj.questown.town.econ.NoMCEconomics;
import ca.bradj.questown.town.entity.TownFlagBlockEntity;
import ca.bradj.questown.town.quests.MCQuest;
import ca.bradj.questown.town.quests.QuestOrdinals;
import ca.bradj.questown.town.interfaces.VillagerHolder;
import ca.bradj.questown.town.special.SpecialQuests;
import ca.bradj.roomrecipes.recipes.RecipesInit;
import ca.bradj.roomrecipes.recipes.RoomRecipe;
import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;
import com.google.common.collect.ImmutableSet;
import joptsimple.internal.Strings;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import org.apache.commons.lang3.function.TriFunction;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.*;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

public class TownVillagerUIs {

    /**
     * Sends the jobs that make the item, not jobs that only ask for it: jobs
     * known to make it, then the villagers' skills that produce it.
     */
    public static void showItemJobsUI(
            ServerPlayer sender,
            TownFlagBlockEntity unsafeTown,
            Collection<? extends LivingEntity> entities,
            Ingredient itemToShowJobsFor
    ) {
        ImmutableMap<JobID, ResourceLocation> jubz = ServerJobsRegistry
                .getJobsKnownToProduce(
                        unsafeTown.getTownDataForDisplay(),
                        itemToShowJobsFor
                );
        ImmutableList<JobID> shown = ItemProducers.toShow(
                jubz.keySet(),
                TownSkills.ofVillagers(unsafeTown, entities),
                job -> TownSkills.detailsList(
                        unsafeTown, job, itemToShowJobsFor
                )
        );
        QT.GUI_LOGGER.dev(
                "[item-jobs] producers of {}: known {}, shown {}",
                Arrays.toString(itemToShowJobsFor.getItems()),
                jubz.keySet(), shown
        );
        ImmutableList<UIJob> cards = itemJobCards(
                unsafeTown, entities, shown, jubz.keySet(), roomRecipes(sender)
        );
        Object msg = new ShowItemJobsMessage(
                itemToShowJobsFor, cards, unsafeTown.getTownFlagBasePos(),
                unsafeTown.getBlocksOfProgress()
        );
        QuestownNetwork.sendToPlayer(sender, msg);
    }

    /**
     * One card per job. A job known to make the item lists its known
     * results under Produces; any other lists its skill details' results.
     */
    private static ImmutableList<UIJob> itemJobCards(
            TownFlagBlockEntity unsafeTown,
            Collection<? extends LivingEntity> entities,
            ImmutableList<JobID> shown,
            Set<JobID> knownProducers,
            ImmutableMap<ResourceLocation, RoomRecipe> rMap
    ) {
        ImmutableList.Builder<UIJob> b = ImmutableList.builder();
        for (JobID job : shown) {
            ImmutableList<ItemStack> produces = knownProducers.contains(job)
                    ? TownSkills.knownResults(unsafeTown, job)
                    : TownSkills.detailsResults(unsafeTown, job);
            UIJob card = uiJob(unsafeTown, entities, job, rMap, produces);
            if (card != null) {
                b.add(card);
            }
        }
        return b.build();
    }

    private static @NotNull ImmutableList<Ingredient> getRoomIngredients(
            DeclarativeJob dj,
            ImmutableMap<ResourceLocation, RoomRecipe> rMap
    ) {
        RoomRecipe r = rMap.get(dj.location().baseRoom());
        ImmutableList<Ingredient> roomRecipe;
        @Nullable ItemStack roomBlock = RoomBlock.getRoomBlock(dj.location().baseRoom());
        if (roomBlock != null) {
            roomRecipe = ImmutableList.of(Ingredient.of(roomBlock));
        } else {
            roomRecipe = r == null ? ImmutableList.of() : ImmutableList.copyOf(r.getIngredients());
        }
        return roomRecipe;
    }

    public static void showJobsWithSameRootUI(
            ServerPlayer sender,
            @NotNull TownFlagBlockEntity unsafe,
            Collection<? extends LivingEntity> entities,
            JobID childJob
    ) {
        ImmutableMap.Builder<ResourceLocation, RoomRecipe> rMapB = ImmutableMap.builder();
        SpecialQuests.SPECIAL_QUESTS.forEach(rMapB::put);
        sender.level().getRecipeManager().getAllRecipesFor(RecipesInit.ROOM).forEach(v -> rMapB.put(v.getId(), v));
        ImmutableMap<ResourceLocation, RoomRecipe> rMap = rMapB.build();

        // Only jobs the town knows.
        ImmutableList<JobID> jubz = ServerJobsRegistry.getAllJobs()
                                                      .stream()
                                                      .filter(v -> v.sameRoot(childJob))
                                                      .filter(unsafe.getVillagerHandle()::isUnlocked)
                                                      .collect(ImmutableList.toImmutableList());
        ImmutableList.Builder<UIJob> b = ImmutableList.builder();
        for (JobID job : jubz) {
            UIJob card = uiJob(unsafe, entities, job, rMap);
            if (card != null) {
                b.add(card);
            }
        }

        Object msg = new ShowItemJobsMessage(
                Ingredient.of(ItemStack.EMPTY), b.build(),
                unsafe.getTownFlagBasePos(), unsafe.getBlocksOfProgress()
        );
        QuestownNetwork.sendToPlayer(sender, msg);
    }

    /** Sends one skill's details, and whether it is still locked, so the screen offers Unlock or Switch. */
    public static void showSkillDetailsUI(
            ServerPlayer sender,
            @NotNull TownFlagBlockEntity unsafe,
            Collection<? extends LivingEntity> entities,
            JobID job,
            UUID villager,
            boolean locked,
            int flagBops
    ) {
        UIJob card = uiJob(unsafe, entities, job, roomRecipes(sender));
        if (card == null) {
            QT.GUI_LOGGER.error("No details for skill {}", job);
            return;
        }
        QuestownNetwork.sendToPlayer(sender, new ShowSkillDetailsMessage(card, unsafe.getTownFlagBasePos(), villager, locked, flagBops));
    }

    private static ImmutableMap<ResourceLocation, RoomRecipe> roomRecipes(ServerPlayer sender) {
        ImmutableMap.Builder<ResourceLocation, RoomRecipe> rMapB = ImmutableMap.builder();
        SpecialQuests.SPECIAL_QUESTS.forEach(rMapB::put);
        sender.level().getRecipeManager().getAllRecipesFor(RecipesInit.ROOM).forEach(v -> rMapB.put(v.getId(), v));
        return rMapB.build();
    }

    private static @Nullable UIJob uiJob(
            TownFlagBlockEntity unsafe,
            Collection<? extends LivingEntity> entities,
            JobID job,
            ImmutableMap<ResourceLocation, RoomRecipe> rMap
    ) {
        return uiJob(
                unsafe, entities, job, rMap,
                TownSkills.detailsResults(unsafe, job)
        );
    }

    private static @Nullable UIJob uiJob(
            TownFlagBlockEntity unsafe,
            Collection<? extends LivingEntity> entities,
            JobID job,
            ImmutableMap<ResourceLocation, RoomRecipe> rMap,
            ImmutableList<ItemStack> produces
    ) {
        Job<?, ?, ?> j = ServerJobsRegistry.getUninitializedJob(job, VillagerUUID.random()).getJob();
        if (!(j instanceof DeclarativeJob dj)) {
            return null;
        }
        return new UIJob(
                j.getId(),
                faces(unsafe, entities, job),
                ImmutableList.copyOf(dj.initialIngredients.values()),
                ImmutableList.copyOf(dj.initialTools.values()),
                dj.location().baseRoom(),
                getRoomIngredients(dj, rMap),
                produces,
                bonusKey(job)
        );
    }

    private static @Nullable String bonusKey(JobID job) {
        if (!Works.isInitialized() || !Works.ids().contains(job)) {
            return null;
        }
        return Works.get(job).get().bonusOverParentKey();
    }

    /** A job card's faces: villagers in the job's line who know it, or whom a Block of Progress can teach it next (the skills tab's rule). */
    private static ImmutableList<UIJob.Face> faces(
            TownFlagBlockEntity unsafe,
            Collection<? extends LivingEntity> entities,
            JobID job
    ) {
        VillagerHolder villagers = unsafe.getVillagerHandle();
        ImmutableList.Builder<UIJob.Face> b = ImmutableList.builder();
        for (LivingEntity entity : entities) {
            if (!(entity instanceof VisitorMobEntity vme) || !vme.getJobId().sameRoot(job)) {
                continue;
            }
            UUID uuid = vme.getUUID();
            boolean knows = job.equals(vme.getJobId()) || villagers.isUnlocked(uuid, job);
            if (knows || villagers.getUnlockableSkills(uuid).contains(job)) {
                b.add(new UIJob.Face(uuid, villagers.labelFor(uuid), knows));
            }
        }
        return b.build();
    }

    public static void showUI(
            ServerPlayer sender,
            Collection<? extends LivingEntity> entities,
            String type,
            UUID villagerId,
            Map<UUID, ? extends Set<JobID>> unlockedJobs,
            Set<JobID> unlockableJobs
    ) {
        showUI(sender, entities, type, villagerId, unlockedJobs, unlockableJobs, true);
    }

    /** Opened from the flag, without the inventory tab; a request for the inventory opens stats instead. */
    public static void showUI(
            ServerPlayer sender,
            Collection<? extends LivingEntity> entities,
            String type,
            UUID villagerId,
            Map<UUID, ? extends Set<JobID>> unlockedJobs,
            Set<JobID> unlockableJobs,
            boolean showInventoryTab
    ) {
        showUI(
                sender, entities, type, villagerId,
                unlockedJobs, unlockableJobs, showInventoryTab,
                flagPos -> changeRootTabFromOpenMenu(sender, flagPos)
        );
    }

    /**
     * Shows the villager's change-root tab with {@code changeRootTab},
     * whatever menu the player has open.
     */
    public static void showChangeRootTab(
            ServerPlayer sender,
            Collection<? extends LivingEntity> entities,
            UUID villagerId,
            Map<UUID, ? extends Set<JobID>> unlockedJobs,
            Set<JobID> unlockableJobs,
            boolean showInventoryTab,
            ChangeRootTabBehaviour changeRootTab
    ) {
        showUI(
                sender, entities, OpenVillagerMenuMessage.CHANGE_ROOT,
                villagerId, unlockedJobs, unlockableJobs, showInventoryTab,
                flagPos -> changeRootTab
        );
    }

    private static void showUI(
            ServerPlayer sender,
            Collection<? extends LivingEntity> entities,
            String type,
            UUID villagerId,
            Map<UUID, ? extends Set<JobID>> unlockedJobs,
            Set<JobID> unlockableJobs,
            boolean showInventoryTab,
            Function<BlockPos, ChangeRootTabBehaviour> changeRootTabForFlag
    ) {
        if (!showInventoryTab && OpenVillagerMenuMessage.INVENTORY.equals(type)) {
            type = OpenVillagerMenuMessage.STATS;
        }
        Optional<VisitorMobEntity> f = entities.stream()
                                               .filter(VisitorMobEntity.class::isInstance)
                                               .map(v -> (VisitorMobEntity) v)
                                               .filter(v -> villagerId.equals(v.getUUID())).findFirst();
        if (f.isEmpty()) {
            QT.FLAG_LOGGER.error("No villagers with ID {} while opening UI", villagerId);
            return;
        }

        syncWorkToClient(sender);

        VisitorMobEntity e = f.get();
        ChangeRootTabBehaviour changeRootTab =
                changeRootTabForFlag.apply(e.getFlagPos());
        if (OpenVillagerMenuMessage.INITIAL.equals(type)) {
            type = VillagerTabs.initialTab(wantsJobChange(sender, e), showInventoryTab);
        }

        TownFlagBlockEntity flag = TownFlagBlockEntity.getFromPos(sender.level(), e.getFlagPos());

        Map<MCQuest, Integer> ordinals = QuestOrdinals.of(flag.getQuestHandle().getAllQuestsWithRewards().stream()
                                                              .map(AbstractMap.SimpleEntry::getKey).toList());
        List<UIQuest> quests = flag.getQuestHandle().getAllBatchesForVillager(e.getUUID()).stream()
                                   .map(v -> UIQuest.fromLevel(sender.serverLevel(), v, ordinals)).flatMap(List::stream).toList();

        VillagerStatsData stats = flag.getVillagerHandle().getStats(e.getUUID());
        VillagerEconomicsData econ = new VillagerEconomicsData(ImmutableList.of());

        Consumer<ShowerData> runnable = menuShow.get(type);
        if (runnable == null) {
            // The type comes from the client: reject an unknown one.
            QT.GUI_LOGGER.error("Unexpected menu type: \"{}\"", type);
            return;
        }
        ShowerData d = new ShowerData(
                sender,
                quests,
                e,
                stats,
                econ,
                flag::getEconomicsHandle,
                unlockedJobs,
                unlockableJobs,
                LockedSkillSupplies.stocked(
                        unlockableJobs,
                        j -> {
                            Set<JobID> u = unlockedJobs.get(villagerId);
                            return u != null && u.contains(j);
                        },
                        j -> flag.getPossibleWork().runnableJobs(j.rootId()).contains(j)
                ),
                SkillRoomKnown.unknown(
                        unlockableJobs,
                        j -> {
                            Set<JobID> u = unlockedJobs.get(villagerId);
                            return u != null && u.contains(j);
                        },
                        SkillRoomKnown::roomFor,
                        room -> SkillRoomKnown.townHasHad(flag, room)
                ),
                villagerId,
                flag.getVillagerHandle().isJobChangePending(e.getVUID()),
                showInventoryTab,
                flag.getVillagerHandle().displayNameFor(villagerId),
                changeRootTab
        );
        runnable.accept(d);
    }

    /** Sends every job's parent and icon to the client; on join too, since quest cards need the icons. */
    public static void syncWorkToClient(ServerPlayer sender) {
        Map<JobID, @Nullable JobID> b = new HashMap<>();
        Map<JobID, ResourceLocation> b2 = new HashMap<>();
        Works.values().forEach(w -> {
            Work work = w.get();
            b.put(work.id, work.parentID);
            b2.put(work.id, Compat.getItemId(work.icon.getItem()));
        });
        QuestownNetwork.sendToPlayer(sender, new SyncVillagerAdvancementsMessage(b, b2));
    }

    record ShowerData(
            ServerPlayer sender, List<UIQuest> quests, VisitorMobEntity entity,
            VillagerStatsData stats, VillagerEconomicsData econ, Supplier<NoMCEconomics> econHandle,
            Map<UUID, ? extends Set<JobID>> unlockedJobs,
            Set<JobID> unlockableJobs,
            /** Locked skills whose supplies, tools and site are all in town now. */
            Set<JobID> stockedLockedJobs,
            /** Locked skills whose room the town has never had. */
            Set<JobID> unknownJobs,
            UUID villagerId,
            boolean jobChangePending,
            boolean showInventoryTab,
            /** The villager's "Villager N" name; empty when it has none. */
            String villagerDisplayName,
            ChangeRootTabBehaviour changeRootTab
    ) {
    }

    private static ImmutableMap<String, Consumer<ShowerData>> menuShow;

    public static void staticInit() {
        ImmutableMap.Builder<String, Consumer<ShowerData>> b = ImmutableMap.builder();
        b.put(
                OpenVillagerMenuMessage.INVENTORY,
                (ShowerData d) -> openMenu(
                        d.sender(), (windowId, inv, p) -> {
                            VisitorMobEntity e = d.entity();
                            InventoryAndStatusMenu x = new InventoryAndStatusMenu(
                                    windowId,
                                    e.getInventory(),
                                    p.getInventory(),
                                    e.getSlotLocks(),
                                    e.getUUID(),
                                    e.getJobId(),
                                    e.getFlagPos(),
                                    e.hasBlockOfProgress(),
                                    !d.unlockableJobs().isEmpty(),
                                    d.showInventoryTab()
                            );
                            x.connectToServer(e, d.sender());
                            return x;
                        },
                        d.quests(),
                        d.entity(),
                        d.stats(),
                        d.jobChangePending(),
                        !d.unlockableJobs().isEmpty(),
                        d.showInventoryTab(),
                        d.villagerDisplayName(),
                        d.changeRootTab()
                )
        );
        b.put(
                OpenVillagerMenuMessage.QUESTS, (ShowerData d) -> {
                    VisitorMobEntity e = d.entity();
                    openMenu(
                            d.sender(),
                            (windowId, inv, p) -> new VillagerQuestsContainer(
                                    windowId,
                                    e.getUUID(),
                                    d.quests(),
                                    e.getFlagPos(),
                                    e.hasBlockOfProgress(),
                                    !d.unlockableJobs().isEmpty(),
                                    d.showInventoryTab()
                            ),
                            d.quests(),
                            e,
                            d.stats(),
                            d.jobChangePending(),
                            !d.unlockableJobs().isEmpty(),
                            d.showInventoryTab(),
                            d.villagerDisplayName(),
                            d.changeRootTab()
                    );
                }
        );
        b.put(
                OpenVillagerMenuMessage.STATS, (ShowerData d) -> {
                    VisitorMobEntity e = d.entity();
                    openMenu(
                            d.sender(),
                            (windowId, inv, p) -> {
                                VillagerStatsMenu m = new VillagerStatsMenu(
                                        windowId,
                                        e.getUUID(),
                                        e.getFlagPos(),
                                        d.stats(),
                                        e.hasBlockOfProgress(),
                                        !d.unlockableJobs().isEmpty(),
                                        d.showInventoryTab()
                                );
                                m.attach(e);
                                return m;
                            },
                            d.quests(),
                            e,
                            d.stats(),
                            d.jobChangePending(),
                            !d.unlockableJobs().isEmpty(),
                            d.showInventoryTab(),
                            d.villagerDisplayName(),
                            d.changeRootTab()
                    );
                }
        );
        b.put(
                OpenVillagerMenuMessage.SKILLS, (ShowerData d) -> {
                    Collection<JobID> vUnlocked = UtilClean.getOrDefaultCollection(
                            d.unlockedJobs(),
                            d.entity().getUUID(),
                            ImmutableList.of()
                    );
                    OpenVillagerAdvancementsMenuMessage msg = new OpenVillagerAdvancementsMenuMessage(
                            d.entity()
                             .getFlagPos(),
                            d.entity().getUUID(),
                            vUnlocked,
                            d.unlockableJobs,
                            d.stockedLockedJobs(),
                            d.unknownJobs(),
                            d.entity().getJobId(),
                            d.entity().hasBlockOfProgress(),
                            d.showInventoryTab()
                    );
                    QuestownNetwork.sendToPlayer(d.sender(), msg);
                }
        );
        b.put(
                OpenVillagerMenuMessage.CHANGE_ROOT, (ShowerData d) -> openMenu(
                        d.sender(), (windowId, inv, p) -> new JobChangeConfirmMenu(
                                windowId,
                                new SimpleContainer(1) {
                                    @Override
                                    public int getMaxStackSize() {
                                        return 1;
                                    }
                                },
                                d.sender.getInventory(),
                                d.entity.getUUID(),
                                d.entity.getJobId(),
                                d.entity().getFlagPos(),
                                d.jobChangePending(),
                                !d.unlockableJobs().isEmpty(),
                                d.showInventoryTab(),
                                rootOffers(d.sender(), d.entity()),
                                flagBopUnlessInventoryShown(
                                        d.sender(), d.entity(),
                                        d.showInventoryTab()
                                ),
                                d.changeRootTab(),
                                canChooseJobAtSchool(d.sender(), d.entity()),
                                Map.of()
                        ),
                        d.quests(),
                        d.entity(),
                        d.stats(),
                        d.jobChangePending(),
                        !d.unlockableJobs().isEmpty(),
                        d.showInventoryTab(),
                        d.villagerDisplayName(),
                        d.changeRootTab()
                )
        );
        b.put(
                OpenVillagerMenuMessage.ECONOMICS, (ShowerData d) -> {
                    NoMCEconomics tEcon = d.econHandle.get();
                    ImmutableList<ItemEconomicsData> aggregated = tEcon.getAggregatedItems(d.villagerId());
                    QuestownNetwork.sendToPlayer(d.sender(), new EconomicsUpdate(aggregated));
                    openMenu(
                            d.sender(), (windowId, inv, p) -> new VillagerEconomicsMenu(
                                    windowId,
                                    d.entity().getUUID(),
                                    d.entity().getFlagPos(),
                                    d.econ(),
                                    d.entity().hasBlockOfProgress(),
                                    !d.unlockableJobs().isEmpty(),
                                    d.showInventoryTab()
                            ),
                            d.quests(),
                            d.entity(),
                            d.stats(),
                            d.jobChangePending(),
                            !d.unlockableJobs().isEmpty(),
                            d.showInventoryTab(),
                            d.villagerDisplayName(),
                            d.changeRootTab()
                    );
                }
        );
        b.put(
                OpenVillagerMenuMessage.BOP, (ShowerData d) -> {
                    NoMCEconomics tEcon = d.econHandle.get();
                    ImmutableList<ItemEconomicsData> aggregated = tEcon.getAggregatedItems(d.villagerId());
                    QuestownNetwork.sendToPlayer(d.sender(), new EconomicsUpdate(aggregated));
                    openMenu(
                            d.sender(), (windowId, inv, p) -> new VillagerBlockofProgressMenu(
                                    windowId,
                                    d.entity().getUUID(),
                                    d.entity().getFlagPos(),
                                    !d.unlockableJobs().isEmpty(),
                                    d.showInventoryTab(),
                                    d.villagerDisplayName()
                            ),
                            d.quests(),
                            d.entity(),
                            d.stats(),
                            d.jobChangePending(),
                            !d.unlockableJobs().isEmpty(),
                            d.showInventoryTab(),
                            d.villagerDisplayName(),
                            d.changeRootTab()
                    );
                }
        );

        menuShow = b.build();
        ArrayList<String> a = new ArrayList<>(VillagerTabs.all());
        a.removeAll(menuShow.keySet());
        if (a.isEmpty()) {
            return;
        }
        throw new IllegalStateException("Missing MenuShow entry for [" + Strings.join(a, ", ") + "]");
    }


    private static boolean wantsJobChange(ServerPlayer sender, VisitorMobEntity e) {
        if (e.getFlagPos() == null) {
            return false;
        }
        TownFlagBlockEntity flag = TownFlagBlockEntity.getFromPos(sender.level(), e.getFlagPos());
        return flag != null && flag.wantsJobChangeFrom(e.getJobId());
    }

    /**
     * The flag's Blocks of Progress for a {@link JobChangeConfirmMenu} opened
     * from the flag, which hides the inventory tab; none for one opened on
     * the villager.
     */
    private static JobChangeConfirmMenu.FlagBop flagBopUnlessInventoryShown(
            ServerPlayer sender,
            VisitorMobEntity e,
            boolean showInventoryTab
    ) {
        if (showInventoryTab) {
            return JobChangeConfirmMenu.FlagBop.NONE;
        }
        return flagBop(sender, e);
    }

    private static JobChangeConfirmMenu.FlagBop flagBop(ServerPlayer sender, VisitorMobEntity e) {
        if (e.getFlagPos() == null) {
            return JobChangeConfirmMenu.FlagBop.NONE;
        }
        TownFlagBlockEntity flag = TownFlagBlockEntity.getFromPos(sender.level(), e.getFlagPos());
        if (flag == null) {
            return JobChangeConfirmMenu.FlagBop.NONE;
        }
        return new JobChangeConfirmMenu.FlagBop(flag.getBopCount());
    }

    /**
     * Read before the villager's menu opens, since opening it replaces the
     * player's open menu: a {@link PassesOnChangeRootTab} menu, such as a
     * {@link MultiStatusMenu}, passes its change-root tab behaviour on.
     */
    private static ChangeRootTabBehaviour changeRootTabFromOpenMenu(
            ServerPlayer sender,
            @Nullable BlockPos villagerFlagPos
    ) {
        if (sender.containerMenu instanceof PassesOnChangeRootTab open) {
            return open.changeRootTabFor(villagerFlagPos);
        }
        return ChangeRootTabBehaviour.DEFAULT;
    }

    private static boolean hidesJobChange(ServerPlayer sender, VisitorMobEntity e) {
        if (e.getFlagPos() == null) {
            return false;
        }
        TownFlagBlockEntity flag = TownFlagBlockEntity.getFromPos(sender.level(), e.getFlagPos());
        return flag != null && flag.hidesJobChangeFrom(e.getJobId());
    }

    private static boolean canChooseJobAtSchool(
            ServerPlayer sender,
            VisitorMobEntity e
    ) {
        if (e.getFlagPos() == null) {
            return false;
        }
        TownFlagBlockEntity flag = TownFlagBlockEntity.getFromPos(
                sender.level(), e.getFlagPos()
        );
        return flag != null
                && SchoolRooms.hasSchool(flag)
                && !flag.hidesJobChangeFrom(e.getJobId());
    }

    private static RootOffers rootOffers(
            ServerPlayer sender,
            VisitorMobEntity e
    ) {
        if (e.getFlagPos() == null) {
            return RootOffers.NONE;
        }
        TownFlagBlockEntity flag = TownFlagBlockEntity.getFromPos(
                sender.level(), e.getFlagPos()
        );
        if (flag == null) {
            return RootOffers.NONE;
        }
        return new RootOffers(
                flag.discoveredAtSchool(e.getJobId().rootId()),
                flag.startingNow(e.getUUID())
        );
    }

    private static Map<String, Ingredient> rootIcons(
            ServerPlayer sender,
            VisitorMobEntity e
    ) {
        return TownRootIcons.forRoots(
                PickableRoots.buttonRoots(
                        rootOffers(sender, e).discoveredAtSchool()
                ),
                KnownRooms.byId(sender.level())
        );
    }

    private static void openMenu(
            ServerPlayer sender,
            TriFunction<Integer, Inventory, Player, AbstractContainerMenu> shower,
            List<UIQuest> quests,
            VisitorMobEntity e,
            VillagerStatsData stats,
            boolean isJobChangePending,
            boolean showSkillsTab,
            boolean showInventoryTab,
            String villagerDisplayName,
            ChangeRootTabBehaviour changeRootTab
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
                }, data -> VillagerMenus.write(
                        data,
                        quests,
                        e,
                        e.getInventory().getContainerSize(),
                        e.getJobId(),
                        stats,
                        new VillagerEconomicsData(ImmutableList.of()),
                        e.hasBlockOfProgress(),
                        showSkillsTab,
                        showInventoryTab,
                        isJobChangePending,
                        villagerDisplayName,
                        wantsJobChange(sender, e),
                        rootOffers(sender, e),
                        !hidesJobChange(sender, e),
                        changeRootTab,
                        flagBopUnlessInventoryShown(
                                sender, e, showInventoryTab
                        ),
                        canChooseJobAtSchool(sender, e),
                        rootIcons(sender, e)
                )
        );
        // TODO: Opening a villager's menu counted for the helper chicken's lesson. For its implementation see #409, #410, #411 and #412.
    }

}
