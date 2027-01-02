package ca.bradj.questown.gui;

import ca.bradj.questown.core.UtilClean;
import ca.bradj.questown.core.init.items.ItemsInit;
import ca.bradj.questown.core.network.JobRootChangeMessage;
import ca.bradj.questown.core.network.OpenSchoolPickMessage;
import ca.bradj.questown.core.network.QuestownNetwork;
import ca.bradj.questown.jobs.PickableRoots;
import ca.bradj.questown.mc.Compat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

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
    private final Map<String, Button> rootButtons = new LinkedHashMap<>();
    private Optional<Button> schoolButton = Optional.empty();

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
        List<String> offered = menu.offeredRoots();
        for (int i = 0; i < offered.size(); i++) {
            String root = offered.get(i);
            boolean random = PickableRoots.RANDOM.equals(root);
            Button b = this.addRenderableWidget(Compat.button(
                    Compat.literal(random ? "?" : ""),
                    pressed -> requestRootChange(root),
                    RootButtonGrid.x(x, i),
                    RootButtonGrid.y(y, i, offered.size()),
                    RootButtonGrid.SIZE, RootButtonGrid.SIZE
            ));
            rootButtons.put(root, b);
        }
    }

    private Optional<Button> addSchoolButton(
            int rowX,
            int y
    ) {
        boolean canChooseJobAtSchool = menu.canChooseJobAtSchool();
        if (!menu.changeRootTab.showsSchoolButton(canChooseJobAtSchool)) {
            return Optional.empty();
        }
        int index = rootButtons.size();
        int count = index + 1;
        return Optional.of(this.addRenderableWidget(Compat.button(
                Compat.literal(""),
                pressed -> openSchoolPick(),
                RootButtonGrid.x(rowX, index),
                RootButtonGrid.y(y, index, count),
                RootButtonGrid.SIZE, RootButtonGrid.SIZE
        )));
    }

    private List<Button> allButtons() {
        List<Button> all = new ArrayList<>(rootButtons.values());
        schoolButton.ifPresent(all::add);
        return all;
    }

    private void openSchoolPick() {
        QuestownNetwork.sendToServer(new OpenSchoolPickMessage(
                menu.flagPos, menu.villagerUUID
        ));
    }

    private void requestRootChange(String root) {
        QuestownNetwork.sendToServer(new JobRootChangeMessage(
                menu.flagPos, menu.villagerUUID, menu.bopSource(), root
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
        rootButtons.values().forEach(b -> b.active = canSpend);
        renderBopSlot(ctx, bgX, bgY, mouseX, mouseY);
        renderRootButtons(ctx);
        schoolButton.ifPresent(b -> renderSchoolButton(ctx, b));
        renderChangeText(ctx, jobIconX, bgY + menu.gathererInventoryYOffset);
        if (showsVillagerTabs()) {
            this.tabs.renderTooltip(
                    bgX, bgY, mouseX, mouseY,
                    key -> this.showTooltip(Compat.translatable(key))
            );
        }
    }

    private void renderBopSlot(
            RenderContext ctx,
            int bgX,
            int bgY,
            int mouseX,
            int mouseY
    ) {
        BopSource source = menu.bopSource();
        Slot bopSlot = menu.slots.get(menu.slots.size() - 1);
        bopShownInSlot(source).ifPresent(bop -> ctx.renderItemAndDecorations(
                bop, bgX + bopSlot.x, bgY + bopSlot.y
        ));
        boolean overSlot = UtilClean.isCoordInBox(
                mouseX, mouseY, bgX + bopSlot.x, bgY + bopSlot.y, 16, 16
        );
        if (overSlot) {
            bopSlotTooltip(source).ifPresent(this::showTooltip);
        }
    }

    private Optional<Component> bopSlotTooltip(BopSource source) {
        return switch (source) {
            case FLAG -> Optional.of(Compat.translatable(
                    "gui.flag_bop.tooltip", menu.flagBopCount()
            ));
            case HAND -> Optional.of(
                    Compat.translatable("gui.hand_bop.tooltip")
            );
            case SLOT, NONE -> Optional.empty();
        };
    }

    /** The Block of Progress an empty slot shows: the flag's or the hand's. */
    private Optional<ItemStack> bopShownInSlot(BopSource source) {
        int count = switch (source) {
            case FLAG -> menu.flagBopCount();
            case HAND -> menu.handBopCount();
            case SLOT, NONE -> 0;
        };
        if (count == 0) {
            return Optional.empty();
        }
        return Optional.of(Compat.copyWithCount(
                ItemsInit.BLOCK_OF_PROGRESS.get().getDefaultInstance(),
                Math.min(count, 64)
        ));
    }

    private boolean showsVillagerTabs() {
        return menu.changeRootTab.showsVillagerTabs();
    }

    private void renderRootButtons(RenderContext ctx) {
        rootButtons.forEach((root, b) -> {
            JobChangeText text = JobChangeText.forPick(
                    root, isCreative(), menu.startingNow()
            );
            text.root().flatMap(menu::rootIcon).ifPresent(
                    icon -> Ingredients.render(ctx, icon, b.getX() + 2, b.getY() + 1)
            );
            if (b.isHoveredOrFocused()) {
                this.showTooltip(pickTooltip(text));
            }
        });
    }

    private static Component pickTooltip(JobChangeText text) {
        Component when = Compat.translatable(text.whenKey());
        if (text.root().isEmpty()) {
            return Compat.translatable(text.key(), when);
        }
        Component job = Compat.translatable("jobs." + text.root().get());
        return Compat.translatable(text.key(), job, when);
    }

    private static boolean isCreative() {
        Player player = Minecraft.getInstance().player;
        return player != null && player.isCreative();
    }

    private void renderSchoolButton(
            RenderContext ctx,
            Button button
    ) {
        ctx.renderItemAndDecorations(
                Items.LECTERN.getDefaultInstance(),
                button.getX() + 2, button.getY() + 2
        );
        if (button.isHoveredOrFocused()) {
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
        Component prompt = Compat.translatable(
                JobChangeText.promptKey(menu.hasBlockOfProgress())
        );
        List<FormattedCharSequence> parts = ctx.split(prompt, textWidth);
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
