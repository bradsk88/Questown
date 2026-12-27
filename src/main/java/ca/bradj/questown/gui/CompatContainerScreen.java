package ca.bradj.questown.gui;

import ca.bradj.questown.mc.Compat;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;

import java.util.ArrayList;
import java.util.List;

/**
 * Base for questown's {@link AbstractContainerScreen} leaves. Owns the version-bound render entry
 * points (the 1.20.6 {@code render}/{@code renderBg}/{@code renderLabels}/{@code renderBackground}
 * overrides) so a leaf expresses the version-neutral draw order via {@link #renderPrologue},
 * {@link #renderBgContent}, {@link #renderLabelsContent} and {@link #renderScreenContent}, and its
 * {@link #showTooltip} surface, without naming the render-argument type.
 *
 * Render order (mirrors the 1.20.6 {@link AbstractContainerScreen#render} chain):
 * {@code renderPrologue} → {@code super.render} (which calls {@code renderBackground} →
 * {@code renderBgContent}, then the widgets, the slots and {@code renderLabelsContent}) →
 * {@code renderScreenContent}.
 */
public abstract class CompatContainerScreen<T extends AbstractContainerMenu> extends AbstractContainerScreen<T> {

    // Wrapped when drawn, once the cursor position is known.
    private List<Component> pendingTooltipText;

    protected CompatContainerScreen(
            T menu,
            Inventory playerInventory,
            Component title
    ) {
        super(menu, playerInventory, title);
    }

    @Override
    public final void render(GuiGraphics gui, int mouseX, int mouseY, float partialTicks) {
        this.pendingTooltipText = null;
        this.renderPrologue(this.renderContext(gui), mouseX, mouseY, partialTicks);
        super.render(gui, mouseX, mouseY, partialTicks);
        this.renderScreenContent(this.renderContext(gui), mouseX, mouseY, partialTicks);
        if (this.pendingTooltipText != null) {
            int lineWidth = TooltipFit.maxLineWidth(this.width, mouseX);
            List<FormattedCharSequence> lines = new ArrayList<>();
            for (Component c : this.pendingTooltipText) {
                lines.addAll(this.font.split(c, lineWidth));
            }
            this.setTooltipForNextRenderPass(lines);
        }
    }

    @Override
    protected void renderBg(GuiGraphics gui, float partialTicks, int mouseX, int mouseY) {
        this.renderBgContent(this.renderContext(gui), partialTicks, mouseX, mouseY);
    }

    // 1.19.2 parity: the golden container screens draw the blurred world behind the
    // window (1.19.2 Screen.renderBackground -> renderBlurredBackground when a level
    // is present) plus their own window background. The vanilla 1.20.6
    // renderBackground instead fills the canvas with an opaque gray gradient
    // (renderTransparentBackground), which neither matches the golden nor leaves the
    // world visible - so skip that fill and blur instead. Screens that truly want
    // the flat gray surface (the two *ConfirmScreen) keep their own override, which
    // matches their golden equivalents.
    @Override
    public void renderBackground(GuiGraphics gui, int mouseX, int mouseY, float partialTicks) {
        this.renderBlurredBackground(partialTicks);
        this.renderBg(gui, partialTicks, mouseX, mouseY);
    }

    @Override
    protected void renderLabels(GuiGraphics gui, int mouseX, int mouseY) {
        this.renderLabelsContent(this.renderContext(gui), mouseX, mouseY);
    }

    // -- version-neutral hooks (leaves override these, not the PoseStack-taking methods)
    protected void renderPrologue(RenderContext ctx, int mouseX, int mouseY, float partialTicks) { }

    protected void renderBgContent(RenderContext ctx, float partialTicks, int mouseX, int mouseY) { }

    protected void renderLabelsContent(RenderContext ctx, int mouseX, int mouseY) { }

    protected void renderScreenContent(RenderContext ctx, int mouseX, int mouseY, float partialTicks) { }

    // -- tooltip surface (see CompatScreen.showTooltip)
    protected void showTooltip(Component tooltip) {
        this.showTooltipText(List.of(tooltip));
    }

    /** Each component is wrapped to fit beside the cursor (see {@link TooltipFit}). */
    protected void showTooltipText(List<Component> lines) {
        this.pendingTooltipText = lines;
    }

    protected RenderContext renderContext(GuiGraphics gui) {
        return new RenderContext(this.font, Compat.itemRenderer(), gui);
    }
}
