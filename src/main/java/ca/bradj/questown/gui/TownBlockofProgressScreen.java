package ca.bradj.questown.gui;

import ca.bradj.questown.core.Coordinate;
import ca.bradj.questown.core.init.items.ItemsInit;
import ca.bradj.questown.core.network.EconomicsUpdate;
import ca.bradj.questown.core.network.GiveBOPMessage;
import ca.bradj.questown.core.network.QuestownNetwork;
import ca.bradj.questown.mc.Compat;
import com.google.common.collect.ImmutableList;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;

import java.util.List;
import java.util.Map;

public class TownBlockofProgressScreen extends CompatContainerScreen<TownBlockofProgressMenu> {
    private static final int backgroundWidth = 176;
    private static final int backgroundHeight = 166;
    private static final int BUTTON_HEIGHT = 20;
    private static final int BUTTON_MARGIN = 6;
    private static final String TAB_KEY = "tooltips.blocks_of_progress";
    private final PendingBopTake pendingTake = new PendingBopTake();

    public static EconomicsUpdate lastUpdate = new EconomicsUpdate(ImmutableList.of());
    private final NineSlice background;
    private Button takeButton;

    IngredientRenderer ingredientRenderer = new IngredientRenderer();
    private int buttonY;
    private int buttonX;
    // Grows past backgroundHeight when the text would run under the button.
    // Measured as the text draws.
    private int panelHeight = backgroundHeight;

    public TownBlockofProgressScreen(
            TownBlockofProgressMenu menu,
            Inventory playerInv,
            Component title
    ) {
        super(menu, playerInv, title);
        super.imageWidth = 256;
        super.imageHeight = 220;

        this.background = GuiArt.getRecipeGuiBackground();
    }

    /**
     * Shows newer server data for this screen's flag without closing it.
     * Data for another flag is ignored.
     */
    void syncDeposits(
            FlagTabsEmbedding.FlagInfo flagInfo,
            ImmutableList<String> bopRootJobs
    ) {
        BlockPos openFlag = menu.getFlagInfo().flagPos();
        if (!pendingTake.acceptSync(openFlag, flagInfo.flagPos())) {
            return;
        }
        menu.replaceOpenData(flagInfo, bopRootJobs);
    }

    private FlagTabs tabs() {
        return FlagTabs.forMenu(menu, TAB_KEY);
    }

    @Override
    protected void init() {
        super.init();
        pendingTake.cancelWait();
        this.takeButton = this.addRenderableWidget(Compat.button(
                Compat.translatable("menu.block_of_progress.take"),
                button -> requestTake(),
                0, 0, backgroundWidth - 8, BUTTON_HEIGHT
        ));
    }

    private void requestTake() {
        if (!pendingTake.tryStartTake(menu.getBlocksOfProgressCount())) {
            return;
        }
        BlockPos flagPos = menu.getFlagInfo().flagPos();
        QuestownNetwork.sendToServer(new GiveBOPMessage(flagPos));
    }

