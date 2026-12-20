package ca.bradj.questown.mc;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.components.toasts.Toast;
import net.minecraft.client.gui.components.toasts.ToastComponent;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** An advancement-style toast whose header reads "Path started" instead of "Goal Reached!". */
public class PathStartedToast implements Toast {

    public static final String HEADER_KEY = "toast.questown.path_started";
    private static final long DISPLAY_MS = 5000L;

    private final Component name;
    private final ItemStack icon;

    public PathStartedToast(Component name, ItemStack icon) {
        this.name = name;
        this.icon = icon;
    }

    @Override
    public Visibility render(PoseStack poseStack, ToastComponent toasts, long timeSinceLastVisible) {
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderTexture(0, TEXTURE);
        RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
        toasts.blit(poseStack, 0, 0, 0, 0, this.width(), this.height());
        toasts.getMinecraft().font.draw(poseStack, Compat.translatable(HEADER_KEY), 30f, 7f, 0xFFFF00 | 0xFF000000);
        toasts.getMinecraft().font.draw(poseStack, name, 30f, 18f, 0xFFFFFFFF);
        toasts.getMinecraft().getItemRenderer().renderAndDecorateFakeItem(icon, 8, 8);
        return timeSinceLastVisible >= DISPLAY_MS ? Visibility.HIDE : Visibility.SHOW;
    }
}
