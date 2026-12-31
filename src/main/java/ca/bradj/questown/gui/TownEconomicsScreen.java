package ca.bradj.questown.gui;

import ca.bradj.questown.mc.IconButton;
import ca.bradj.questown.core.UtilClean;
import ca.bradj.questown.core.network.AddWorkFromUIMessage;
import ca.bradj.questown.core.network.ClaimFreeFoodMessage;
import ca.bradj.questown.core.network.EconomicsUpdate;
import ca.bradj.questown.core.network.QuestownNetwork;
import ca.bradj.questown.mc.Compat;
import com.google.common.collect.ImmutableList;
import net.minecraft.ChatFormatting;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.crafting.Ingredient;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

import static ca.bradj.questown.gui.PagedCardScreen.*;

public class TownEconomicsScreen extends AbstractPagedCardScreen<TownEconomicsMenu, ItemEconomicsData> {
    private final FlagTabs tabs;

    // The free food is claimed from the food card.
    private static final String FOOD_NEED_KEY = "#questown:villager_food";

    public static EconomicsUpdate lastUpdate = new EconomicsUpdate(ImmutableList.of());

    IngredientRenderer ingredientRenderer = new IngredientRenderer();

    public TownEconomicsScreen(
            TownEconomicsMenu menu,
            Inventory playerInv,
            Component title
    ) {
        super(menu, playerInv, title);
        super.imageWidth = 256;
        super.imageHeight = 220;

        this.tabs = FlagTabs.forMenu(menu, "tooltips.economics");
    }

    private static boolean showRecent = false;

    @Override
    protected ImmutableList<ItemEconomicsData> cardsData() {
        return EconomicsCardOrder.order(
                showRecent ? lastUpdate.recent() : lastUpdate.data(),
                lastUpdate.neededForQuest(),
                bonusFoodAvailable(),
                FOOD_NEED_KEY
        );
    }

    private final IconButton previousView = GuiArt.iconButton(
            0, 0, buttonWidth, buttonHeight, GuiArt.getArrowPrevious(), b -> showRecent = !showRecent
    );
    private final IconButton nextView = GuiArt.iconButton(
            0, 0, buttonWidth, buttonHeight, GuiArt.getArrowNext(), b -> showRecent = !showRecent
    );

    @Override
    protected void init() {
        super.init();
        int x = (this.width - backgroundWidth) / 2;
        int y = (this.height - backgroundHeight()) / 2 + backgroundHeight() - borderPadding - buttonHeight;
        previousView.x = x + borderPadding;
        previousView.y = y;
        nextView.x = x + backgroundWidth - buttonWidth - borderPadding;
        nextView.y = y;
        addRenderableWidget(previousView);
        addRenderableWidget(nextView);
    }

    // The view strip is drawn over the bottom card, so the strip wins there.
    private boolean isOverViewToggle(double mouseX, double mouseY) {
        int x = previousView.x;
        return UtilClean.isCoordInBox(mouseX, mouseY, x, previousView.y,
                nextView.x + buttonWidth - x, buttonHeight);
    }

