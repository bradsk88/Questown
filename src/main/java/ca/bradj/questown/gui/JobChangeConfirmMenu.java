package ca.bradj.questown.gui;

import ca.bradj.questown.core.init.MenuTypesInit;
import ca.bradj.questown.core.init.items.ItemsInit;
import ca.bradj.questown.core.network.OpenVillagerMenuMessage;
import ca.bradj.questown.jobs.IStatus;
import ca.bradj.questown.jobs.JobID;
import ca.bradj.questown.jobs.PickableRoots;
import com.google.common.collect.ImmutableMap;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;

import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public class JobChangeConfirmMenu extends AbstractTabbedVillagerMenu
        implements VillagerTabsEmbedding, PassesOnChangeRootTab {
    private static final Collection<String> ENABLED_TABS = VillagerTabs.except(OpenVillagerMenuMessage.CHANGE_ROOT);

    private static final int boxHeight = 18;
    final JobID jobId;
    final DataSlot alreadyPending;
    private final boolean showSkillsTab;
    private final boolean showInventoryTab;

    final BopTransactionSyncer tx = new BopTransactionSyncer(this::getSlot);

    public static JobChangeConfirmMenu ForClientSide(
            int windowId,
            Inventory inv,
            FriendlyByteBuf buf
    ) {
        VillagerMenus menus = VillagerMenus.fromNetwork(windowId, inv.player, buf);
        return menus.changeMenu;
    }

    private final RootOffers rootOffers;

    public record FlagBop(int count) {
        public static final FlagBop NONE = new FlagBop(0);
    }

    private final FlagBop flagBop;

    public final ChangeRootTabBehaviour changeRootTab;

    private final boolean canChooseJobAtSchool;
    private final ImmutableMap<String, Ingredient> rootIcons;

    public <S extends IStatus<S>> JobChangeConfirmMenu(
            int windowId,
            Container gathererInv,
            Inventory inv,
            UUID villagerUUID,
            JobID jobId,
            BlockPos flagPos,
            boolean alreadyPending,
            boolean showSkillsTab,
            boolean showInventoryTab,
            RootOffers rootOffers,
            FlagBop flagBop,
            ChangeRootTabBehaviour changeRootTab,
            boolean canChooseJobAtSchool,
            Map<String, Ingredient> rootIcons
    ) {
        super(MenuTypesInit.CONFIRM_JOB_CHANGE.get(), gathererInv, inv, windowId, flagPos, villagerUUID);
        this.rootOffers = rootOffers;
        this.flagBop = flagBop;
        this.changeRootTab = changeRootTab;
        this.canChooseJobAtSchool = canChooseJobAtSchool;
        this.rootIcons = ImmutableMap.copyOf(rootIcons);
        gathererInventoryYOffset = 8;
        this.jobId = jobId;
        this.showSkillsTab = showSkillsTab;
        this.showInventoryTab = showInventoryTab;
        layoutSlots(gathererInv);
        this.addDataSlot(this.alreadyPending = DataSlot.standalone());
        this.alreadyPending.set(alreadyPending ? 1 : 0);
    }

    @Override
    public ChangeRootTabBehaviour changeRootTabFor(
            @Nullable BlockPos villagerFlagPos
    ) {
        return changeRootTab.forVillagerOf(getFlagPos(), villagerFlagPos);
    }

    @Override
    public void onClose() {
        // Nothing (see "removed")
    }

    @Override
    public void removed(Player p_38940_) {
        super.removed(p_38940_);
        super.clearContainer(p_38940_);
    }

    @Override
    public Collection<String> getEnabledTabs() {
        Collection<String> tabs = showSkillsTab ? ENABLED_TABS : VillagerTabs.hideSkills(ENABLED_TABS);
        return showInventoryTab ? tabs : VillagerTabs.hideInventory(tabs);
    }

    @Override
    public boolean showInventoryTab() {
        return showInventoryTab;
    }

    @Override
    public boolean showSkillsTab() {
        return showSkillsTab;
    }

    @Override
    public boolean showBlockOfProgressTab() {
        // TODO: Show BOP tab conditionally
        return false;
    }

    List<String> offeredRoots() {
        if (changeRootTab.rootChoices() == RootChoices.DISCOVERED_OR_RANDOM) {
            return PickableRoots.atSchool(rootOffers.discoveredAtSchool());
        }
        return PickableRoots.starters(currentRoot());
    }

    /** The roots whose pick changes the job at the spend. */
    List<String> startingNow() {
        return rootOffers.startingNow();
    }

    /** The villager's job when the menu opened. */
    public JobID currentJob() {
        return jobId;
    }

    /** A root's button icon, or empty when it has none. */
    Optional<Ingredient> rootIcon(String root) {
        return Optional.ofNullable(rootIcons.get(root));
    }

    public String currentRoot() {
        return jobId.rootId();
    }

    /** Where a pick takes its Block of Progress from. */
    public BopSource bopSource() {
        return BopSource.choose(
                tx.hasBlockOfProgress(),
                BopSource.spendsHandFirst(changeRootTab.rootChoices()),
                handBopCount() > 0,
                flagBop.count() > 0
        );
    }

    /** Takes one Block of Progress from the player's main hand. */
    public boolean takeHandBop() {
        if (handBopCount() == 0) {
            return false;
        }
        playerInventory.getSelected().shrink(1);
        return true;
    }

    int handBopCount() {
        if (playerInventory == null) {
            return 0;
        }
        ItemStack held = playerInventory.getSelected();
        if (!held.is(ItemsInit.BLOCK_OF_PROGRESS.get())) {
            return 0;
        }
        return held.getCount();
    }

    public boolean hasBlockOfProgress() {
        return bopSource() != BopSource.NONE;
    }

    public int flagBopCount() {
        return flagBop.count();
    }

    public boolean canChooseJobAtSchool() {
        return canChooseJobAtSchool;
    }
}
