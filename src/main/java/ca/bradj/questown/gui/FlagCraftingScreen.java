package ca.bradj.questown.gui;

import ca.bradj.questown.mc.IconButton;
import ca.bradj.questown.core.Coordinate;
import ca.bradj.questown.core.network.FlagCraftMessage;
import ca.bradj.questown.core.network.QuestownNetwork;
import ca.bradj.questown.core.init.items.ItemsInit;
import ca.bradj.questown.logic.RoomRecipes;
import ca.bradj.questown.mc.Compat;
import ca.bradj.questown.town.crafting.TownCraftingRecipe;
import com.google.common.collect.ImmutableList;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.network.chat.Style;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

import static ca.bradj.questown.gui.PagedCardScreen.buttonHeight;
import static ca.bradj.questown.gui.PagedCardScreen.buttonWidth;

public class FlagCraftingScreen extends CompatContainerScreen<FlagCraftingMenu> {
    private static final int backgroundWidth = 176;
    private static final int MARGIN = 12;
    private static final int TEXT_WIDTH = backgroundWidth - 2 * MARGIN;
    private static final int BLOCK_PAD = 6;
    private static final int ICON_ROW_HEIGHT = 24;
    // The row's columns: the item cost, a Block of Progress beside it, the arrow and the output.
    private static final int SECOND_COST_X = MARGIN + 18;
    private static final int ARROW_X = 50;
    private static final int OUTPUT_X = 64;
    private static final int CRAFT_BTN_X = 100;
    private static final int CRAFT_BTN_W = 60;
    private static final int BTN_HEIGHT = 20;
    static final int ROWS_PER_PAGE = 5;

    private final FlagTabs tabs;
    private final NineSlice background;
    private final BlockPos flagPos;
    private final List<Button> craftButtons = new ArrayList<>();
    private List<TownCraftingRecipe> visibleRecipes = new ArrayList<>();
    private int page = 0;
    private int pageCount = 1;
    private int navY;
    private final IconButton previousPage = GuiArt.iconButton(
            0, 0, buttonWidth, buttonHeight, GuiArt.getArrowPrevious(), b -> turnPage(-1));
    private final IconButton nextPage = GuiArt.iconButton(
            0, 0, buttonWidth, buttonHeight, GuiArt.getArrowNext(), b -> turnPage(1));
    private @Nullable ResourceLocation recipeAwaitingBopConfirm;

    // Laid out from the real wrapped-text heights, so rows never overlap.
    private int panelHeight = 166;
    private int titleY;
    private int[] rowY = new int[0];

    public FlagCraftingScreen(
            FlagCraftingMenu menu,
            Inventory playerInv,
            Component title
    ) {
        super(menu, playerInv, title);
        super.imageWidth = 256;
        super.imageHeight = 220;
        this.background = GuiArt.getRecipeGuiBackground();
        this.tabs = FlagTabs.forMenu(menu, "tooltips.crafting");
        this.flagPos = menu.getFlagInfo().flagPos();
    }

    private Component title() {
        return Compat.translatable("menu.flag_crafting.title");
    }

    private int lineHeight() {
        return (int) (font.lineHeight * 1.5);
    }

    private int wrappedHeight(Component text) {
        return Compat.splitText(font, text, TEXT_WIDTH).size() * lineHeight();
    }

    /** Stacks the rows top to bottom by their real heights. */
    private void computeLayout() {
        int y = 8;
        titleY = y;
        y += wrappedHeight(title()) + BLOCK_PAD;

        List<TownCraftingRecipe> unlocked = townCraftingRecipes().stream()
                .filter(r -> r.shows(menu.getPostedQuests(), menu.getPostedRooms()))
                .toList();
        pageCount = Math.max(1, Pages.count(unlocked.size(), ROWS_PER_PAGE));
        page = Math.min(page, pageCount - 1);
        if (pageCount > 1) {
            navY = y;
            y += buttonHeight + BLOCK_PAD;
        }
        int from = page * ROWS_PER_PAGE;
        visibleRecipes = new ArrayList<>(unlocked.subList(from, Math.min(unlocked.size(), from + ROWS_PER_PAGE)));
        rowY = new int[visibleRecipes.size()];
        for (int i = 0; i < rowY.length; i++) {
            rowY[i] = y;
            y += ICON_ROW_HEIGHT + BLOCK_PAD;
        }

        panelHeight = y;
    }

