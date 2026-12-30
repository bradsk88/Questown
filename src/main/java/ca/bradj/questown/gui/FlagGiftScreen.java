package ca.bradj.questown.gui;

import ca.bradj.questown.core.network.ClaimFreeGiftMessage;
import ca.bradj.questown.core.network.QuestownNetwork;
import ca.bradj.questown.mc.Compat;
import com.google.common.collect.ImmutableList;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** The flag's gift tab: the town's free gift and a button to claim it. */
public class FlagGiftScreen extends CompatContainerScreen<FlagGiftMenu> {
    private static final int BACKGROUND_WIDTH = 176;
    private static final int PANEL_HEIGHT = 96;
    private static final int MARGIN = 12;
    private static final int TEXT_WIDTH = BACKGROUND_WIDTH - 2 * MARGIN;
    private static final int TITLE_Y = 12;
    private static final int ICON_ROW_Y = 36;
    private static final int ICON_SIZE = 16;
    private static final int ICON_GAP = 10;
    private static final int BUTTON_HEIGHT = 20;
    private static final int BUTTON_Y = PANEL_HEIGHT - MARGIN - BUTTON_HEIGHT;

    private final FlagTabs tabs;
    private final NineSlice background;
    private final ImmutableList<ItemStack> gift;

    public FlagGiftScreen(
            FlagGiftMenu menu,
            Inventory playerInv,
            Component title
    ) {
        super(menu, playerInv, title);
        super.imageWidth = 256;
        super.imageHeight = 220;
        this.background = GuiArt.getRecipeGuiBackground();
        this.tabs = FlagTabs.forMenu(menu, FlagTabs.GIFT_TAB_KEY);
        this.gift = menu.getGiftContents();
    }

    private int bgX() {
        return (this.width - BACKGROUND_WIDTH) / 2;
    }

    private int bgY() {
        return (this.height - PANEL_HEIGHT) / 2;
    }

    @Override
    protected void init() {
        super.init();
        this.addRenderableWidget(Compat.button(
                GiftTabText.claimButton(), this::onClaim,
                bgX() + MARGIN, bgY() + BUTTON_Y, TEXT_WIDTH, BUTTON_HEIGHT
        ));
    }

    private void onClaim(Button btn) {
        btn.active = false;
        QuestownNetwork.sendToServer(
                new ClaimFreeGiftMessage(menu.getFlagInfo().flagPos())
        );
    }

    private int iconX(int index) {
        int rowWidth = gift.size() * ICON_SIZE
                + Math.max(0, gift.size() - 1) * ICON_GAP;
        int rowLeft = bgX() + (BACKGROUND_WIDTH - rowWidth) / 2;
        return rowLeft + index * (ICON_SIZE + ICON_GAP);
    }

    @Override
    protected void renderScreenContent(
            RenderContext ctx,
            int mouseX,
            int mouseY,
            float partialTicks
    ) {
        renderTitle(ctx);
        renderGiftRow(ctx, mouseX, mouseY);
        this.tabs.renderTooltip(bgX(), bgY(), mouseX, mouseY,
                key -> showTooltip(Compat.translatable(key)));
    }

    private void renderGiftRow(RenderContext ctx, int mouseX, int mouseY) {
        int y = bgY() + ICON_ROW_Y;
        for (int i = 0; i < gift.size(); i++) {
            ItemStack stack = gift.get(i);
            int x = iconX(i);
            Compat.renderItemAndDecorations(ctx.gui(), stack, x, y);
            if (isOver(mouseX, mouseY, x, y)) {
                showTooltip(stack.getHoverName());
            }
        }
    }

    private void renderTitle(RenderContext ctx) {
        int centerX = bgX() + BACKGROUND_WIDTH / 2;
        int y = bgY() + TITLE_Y;
        List<FormattedCharSequence> lines =
                Compat.splitText(font, GiftTabText.title(), TEXT_WIDTH);
        for (FormattedCharSequence line : lines) {
            ctx.centeredDark(line, centerX, y);
            y += font.lineHeight + 2;
        }
    }

    private static boolean isOver(int mouseX, int mouseY, int x, int y) {
        return mouseX >= x && mouseX < x + ICON_SIZE
                && mouseY >= y && mouseY < y + ICON_SIZE;
    }

    @Override
    protected void renderBgContent(
            RenderContext ctx,
            float partialTicks,
            int mouseX,
            int mouseY
    ) {
        this.background.draw(ctx, bgX(), bgY(), BACKGROUND_WIDTH, PANEL_HEIGHT);
        this.tabs.draw(ctx, bgX(), bgY());
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    public List<Rect2i> getExtraAreas() {
        return ImmutableList.of(
                new Rect2i(bgX(), bgY(), BACKGROUND_WIDTH, PANEL_HEIGHT)
        );
    }

    @Override
    public boolean isMouseOver(double mouseX, double mouseY) {
        return true;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        this.tabs.mouseClicked(bgX(), bgY(), mouseX, mouseY);
        return super.mouseClicked(mouseX, mouseY, button);
    }
}