    private Component viewToggleLabel() {
        return Compat.translatable(showRecent ? "questown.menu.economics.view.recent" : "questown.menu.economics.view.all");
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

    // The flag info is a snapshot from when the menu opened,
    // so a claim made here takes the link away now.
    private boolean bonusFoodClaimed = false;

    private boolean bonusFoodAvailable() {
        return !bonusFoodClaimed && menu.getFlagInfo().bonusFoodAvailable();
    }

    private boolean isFoodCard(Card<ItemEconomicsData> card) {
        return FOOD_NEED_KEY.equals(card.data().ingredientKey());
    }

    private static boolean isNeededForQuest(ItemEconomicsData data) {
        return lastUpdate.neededForQuest().contains(data.ingredientKey());
    }

    private static Component neededForQuestLabel() {
        return Compat.translatableStyled(
                "questown.menu.economics.needed_for_quest",
                Style.EMPTY.applyFormat(ChatFormatting.DARK_BLUE)
        );
    }

    @Override
    protected void renderScreenExtras(
            RenderContext ctx,
            int mouseX,
            int mouseY,
            float partialTicks
    ) {
        drawSelectorStrip(ctx, previousView, nextView, (this.width - backgroundWidth) / 2 + backgroundWidth,
                viewToggleLabel().getString());
        ctx.renderWidget(previousView, mouseX, mouseY, partialTicks);
        ctx.renderWidget(nextView, mouseX, mouseY, partialTicks);
        renderTooltips(ctx, mouseX, mouseY);
    }

    private void renderTooltips(
            RenderContext ctx,
            int mouseX,
            int mouseY
    ) {
        int bgX = (this.width - backgroundWidth) / 2;
        int bgY = (this.height - backgroundHeight()) / 2;
        if (this.tabs.renderTooltip(
                bgX,
                bgY,
                mouseX,
                mouseY,
                key -> this.showTooltip(Compat.translatable(key))
        )) {
            return;
        }
        if (isOverViewToggle(mouseX, mouseY)) {
            return;
        }

        for (Card<ItemEconomicsData> card : cards()) {
            int x = card.coords().leftX();
            int y = card.coords().topY();
            boolean hovered = UtilClean.isCoordInBox(
                    mouseX, mouseY, x, y, CARD_WIDTH, cardHeight
            );
            if (!hovered) {
                continue;
            }
            List<Component> lines = tooltipLines(card);
            if (!lines.isEmpty()) {
                renderTooltipWithDynamicWrapping(ctx, mouseX, mouseY, lines);
            }
        }
    }

    private List<Component> tooltipLines(Card<ItemEconomicsData> card) {
        Ingredient ingr = Ingredients.fromString(card.data().ingredientKey());
        int timesNeeded = card.data().timesNeeded();
        List<Component> lines = new ArrayList<>();
        if (timesNeeded > 0) {
            lines.add(timesNeededLine(Ingredients.getName(ingr), timesNeeded));
        }
        if (bonusFoodAvailable() && isFoodCard(card)) {
            lines.add(Compat.translatable(
                    "questown.menu.free_food_card.tooltip"
            ));
        }
        return lines;
    }

    private static Component timesNeededLine(
            Component itemName,
            int timesNeeded
    ) {
        if (showRecent) {
            return ItemEconomicsData.neededTooltip(itemName, timesNeeded);
        }
        return ItemEconomicsData.neededAllTimeTooltip(itemName, timesNeeded);
    }

    @Override
    protected List<Component> renderCardContent(
            RenderContext ctx,
            Card<ItemEconomicsData> card,
            int mouseX,
            int mouseY
    ) {
        renderDataAndIcons(ctx, card.coords(), card.data(), mouseX, mouseY, card);
        return null;
    }

    private void renderDataAndIcons(
            RenderContext ctx,
            CardCoordinates c,
            ItemEconomicsData data,
            int mouseX,
            int mouseY,
            Card<ItemEconomicsData> card
    ) {
        int iconX = getIconX(c);
        int iconY = getIconY(c);
        Ingredient item = Ingredients.fromString(data.ingredientKey());
        if (UtilClean.isCoordInBox(mouseX, mouseY, iconX, iconY, 16, 16)) {
            ctx.fill(iconX, iconY, iconX + 16, iconY + 16, RenderUtil.SHADOW);
        }
        ingredientRenderer.render(ctx, item, iconX, iconY);
        int textX = iconX + ingredientRenderer.getSize() + SMALL_PADDING + SMALL_PADDING;
        int textY = c.topYPadded();
        ctx.darkText(Ingredients.getName(item), textX, textY);
        String count = Integer.toString(data.timesNeeded());
        int countX = c.rightXPadded() - font.width(count);
        ctx.darkText(Compat.literal(count), countX, textY);
        int secondLineY = textY + font.lineHeight + 2;
        // While the free food is unclaimed, the food card says so.
        if (bonusFoodAvailable() && isFoodCard(card)) {
            ctx.darkText(Compat.translatableStyled("questown.menu.free_food_card",
                    Style.EMPTY.applyFormat(ChatFormatting.RED)
            ), textX, secondLineY);
        } else if (isNeededForQuest(data)) {
            ctx.darkText(neededForQuestLabel(), textX, secondLineY);
        }
    }

    private static int getIconY(CardCoordinates coords) {
        return coords.topY() + MED_PADDING;
    }

    private static int getIconX(CardCoordinates coords) {
        return coords.leftX() + MED_PADDING;
    }

    @Override
    protected void renderBgContent(
            RenderContext ctx,
            float partialTicks,
            int mouseX,
            int mouseY
    ) {
        super.renderBgContent(ctx, partialTicks, mouseX, mouseY);
        int bgX = (this.width - backgroundWidth) / 2;
        int bgY = (this.height - backgroundHeight()) / 2;
        this.tabs.draw(ctx, bgX, bgY);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    public List<Rect2i> getExtraAreas() {
        int x = (this.width - backgroundWidth) / 2;
        int y = (this.height - backgroundHeight()) / 2;
        return ImmutableList.of(new Rect2i(x, y, backgroundWidth, backgroundHeight()));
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
        for (Card<ItemEconomicsData> card : isOverViewToggle(mouseX, mouseY) ? List.<Card<ItemEconomicsData>>of() : cards()) {
            CardCoordinates c = card.coords();
            // While the free food is unclaimed, a click on the food card claims it.
            if (bonusFoodAvailable() && isFoodCard(card)
                    && p_97750_ == 0
                    && UtilClean.isCoordInBox(mouseX, mouseY, c.leftX(), c.topY(), CARD_WIDTH, cardHeight)) {
                QuestownNetwork.sendToServer(new ClaimFreeFoodMessage(menu.getFlagInfo().flagPos()));
                bonusFoodClaimed = true;
                return true;
            }
            if (UtilClean.isCoordInBox(mouseX, mouseY, getIconX(c), getIconY(c), 16, 16)) {
                Ingredient ing = Ingredients.fromString(card.data().ingredientKey());
                AddWorkFromUIMessage.Action inquired = AddWorkFromUIMessage.Action.INQUIRED;
                AddWorkFromUIMessage msg = new AddWorkFromUIMessage(ing, menu.getFlagInfo().flagPos(), inquired);
                QuestownNetwork.sendToServer(msg);
                return true;
            }
        }
        int x = (this.width - backgroundWidth) / 2;
        int y = (this.height - backgroundHeight()) / 2;
        this.tabs.mouseClicked(x, y, mouseX, mouseY);
        return super.mouseClicked(mouseX, mouseY, p_97750_);
    }

    @Override
    protected void setRenderColorForCard(ItemEconomicsData itemEconomicsData) {
    }
}