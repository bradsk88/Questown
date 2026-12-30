package ca.bradj.questown.gui;

import ca.bradj.questown.core.UtilClean;
import ca.bradj.questown.core.init.items.ItemsInit;
import ca.bradj.questown.core.network.JobRootChangeMessage;
import ca.bradj.questown.core.network.OpenSchoolPickMessage;
import ca.bradj.questown.core.network.QuestownNetwork;
import ca.bradj.questown.gui.villager.advancements.VillagerAdvancements;
import ca.bradj.questown.jobs.PickableRoots;
import ca.bradj.questown.mc.Compat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class JobChangeConfirmScreen extends CompatContainerScreen<JobChangeConfirmMenu> {

    private static final int backgroundWidth = 176;
    private static final int backgroundHeight = 166;
    private final VillagerTabs tabs;

    private final NineSlice background;
    private final GuiSprite slot;
    private int textX;
    private int gathererSlotY;
    private static final int ROOT_BUTTON_SIZE = 20;
    private final Map<String, Button> rootButtons = new LinkedHashMap<>();
    private @Nullable Button schoolButton;

    public JobChangeConfirmScreen(
            JobChangeConfirmMenu menu,
            Inventory playerInv,
            Component title
    ) {
        super(menu, playerInv, title);
        this.background = GuiArt.getRecipeGuiBackground();
        this.slot = GuiArt.getSlotDrawable();
        tabs = VillagerTabs.forMenu(menu);
    }

    @Override
    public void onClose() {
        super.onClose();
        menu.onClose();
    }

    @Override
    protected void init() {
        super.init();
        int maybeX = (this.width - backgroundWidth) / 2;
        maybeX += 8;
        int maybeY = ((this.height - backgroundHeight) / 2) + 32 + 16 + 8;

        addRootButtons(maybeX, maybeY);
        schoolButton = addSchoolButton(maybeX, maybeY);
        if (menu.alreadyPending.get() != 0) {
            allButtons().forEach(b -> {
                b.visible = false;
                b.active = false;
            });
        }
        this.textX = maybeX + slot.getWidth() + 8;
    }

    private void addRootButtons(
            int x,
            int y
    ) {
        rootButtons.clear();
        List<String> offered = offeredRoots();
        for (int i = 0; i < offered.size(); i++) {
            String root = offered.get(i);
            // No promise at a school: "?" stands for a random new profession.
            boolean random = shownRoot(root).isEmpty();
            Button b = this.addRenderableWidget(Compat.button(
                    Compat.literal(random ? "?" : ""),
                    pressed -> requestRootChange(root),
                    x + i * (ROOT_BUTTON_SIZE + 2), y,
                    ROOT_BUTTON_SIZE, ROOT_BUTTON_SIZE
            ));
            rootButtons.put(root, b);
        }
    }

    private @Nullable Button addSchoolButton(
            int rowX,
            int y
    ) {
        if (!offersSchoolButton()) {
            return null;
        }
        int x = rowX + rootButtons.size() * (ROOT_BUTTON_SIZE + 2);
        return this.addRenderableWidget(Compat.button(
                Compat.literal(""),
                pressed -> openSchoolPick(),
                x, y,
                ROOT_BUTTON_SIZE, ROOT_BUTTON_SIZE
        ));
    }

    private boolean offersSchoolButton() {
        return menu.offersSchoolPick() && !offersPromisedOrRandom();
    }

    private List<Button> allButtons() {
        List<Button> all = new ArrayList<>(rootButtons.values());
        if (schoolButton != null) {
            all.add(schoolButton);
        }
        return all;
    }

    private void openSchoolPick() {
        QuestownNetwork.sendToServer(new OpenSchoolPickMessage(
                menu.flagPos, menu.villagerUUID, menu.showInventoryTab()
        ));
    }

    private List<String> offeredRoots() {
        if (offersPromisedOrRandom()) {
            return List.of(PickableRoots.SCHOOL);
        }
        return PickableRoots.offered(menu.getPromisedRoot());
    }

    /** The school's button shows the promised root, if there is one. */
    private Optional<String> shownRoot(String root) {
        if (PickableRoots.SCHOOL.equals(root)) {
            return menu.getPromisedRoot();
        }
        return Optional.of(root);
    }

    private void requestRootChange(String root) {
        QuestownNetwork.sendToServer(new JobRootChangeMessage(
                menu.flagPos, menu.villagerUUID, menu.usesFlagBop(), root
        ));
        Minecraft.getInstance().setScreen(null);
    }

    @Override
    protected void renderScreenContent(RenderContext ctx, int mouseX, int mouseY, float partialTicks) {
        int bgX = (this.width - backgroundWidth) / 2;
        int bgY = (this.height - backgroundHeight) / 2;
        int jobIconX = bgX + 8 + slot.getWidth() + 4;
        if (menu.alreadyPending.get() == 1) {
            renderStatusText(ctx, bgX, bgY + menu.gathererInventoryYOffset + 24);
            return;
        }

        boolean canSpend = menu.hasBlockOfProgress();
        rootButtons.forEach((root, b) -> b.active = canSpend && canPick(root));
        if (menu.usesFlagBop()) {
            // Show the flag's Block of Progress in the empty slot.
            Slot bopSlot = menu.slots.get(menu.slots.size() - 1);
            ItemStack bop = Compat.copyWithCount(
                    ItemsInit.BLOCK_OF_PROGRESS.get().getDefaultInstance(),
                    Math.min(menu.flagBopCount(), 64)
            );
            ctx.renderItemAndDecorations(bop, bgX + bopSlot.x, bgY + bopSlot.y);
        }
        renderRootButtons(ctx);
        renderSchoolButton(ctx);
        renderChangeText(ctx, jobIconX, bgY + menu.gathererInventoryYOffset);
        if (showsVillagerTabs()) {
            this.tabs.renderTooltip(
                    bgX, bgY, mouseX, mouseY,
                    key -> this.showTooltip(Compat.translatable(key))
            );
        }
        if (menu.usesFlagBop()) {
            Slot bopSlot = menu.slots.get(menu.slots.size() - 1);
            if (UtilClean.isCoordInBox(mouseX, mouseY, bgX + bopSlot.x, bgY + bopSlot.y, 16, 16)) {
                this.showTooltip(Compat.translatable("gui.flag_bop.tooltip", menu.flagBopCount()));
            }
        }
    }

    private boolean showsVillagerTabs() {
        return menu.changeRootTab.showsVillagerTabs();
    }

    private boolean offersPromisedOrRandom() {
        return menu.changeRootTab.rootChoices()
                == RootChoices.PROMISED_OR_RANDOM;
    }

    private boolean canPick(String root) {
        if (offersPromisedOrRandom()) {
            return PickableRoots.SCHOOL.equals(root);
        }
        return PickableRoots.canPick(
                root, menu.getPromisedRoot(), menu.currentRoot()
        );
    }

    private void renderRootButtons(RenderContext ctx) {
        rootButtons.forEach((root, b) -> {
            Optional<String> shown = shownRoot(root);
            shown.ifPresent(r -> ctx.renderItemAndDecorations(
                    VillagerAdvancements.rootIcon(r), b.x + 2, b.y + 2
            ));
            if (b.isHoveredOrFocused()) {
                this.showTooltip(Compat.translatable(shown
                        .map(r -> "jobs." + r)
                        .orElse("menu.school.random_root")));
            }
        });
    }

    private void renderSchoolButton(RenderContext ctx) {
        if (schoolButton == null) {
            return;
        }
        ctx.renderItemAndDecorations(
                Items.LECTERN.getDefaultInstance(),
                schoolButton.x + 2, schoolButton.y + 2
        );
        if (schoolButton.isHoveredOrFocused()) {
            this.showTooltip(Compat.translatable("menu.school.open"));
        }
    }

    private void renderChangeText(
            RenderContext ctx,
            int x,
            int y1
    ) {
        int bgY = y1;
        int textWidth = backgroundWidth - slot.getWidth() - (8 * 2);


        // A promised job is named instead of "a random profession".
        JobChangeText text = JobChangeText.of(
                menu.hasBlockOfProgress(),
                Minecraft.getInstance().player != null && Minecraft.getInstance().player.isCreative(),
                menu.getPromisedRoot()
        );
        Component when = Compat.translatable(text.whenKey());
        Object[] args;
        if (text.root().isPresent()) {
            args = new Object[]{Compat.translatable("jobs." + text.root().get()), when};
        } else {
            args = new Object[]{when};
        }
        List<FormattedCharSequence> parts = ctx.split(Compat.translatable(text.key(), args), textWidth);
        for (FormattedCharSequence part : parts) {
            ctx.darkText(part, x, bgY);
            bgY += 8;
        }
    }

    private void renderStatusText(
            RenderContext ctx,
            int x,
            int y1
    ) {
        int bgY = y1;
        int textWidth = backgroundWidth;
        List<FormattedCharSequence> parts = ctx.split(
                Compat.translatable("menu.unlock_root.already_pending"),
                textWidth
        );
        for (FormattedCharSequence part : parts) {
            ctx.centeredDark(part, x + (textWidth / 2), bgY);
            bgY += 8;
        }
    }

    @Override
    protected void renderBgContent(RenderContext ctx, float partialTicks, int mouseX, int mouseY) {
        int bgX = (this.width - backgroundWidth) / 2;
        int bgY = (this.height - backgroundHeight) / 2;
        this.background.draw(ctx, bgX, bgY, backgroundWidth, backgroundHeight);
        if (showsVillagerTabs()) {
            this.tabs.draw(ctx, bgX, bgY);
        }
        renderInventory(ctx);
    }

    private void renderInventory(RenderContext ctx) {
        int x = (this.width - backgroundWidth) / 2;
        int y = (this.height - backgroundHeight) / 2;
        int yCoord;
        gathererSlotY = Integer.MAX_VALUE;
        int size = menu.slots.size();
        if (menu.alreadyPending.get() == 1) {
            size = size - 1;
        }
        for (int i = 0; i < size; i++) {
            Slot s = menu.slots.get(i);
            int xCoord = x - 1 + s.x;
            yCoord = y - 1 + s.y;
            this.gathererSlotY = Math.min(yCoord, gathererSlotY);
            this.slot.draw(ctx, xCoord, yCoord);
        }
    }

    @Override
    public boolean mouseClicked(
            double mouseX,
            double mouseY,
            int p_97750_
    ) {
        int x = (this.width - backgroundWidth) / 2;
        int y = (this.height - backgroundHeight) / 2;
        if (showsVillagerTabs() && tabs.mouseClicked(x, y, mouseX, mouseY)) {
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, p_97750_);
    }
}
