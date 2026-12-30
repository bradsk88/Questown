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
import net.minecraft.client.multiplayer.ClientLevel;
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
    private static final int BOPS_BESIDE_ITEM_X = MARGIN + 18;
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
                .filter(this::isUnlocked)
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
            previousPage.setX(bgX + MARGIN);
            previousPage.setY(bgY + navY);
            nextPage.setX(bgX + backgroundWidth - MARGIN - buttonWidth);
            nextPage.setY(bgY + navY);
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
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            return List.of();
        }
        return TownCraftingRecipe.all(level.getRecipeManager());
    }

    private Button craftButton(int x, int y, TownCraftingRecipe recipe) {
        return Compat.button(
                Compat.translatable("menu.flag_crafting.craft"),
                btn -> {
                    if (needsBopConfirm(recipe)) {
                        recipeAwaitingBopConfirm = recipe.getId();
                        btn.setMessage(Compat.translatable(
                                "menu.flag_crafting.craft_bops_confirm",
                                recipe.blocksOfProgress()
                        ));
                        return;
                    }
                    // Off after one click, so a double-click does not craft twice.
                    btn.active = false;
                    QuestownNetwork.sendToServer(
                            new FlagCraftMessage(flagPos, recipe.getId())
                    );
                    this.onClose();
                },
                x, y, CRAFT_BTN_W, BTN_HEIGHT
        );
    }

    private boolean isUnlocked(TownCraftingRecipe r) {
        return r.shows(
                menu.getPostedQuests(),
                menu.getPostedRooms(),
                menu.isPastOnboarding()
        );
    }

    private boolean needsBopConfirm(TownCraftingRecipe recipe) {
        return recipe.costsBops()
                && !recipe.getId().equals(recipeAwaitingBopConfirm);
    }

    private void renderCraftTooltip(TownCraftingRecipe r) {
        List<Component> lines = new ArrayList<>(describe(r));
        lines.addAll(costLines(r));
        this.showTooltipText(lines);
    }

    private List<Component> describe(TownCraftingRecipe r) {
        List<Component> lines = new ArrayList<>();
        lines.add(makesLine(r));
        if (r.hintKey() != null) {
            lines.add(Compat.translatable(r.hintKey()));
        }
        Component rooms = roomsNeedingItLine(r);
        if (rooms != null) {
            lines.add(rooms);
        }
        return lines;
    }

    private static Component makesLine(TownCraftingRecipe r) {
        Component result = Compat.getHoverName(r.result());
        if (r.isFree()) {
            return Compat.translatable("menu.flag_crafting.makes_free", result);
        }
        return Compat.translatable(
                "menu.flag_crafting.makes", result, costsName(r)
        );
    }

    private @Nullable Component roomsNeedingItLine(TownCraftingRecipe r) {
        if (!r.waitsForARoomThatNeedsIt()) {
            return null;
        }
        List<ResourceLocation> rooms = r.roomsNeedingIt(menu.getPostedRooms());
        if (rooms.isEmpty()) {
            return null;
        }
        Component names = ComponentUtils.formatList(
                rooms.stream().map(RoomRecipes::getName).toList(),
                Compat.literal(", ")
        );
        return Compat.translatable("menu.flag_crafting.for_rooms", names);
    }

    private List<Component> costLines(TownCraftingRecipe r) {
        List<Component> lines = new ArrayList<>();
        if (r.isFree()) {
            lines.add(Compat.translatableStyled(
                    "menu.flag_crafting.free",
                    Style.EMPTY.applyFormat(ChatFormatting.GREEN)
            ));
        }
        if (r.costsItem()) {
            int held = countMatching(r.ingredient());
            lines.add(Compat.translatableStyled(
                    "menu.flag_crafting.in_inventory",
                    costStyle(held == 0),
                    held
            ));
        }
        if (r.costsBops()) {
            int have = menu.getFlagBops();
            int cost = r.blocksOfProgress();
            lines.add(Compat.translatableStyled(
                    "menu.flag_crafting.on_flag",
                    costStyle(have < cost),
                    have,
                    cost
            ));
        }
        return lines;
    }

    private static Style costStyle(boolean unaffordable) {
        ChatFormatting colour = unaffordable
                ? ChatFormatting.RED
                : ChatFormatting.GRAY;
        return Style.EMPTY.applyFormat(colour);
    }

    private static Component costsName(TownCraftingRecipe r) {
        if (!r.costsBops()) {
            return Compat.getHoverName(r.icon());
        }
        Component bops = TownCraftingRecipe.bopsName(r.blocksOfProgress());
        if (!r.costsItem()) {
            return bops;
        }
        Component item = Compat.getHoverName(r.icon());
        return Compat.translatable("menu.flag_crafting.cost_and", item, bops);
    }

    private void greyOutUnaffordableCraftButtons() {
        for (int i = 0; i < craftButtons.size(); i++) {
            craftButtons.get(i).active = canAfford(visibleRecipes.get(i));
        }
    }

    private boolean canAfford(TownCraftingRecipe r) {
        int cost = r.blocksOfProgress();
        boolean hasItem = !r.costsItem() || countMatching(r.ingredient()) > 0;
        boolean hasBops = !r.costsBops() || menu.getFlagBops() >= cost;
        return hasItem && hasBops;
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
        greyOutUnaffordableCraftButtons();
    }

    @Override
    protected void renderScreenContent(RenderContext ctx, int mouseX, int mouseY, float partialTicks) {
        int bgX = (this.width - backgroundWidth) / 2;
        int bgY = (this.height - panelHeight) / 2;

        ctx.darkTextWrap(new Coordinate(bgX + MARGIN, bgY + titleY), TEXT_WIDTH, title());
        if (pageCount > 1) {
            PagedCardScreen.drawSelectorStrip(ctx, previousPage, nextPage, nextPage.getX() + buttonWidth,
                    "Page " + (page + 1) + " / " + pageCount);
        }

        for (int i = 0; i < rowY.length; i++) {
            int rowTop = bgY + rowY[i];
            TownCraftingRecipe r = visibleRecipes.get(i);
            renderRecipe(ctx, bgX, rowTop, r, mouseX, mouseY);
        }

        for (int i = 0; i < craftButtons.size(); i++) {
            if (craftButtons.get(i).isHovered()) {
                renderCraftTooltip(visibleRecipes.get(i));
            }
        }
    }

    private void renderRecipe(
            RenderContext ctx,
            int x,
            int iconY,
            TownCraftingRecipe r,
            int mouseX,
            int mouseY
    ) {
        int bops = r.blocksOfProgress();
        ItemStack firstCost = r.costsItem() ? r.icon() : bopStack(bops);
        ItemStack bopsBesideTheItem = r.costsItem() && r.costsBops()
                ? bopStack(bops)
                : ItemStack.EMPTY;
        renderRecipeRow(
                ctx, x, iconY, firstCost, bopsBesideTheItem, r.result(),
                mouseX, mouseY
        );
    }

    private static ItemStack bopStack(int count) {
        ItemStack bop = ItemsInit.BLOCK_OF_PROGRESS.get().getDefaultInstance();
        return Compat.copyWithCount(bop, count);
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
            ctx.renderItemAndDecorations(
                    secondCost, x + BOPS_BESIDE_ITEM_X, iconY + 2
            );
        }
        ctx.darkText("→", x + ARROW_X, iconY + 6);
        ctx.renderItemAndDecorations(output, x + OUTPUT_X, iconY + 2);
        // The icons are not slots, so they need their own tooltips.
        if (mouseInside(mouseX, mouseY, x + MARGIN, iconY + 2)) {
            showTooltip(Compat.getHoverName(input));
        } else if (!secondCost.isEmpty() && mouseInside(
                mouseX, mouseY, x + BOPS_BESIDE_ITEM_X, iconY + 2
        )) {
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