    @Override
    public boolean keyReleased(
            int keyCode,
            int scanCode,
            int modifiers
    ) {
        if (keyCode == GLFW.GLFW_KEY_Q) { // TODO: Get from user's config

            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    protected void renderPrologue(RenderContext ctx, int mouseX, int mouseY, float partialTicks) {
        takeButton.setX(buttonX + 4);
        takeButton.setY(buttonY);
        takeButton.visible = PendingBopTake.isShownFor(
                menu.getBlocksOfProgressCount()
        );
        takeButton.active = pendingTake.allowsAnotherTake();
    }

    @Override
    protected void renderScreenContent(RenderContext ctx, int mouseX, int mouseY, float partialTicks) {
        int bgX = (this.width - backgroundWidth) / 2;
        int bgY = (this.height - backgroundHeight) / 2;
        bgY += 8;
        int count = menu.getBlocksOfProgressCount();
        ItemStack bop = ItemsInit.BLOCK_OF_PROGRESS.get().getDefaultInstance();
        int ct = BopIconRow.icons(count);
        int iconsX = (width / 2) - (8 * ct);
        if (BopIconRow.showsCount(count)) {
            // Past a handful, "11 x" and one icon, centred together.
            Component label = Compat.translatable("menu.block_of_progress.count", count);
            int labelWidth = font.width(label);
            iconsX = (width / 2) - (labelWidth + 4 + 16) / 2;
            ctx.darkText(label, iconsX, bgY + 2 + (19 - font.lineHeight) / 2);
            iconsX += labelWidth + 4;
        }
        for (int i = 0; i < ct; i++) {
            RenderUtil.renderItemScaled(Compat.itemRenderer(), 1.2f, bop, iconsX + (16 * i), bgY + 2);
        }
        bgY += 24;
        renderText(ctx, bgX, bgY);
    }

    private void renderText(
            RenderContext ctx,
            int bgX,
            int bgY
    ) {
        Coordinate topLeft = new Coordinate(bgX + 12, bgY);
        int tWidth = backgroundWidth - 16;
        MutableComponent text = Compat.translatable(
                "menu.block_of_progress.town_has",
                menu.getBlocksOfProgressCount()
        );
        if (menu.getBlocksOfProgressCount() == 1) {
            text = Compat.translatable(
                    "menu.block_of_progress.town_has_1",
                    menu.getBlocksOfProgressCount()
            );
        }
        bgY += ctx.darkTextWrap(
                topLeft.withY(bgY),
                tWidth,
                text
        );
        bgY += 8;
        // List the deposited Blocks of Progress by the job that earned them, quest rewards last.
        Map<String, Integer> byRoot = BopEarnedBy.count(menu.getBopRootJobs());
        if (!byRoot.isEmpty()) {
            String detail = byRoot.entrySet().stream()
                    .map(e -> net.minecraft.client.resources.language.I18n.get(
                            BopEarnedBy.QUEST_REWARDS.equals(e.getKey())
                                    ? "menu.block_of_progress.quest_rewards"
                                    : "jobs." + e.getKey()
                    ) + " \u00d7" + e.getValue())
                    .collect(java.util.stream.Collectors.joining(", "));
            bgY += ctx.darkTextWrap(
                    topLeft.withY(bgY),
                    tWidth,
                    Compat.translatable("menu.block_of_progress.earned_by", detail)
            );
            bgY += 8;
        }
        // A full flag loses any more Blocks of Progress, so warn in red.
        if (menu.getFlagInfo().bopFull()) {
            bgY += ctx.redTextWrap(
                    topLeft.withY(bgY),
                    tWidth,
                    Compat.translatable("menu.block_of_progress.full")
            );
            bgY += 8;
        }
        bgY += ctx.darkTextWrap(
                topLeft.withY(bgY),
                tWidth,
                Compat.translatable("menu.block_of_progress.many_uses")
        );
        bgY += 8;
        bgY += ctx.darkTextWrap(
                topLeft.withY(bgY),
                tWidth,
                Compat.translatable("menu.block_of_progress.know_it")
        );
        fitPanelToText(bgY, bgX);
    }

    private void fitPanelToText(int textBottom, int bgX) {
        int panelTop = (this.height - backgroundHeight) / 2;
        int needed = textBottom - panelTop + BUTTON_MARGIN + BUTTON_HEIGHT + BUTTON_MARGIN;
        this.panelHeight = Math.max(backgroundHeight, needed);
        // Bottom-aligned: extra lines never push the button into the text.
        this.buttonY = panelTop + panelHeight - BUTTON_HEIGHT - BUTTON_MARGIN;
        this.buttonX = bgX;
    }

    @Override
    protected void renderBgContent(RenderContext ctx, float partialTicks, int mouseX, int mouseY) {
        int bgX = (this.width - backgroundWidth) / 2;
        int bgY = (this.height - backgroundHeight) / 2;
        this.background.draw(ctx, bgX, bgY, backgroundWidth, panelHeight);
        tabs().draw(ctx, bgX, bgY);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    public List<Rect2i> getExtraAreas() {
        int x = (this.width - backgroundWidth) / 2;
        int y = (this.height - backgroundHeight) / 2;
        return ImmutableList.of(new Rect2i(x, y, backgroundWidth, panelHeight));
    }

    @Override
    public boolean isMouseOver(
            double mouseX,
            double mouseY
    ) {
        return true;
    }

    @Override
    public boolean mouseClicked(
            double mouseX,
            double mouseY,
            int p_97750_
    ) {
        int x = (this.width - backgroundWidth) / 2;
        int y = (this.height - backgroundHeight) / 2;
        tabs().mouseClicked(x, y, mouseX, mouseY);
        return super.mouseClicked(mouseX, mouseY, p_97750_);
    }
}