    @Override
    protected void init() {
        super.init();
        computeLayout();
        int bgX = (this.width - backgroundWidth) / 2;
        int bgY = (this.height - panelHeight) / 2;

        if (pageCount > 1) {
            previousPage.x = bgX + MARGIN;
            previousPage.y = bgY + navY;
            nextPage.x = bgX + backgroundWidth - MARGIN - buttonWidth;
            nextPage.y = bgY + navY;
            this.addRenderableWidget(previousPage);
            this.addRenderableWidget(nextPage);
        }
        recipeAwaitingBopConfirm = null;
        craftButtons.clear();
        for (int i = 0; i < rowY.length; i++) {
            Button b = craftButton(bgX + CRAFT_BTN_X, bgY + rowY[i], visibleRecipes.get(i));
            craftButtons.add(b);
            this.addRenderableWidget(b);
        }
    }

    private void turnPage(int delta) {
        page = Math.max(0, Math.min(pageCount - 1, page + delta));
        rebuildWidgets();
    }

    // Scroll down for the next page, as on the paged card screens.
    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        if (pageCount > 1 && delta != 0) {
            int before = page;
            turnPage(delta < 0 ? 1 : -1);
            return page != before;
        }
        return super.mouseScrolled(mouseX, mouseY, delta);
    }

    private static List<TownCraftingRecipe> townCraftingRecipes() {
        if (Minecraft.getInstance().level == null) {
            return List.of();
        }
        return TownCraftingRecipe.all(Minecraft.getInstance().level.getRecipeManager());
    }

    private Button craftButton(int x, int y, TownCraftingRecipe recipe) {
        return Compat.button(
                Compat.translatable("menu.flag_crafting.craft"),
                btn -> {
                    if (recipe.costsBops() && !recipe.getId().equals(recipeAwaitingBopConfirm)) {
                        recipeAwaitingBopConfirm = recipe.getId();
                        btn.setMessage(Compat.translatable("menu.flag_crafting.craft_bops_confirm", recipe.blocksOfProgress()));
                        return;
                    }
                    // Off after one click, so a double-click does not craft twice.
                    btn.active = false;
                    QuestownNetwork.sendToServer(new FlagCraftMessage(flagPos, recipe.getId()));
                    this.onClose();
                },
                x, y, CRAFT_BTN_W, BTN_HEIGHT
        );
    }

    // One line per cost: the item in the player's inventory, the Blocks of Progress on the flag.
    private void renderCraftTooltip(TownCraftingRecipe r) {
        List<Component> lines = new ArrayList<>();
        lines.add(Compat.translatable("menu.flag_crafting.makes", Compat.getHoverName(r.result()), costsName(r)));
        if (r.hintKey() != null) {
            lines.add(Compat.translatable(r.hintKey()));
        }
        List<ResourceLocation> roomsNeedingIt = r.roomsNeedingIt(menu.getPostedRooms());
        if (!roomsNeedingIt.isEmpty()) {
            Component roomNames = ComponentUtils.formatList(
                    roomsNeedingIt.stream().map(RoomRecipes::getName).toList(), Compat.literal(", "));
            lines.add(Compat.translatable("menu.flag_crafting.for_rooms", roomNames));
        }
        if (r.costsItem()) {
            int count = countMatching(r.ingredient());
            Style style = Style.EMPTY.applyFormat(count == 0 ? ChatFormatting.RED : ChatFormatting.GRAY);
            lines.add(Compat.translatableStyled("menu.flag_crafting.in_inventory", style, count));
        }
        if (r.costsBops()) {
            int have = menu.getFlagBops();
            Style style = Style.EMPTY.applyFormat(have < r.blocksOfProgress() ? ChatFormatting.RED : ChatFormatting.GRAY);
            lines.add(Compat.translatableStyled("menu.flag_crafting.on_flag", style, have, r.blocksOfProgress()));
        }
        this.showTooltipText(lines);
    }

    private static Component costsName(TownCraftingRecipe r) {
        if (!r.costsBops()) {
            return Compat.getHoverName(r.icon());
        }
        Component bops = TownCraftingRecipe.bopsName(r.blocksOfProgress());
        if (!r.costsItem()) {
            return bops;
        }
        return Compat.translatable("menu.flag_crafting.cost_and", Compat.getHoverName(r.icon()), bops);
    }

    // Greyed out when a cost can't be paid.
    private void updateCraftButtonStates() {
        for (int i = 0; i < craftButtons.size(); i++) {
            TownCraftingRecipe r = visibleRecipes.get(i);
            craftButtons.get(i).active = (!r.costsItem() || countMatching(r.ingredient()) > 0)
                    && (!r.costsBops() || menu.getFlagBops() >= r.blocksOfProgress());
        }
    }

    private int countMatching(Ingredient ingredient) {
        Player player = Minecraft.getInstance().player;
        if (player == null) {
            return 0;
        }
        Inventory inv = player.getInventory();
        int total = 0;
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack stack = inv.getItem(i);
            if (ingredient.test(stack)) {
                total += stack.getCount();
            }
        }
        return total;
    }

    @Override
    protected void renderPrologue(RenderContext ctx, int mouseX, int mouseY, float partialTicks) {
        updateCraftButtonStates();
    }

    @Override
    protected void renderScreenContent(RenderContext ctx, int mouseX, int mouseY, float partialTicks) {
        int bgX = (this.width - backgroundWidth) / 2;
        int bgY = (this.height - panelHeight) / 2;

        ctx.darkTextWrap(new Coordinate(bgX + MARGIN, bgY + titleY), TEXT_WIDTH, title());
        if (pageCount > 1) {
            PagedCardScreen.drawSelectorStrip(ctx, previousPage, nextPage, nextPage.x + buttonWidth,
                    "Page " + (page + 1) + " / " + pageCount);
        }

        for (int i = 0; i < rowY.length; i++) {
            TownCraftingRecipe r = visibleRecipes.get(i);
            ItemStack bopsBesideTheItem = r.costsItem() && r.costsBops()
                    ? Compat.copyWithCount(ItemsInit.BLOCK_OF_PROGRESS.get().getDefaultInstance(), r.blocksOfProgress())
                    : ItemStack.EMPTY;
            ItemStack firstCost = r.costsItem()
                    ? r.icon()
                    : Compat.copyWithCount(ItemsInit.BLOCK_OF_PROGRESS.get().getDefaultInstance(), r.blocksOfProgress());
            renderRecipeRow(ctx, bgX, bgY + rowY[i], firstCost, bopsBesideTheItem, r.result(), mouseX, mouseY);
        }

        for (int i = 0; i < craftButtons.size(); i++) {
            if (craftButtons.get(i).isHoveredOrFocused()) {
                renderCraftTooltip(visibleRecipes.get(i));
            }
        }
    }

    private void renderRecipeRow(
            RenderContext ctx,
            int x,
            int iconY,
            ItemStack input,
            ItemStack secondCost,
            ItemStack output,
            int mouseX,
            int mouseY
    ) {
        ctx.renderItemAndDecorations(input, x + MARGIN, iconY + 2);
        if (!secondCost.isEmpty()) {
            ctx.renderItemAndDecorations(secondCost, x + SECOND_COST_X, iconY + 2);
        }
        ctx.darkText("→", x + ARROW_X, iconY + 6);
        ctx.renderItemAndDecorations(output, x + OUTPUT_X, iconY + 2);
        // The icons are not slots, so they need their own tooltips.
        if (mouseInside(mouseX, mouseY, x + MARGIN, iconY + 2)) {
            showTooltip(Compat.getHoverName(input));
        } else if (!secondCost.isEmpty() && mouseInside(mouseX, mouseY, x + SECOND_COST_X, iconY + 2)) {
            showTooltip(Compat.getHoverName(secondCost));
        } else if (mouseInside(mouseX, mouseY, x + OUTPUT_X, iconY + 2)) {
            showTooltip(Compat.getHoverName(output));
        }
    }

    private static boolean mouseInside(int mouseX, int mouseY, int x, int y) {
        return mouseX >= x && mouseX < x + 16 && mouseY >= y && mouseY < y + 16;
    }

    @Override
    protected void renderBgContent(RenderContext ctx, float partialTicks, int mouseX, int mouseY) {
        int bgX = (this.width - backgroundWidth) / 2;
        int bgY = (this.height - panelHeight) / 2;
        this.background.draw(ctx, bgX, bgY, backgroundWidth, panelHeight);
        this.tabs.draw(ctx, bgX, bgY);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    public List<Rect2i> getExtraAreas() {
        int x = (this.width - backgroundWidth) / 2;
        int y = (this.height - panelHeight) / 2;
        return ImmutableList.of(new Rect2i(x, y, backgroundWidth, panelHeight));
    }

    @Override
    public boolean isMouseOver(double mouseX, double mouseY) {
        return true;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int x = (this.width - backgroundWidth) / 2;
        int y = (this.height - panelHeight) / 2;
        this.tabs.mouseClicked(x, y, mouseX, mouseY);
        return super.mouseClicked(mouseX, mouseY, button);
    }
}
