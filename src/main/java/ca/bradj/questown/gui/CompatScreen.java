package ca.bradj.questown.gui;

import ca.bradj.questown.mc.Compat;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.ArrayList;
import java.util.List;

/**
 * Base for questown's plain {@link Screen} leaves. Owns the version-bound render entry points, so
 * a leaf draws through {@link #renderPrologue}, {@link #renderScreenSurface},
 * {@link #renderScreenContent} and {@link #showTooltip} without naming the render-argument type.
 *
 * Render order:
 * {@code renderPrologue} → {@code renderBackground} (the dimmed world, for every leaf) →
 * {@code renderScreenSurface} → {@code super.render} (the renderable widgets) →
 * {@code renderScreenContent}.
 */
public abstract class CompatScreen extends Screen {

    // 1.19.2 has no setTooltipForNextRenderPass: the tooltip a leaf asks for this frame is drawn
    // after the content.
    private List<? extends FormattedCharSequence> pendingTooltip;
    // Wrapped when drawn, once the cursor position is known.
    private List<Component> pendingTooltipText;

    protected CompatScreen(Component title) {
        super(title);
    }

    @Override
    public final void render(PoseStack gui, int mouseX, int mouseY, float partialTicks) {
        RenderContext ctx = this.renderContext(gui);
        this.pendingTooltip = null;
        this.pendingTooltipText = null;
        this.renderPrologue(ctx, mouseX, mouseY, partialTicks);
        // 1.19.2's Screen.render leaves the dimmed world to the screen: every leaf gets it here.
        this.renderBackground(gui);
        this.renderScreenSurface(ctx, mouseX, mouseY, partialTicks);
        super.render(gui, mouseX, mouseY, partialTicks);
        this.renderScreenContent(ctx, mouseX, mouseY, partialTicks);
        if (this.pendingTooltipText != null) {
            int lineWidth = TooltipFit.maxLineWidth(this.width, mouseX);
            List<FormattedCharSequence> lines = new ArrayList<>();
            for (Component c : this.pendingTooltipText) {
                lines.addAll(this.font.split(c, lineWidth));
            }
            this.pendingTooltip = lines;
        }
        if (this.pendingTooltip != null) {
            this.renderTooltip(gui, this.pendingTooltip, mouseX, mouseY);
        }
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (super.keyPressed(keyCode, scanCode, modifiers)) {
            return true;
        }
        if (this.minecraft == null || !this.minecraft.options.keyInventory.matches(keyCode, scanCode)) {
            return false;
        }
        this.onClose();
        return true;
    }

    // -- version-neutral hooks (leaves override these, not the PoseStack-taking methods)
    protected void renderPrologue(RenderContext ctx, int mouseX, int mouseY, float partialTicks) { }

    protected void renderScreenSurface(RenderContext ctx, int mouseX, int mouseY, float partialTicks) { }

    protected void renderScreenContent(RenderContext ctx, int mouseX, int mouseY, float partialTicks) { }

    protected void showTooltip(Component tooltip) {
        this.showTooltipText(List.of(tooltip));
    }

    /** Each component is wrapped to fit beside the cursor (see {@link TooltipFit}). */
    protected void showTooltipText(List<Component> lines) {
        this.pendingTooltipText = lines;
    }

    protected void showTooltip(List<FormattedCharSequence> lines) {
        this.pendingTooltip = lines;
    }

    protected RenderContext renderContext(PoseStack gui) {
        return new RenderContext(this.font, Compat.itemRenderer(), gui);
    }
}
