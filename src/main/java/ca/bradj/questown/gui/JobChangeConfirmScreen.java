package ca.bradj.questown.gui;

import ca.bradj.questown.gui.villager.advancements.VillagerAdvancements;
import ca.bradj.questown.core.UtilClean;
import ca.bradj.questown.core.network.JobRootChangeMessage;
import ca.bradj.questown.core.network.QuestownNetwork;
import ca.bradj.questown.mc.Compat;
import ca.bradj.questown.core.init.items.ItemsInit;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.List;

public class JobChangeConfirmScreen extends CompatContainerScreen<JobChangeConfirmMenu> {

    private static final int backgroundWidth = 176;
    private static final int backgroundHeight = 166;
    private final VillagerTabs tabs;

    private final NineSlice background;
    private final GuiSprite slot;
    private int textX;
    private int gathererSlotY;
    private Button unlockButton;
    private static final int ROOT_BUTTON = 20;
    private final java.util.Map<String, Button> rootButtons = new java.util.LinkedHashMap<>();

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

        // One button per root the screen offers; every other root comes from the school.
        rootButtons.clear();
        java.util.List<String> offered = menu.fromSchool
                ? java.util.List.of(JobRootChangeMessage.SCHOOL)
                : JobRootChangeMessage.PICKABLE;
        for (int i = 0; i < offered.size(); i++) {
            String root = offered.get(i);
            // The school's button reads "?" when no profession is promised: a random new one.
            boolean random = JobRootChangeMessage.SCHOOL.equals(root) && menu.getPromisedRoot().isEmpty();
            Button b = this.addRenderableWidget(Compat.button(
                    Compat.literal(random ? "?" : ""),
                    (p_96776_) -> {
                        QuestownNetwork.sendToServer(new JobRootChangeMessage(
                                menu.flagPos,
                                menu.villagerUUID,
                                Minecraft.getInstance().player.isCreative(),
                                menu.usesFlagBop(),
                                root
                        ));
                        Minecraft.getInstance().setScreen(null);
                    },
                    maybeX + i * (ROOT_BUTTON + 2), maybeY, ROOT_BUTTON, 20
            ));
            rootButtons.put(root, b);
        }
        this.unlockButton = rootButtons.get(offered.get(0));
        // Esc closes the screen (and hands back an inserted Block of Progress); there is no Cancel button.
        if (menu.alreadyPending.get() != 0) {
            rootButtons.values().forEach(b -> {
                b.visible = false;
                b.active = false;
            });
        }
        this.textX = maybeX + slot.getWidth() + 8;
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

        if (unlockButton != null) {
            rootButtons.values().forEach(b -> b.active = menu.hasBlockOfProgress());
        }
        if (menu.usesFlagBop()) {
            // Show the flag's Block of Progress in the empty slot.
            Slot bopSlot = menu.slots.get(menu.slots.size() - 1);
            ItemStack bop = ca.bradj.questown.mc.Compat.copyWithCount(ItemsInit.BLOCK_OF_PROGRESS.get().getDefaultInstance(), Math.min(menu.flagBopCount(), 64));
            ctx.renderItemAndDecorations(bop, bgX + bopSlot.x, bgY + bopSlot.y);
        }
        rootButtons.forEach((root, b) -> {
            // The school's button shows the path's promised profession, else "?" for a random one.
            String shown = JobRootChangeMessage.SCHOOL.equals(root) ? menu.getPromisedRoot().orElse(null) : root;
            if (shown != null) {
                ctx.renderItemAndDecorations(VillagerAdvancements.rootIcon(shown), b.x + 2, b.y + 2);
            }
            if (b.isHoveredOrFocused()) {
                this.showTooltip(shown == null ? Compat.translatable("menu.school.random_root") : Compat.translatable("jobs." + shown));
            }
        });
        renderChangeText(ctx, jobIconX, bgY + menu.gathererInventoryYOffset);
        if (!menu.fromSchool) {
            this.tabs.renderTooltip(bgX, bgY, mouseX, mouseY, key -> this.showTooltip(Compat.translatable(key)));
        }
        if (menu.usesFlagBop()) {
            Slot bopSlot = menu.slots.get(menu.slots.size() - 1);
            if (UtilClean.isCoordInBox(mouseX, mouseY, bgX + bopSlot.x, bgY + bopSlot.y, 16, 16)) {
                this.showTooltip(Compat.translatable("gui.flag_bop.tooltip", menu.flagBopCount()));
            }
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
        // From a school's lectern the change screen stands alone: no villager tabs.
        if (!menu.fromSchool) {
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
        if (!menu.fromSchool && tabs.mouseClicked(x, y, mouseX, mouseY)) {
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, p_97750_);
    }
}
