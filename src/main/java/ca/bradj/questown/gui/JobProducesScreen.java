package ca.bradj.questown.gui;

import ca.bradj.questown.mc.Compat;
import ca.bradj.questown.mc.IconButton;
import com.google.common.collect.ImmutableList;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.crafting.Ingredient;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Everything a job is known to produce, laid out like {@link AddWorkScreen}'s
 * grid but with nothing to click: the job card's "…" opens it, and closing
 * it goes back to the card.
 */
public class JobProducesScreen extends CompatScreen implements ScrollableScreen {
    private static final int backgroundWidth = 176;
    private static final int backgroundHeight = 166;
    private static final int borderPadding = 6;

    private static final int buttonWidth = 13;
    private static final int buttonHeight = 13;

    private static final int PAGE_PADDING = 10;
    private static final int TITLE_LINE_HEIGHT = 9;

    private static final int GRID_COLUMNS = 8;
    private static final int GRID_ROWS = 7;
    private static final int SLOTS_PER_PAGE = GRID_COLUMNS * GRID_ROWS;

    private final @Nullable Screen parent;
    private final List<Ingredient> produces;
    private final NineSlice background;
    private final IconButton nextPage;
    private final IconButton previousPage;

    private int currentPage = 0;

    public JobProducesScreen(
            @Nullable Screen parent,
            Component jobName,
            List<Ingredient> produces
    ) {
        super(Compat.translatable("menu.job_produces.title", jobName));
        this.parent = parent;
        this.produces = ImmutableList.copyOf(produces);
        this.background = GuiArt.getRecipeGuiBackground();
        this.nextPage = GuiArt.iconButton(
                0, 0, buttonWidth, buttonHeight, GuiArt.getArrowNext(),
                b -> nextPage()
        );
        this.previousPage = GuiArt.iconButton(
                0, 0, buttonWidth, buttonHeight, GuiArt.getArrowPrevious(),
                b -> previousPage()
        );
    }

    private int totalPages() {
        return Pages.count(produces.size(), SLOTS_PER_PAGE);
    }

    private boolean hasMoreThanOnePage() {
        return totalPages() > 1;
    }

    private int panelLeft() {
        return (this.width - backgroundWidth) / 2;
    }

    private int panelTop() {
        return (this.height - backgroundHeight) / 2;
    }

    @Override
    protected void init() {
        super.init();
        int pageStringY = panelTop() + borderPadding;
        this.previousPage.setX(panelLeft() + borderPadding);
        this.previousPage.setY(pageStringY);
        this.nextPage.setX(panelLeft() + backgroundWidth - buttonWidth - borderPadding);
        this.nextPage.setY(pageStringY);
        if (hasMoreThanOnePage()) {
            this.addRenderableWidget(this.previousPage);
            this.addRenderableWidget(this.nextPage);
        }
    }

    @Override
    protected void renderScreenSurface(
            RenderContext ctx,
            int mouseX,
            int mouseY,
            float partialTicks
    ) {
        this.background.draw(
                ctx, panelLeft(), panelTop(), backgroundWidth, backgroundHeight
        );
    }

    @Override
    protected void renderScreenContent(
            RenderContext ctx,
            int mouseX,
            int mouseY,
            float partialTicks
    ) {
        if (hasMoreThanOnePage()) {
            renderPageNum(ctx, panelLeft());
        }
        int x = panelLeft() + PAGE_PADDING;
        int y = panelTop() + (3 * PAGE_PADDING);
        int extraTitleHeight = renderWrappedTitle(ctx, x, y);
        renderProducesGrid(ctx, x, y + extraTitleHeight, mouseX, mouseY);
    }

    private int renderWrappedTitle(RenderContext ctx, int x, int y) {
        List<FormattedCharSequence> lines = ctx.split(
                this.title, backgroundWidth - 3 * PAGE_PADDING
        );
        for (int i = 0; i < lines.size(); i++) {
            int lineY = y - 10 + i * TITLE_LINE_HEIGHT;
            ctx.darkText(lines.get(i), x + PAGE_PADDING, lineY);
        }
        return (lines.size() - 1) * TITLE_LINE_HEIGHT;
    }

    private void renderProducesGrid(
            RenderContext ctx,
            int x,
            int y,
            int mouseX,
            int mouseY
    ) {
        List<Ingredient> page =
                Pages.slice(produces, currentPage, SLOTS_PER_PAGE);
        for (int i = 0; i < page.size(); i++) {
            int iconX = x + 8 + (i % GRID_COLUMNS) * 18;
            int iconY = y + (i / GRID_COLUMNS) * 16 + 1;
            renderIcon(ctx, page.get(i), iconX, iconY, mouseX, mouseY);
        }
    }

    private void renderIcon(
            RenderContext ctx,
            Ingredient ing,
            int iconX,
            int iconY,
            int mouseX,
            int mouseY
    ) {
        Ingredients.render(ctx, ing, iconX, iconY);
        if (!isOverIcon(mouseX, mouseY, iconX, iconY)) {
            return;
        }
        ctx.fill(iconX, iconY, iconX + 16, iconY + 16, 0x80FFFFFF);
        this.showTooltip(Ingredients.getName(ing));
    }

    private static boolean isOverIcon(
            int mouseX,
            int mouseY,
            int iconX,
            int iconY
    ) {
        return mouseX >= iconX && mouseX < iconX + 16
                && mouseY >= iconY - 1 && mouseY < iconY + 16;
    }

    private void renderPageNum(
            RenderContext ctx,
            int x
    ) {
        ctx.fill(
                x + borderPadding + buttonWidth,
                nextPage.getY(),
                x + backgroundWidth - borderPadding - buttonWidth,
                nextPage.getY() + buttonHeight,
                0x30000000
        );
        String pageString = "Page " + (currentPage + 1) + " / " + totalPages();
        GuiRect pageArea =
                GuiRect.union(previousPage.getArea(), nextPage.getArea());
        GuiRect textArea =
                GuiRect.centerTextArea(pageArea, this.font, pageString);
        ctx.lightText(pageString, textArea.getX(), textArea.getY());
    }

    private void nextPage() {
        if (currentPage < totalPages() - 1) {
            currentPage++;
        }
    }

    private void previousPage() {
        if (currentPage > 0) {
            currentPage--;
        }
    }

    @Override
    public boolean mouseScrolled(
            double scrollX,
            double scrollY,
            double scrollDelta
    ) {
        if (scrollDelta < 0) {
            this.nextPage();
            return true;
        }
        if (scrollDelta > 0) {
            this.previousPage();
            return true;
        }
        return false;
    }

    @Override
    public void onClose() {
        if (this.minecraft != null && parent != null) {
            this.minecraft.setScreen(parent);
            return;
        }
        super.onClose();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
