package ca.bradj.questown.gui;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Quaternion;
import com.mojang.math.Vector3f;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.jetbrains.annotations.Nullable;

/**
 * The flag's gift tab icon: vanilla's chest model in its Christmas texture,
 * drawn all year as a 16 px GUI item in the chest item's pose. Vanilla's
 * chest item can't be drawn instead: it picks that texture by date.
 */
final class GiftTabIcon {

    private static final Quaternion CHEST_ITEM_GUI_ROTATION =
            new Quaternion(30, 45, 0, true);
    private static final float CHEST_ITEM_GUI_SCALE = 0.625f;
    private static final float CHEST_ITEM_FACING_DEGREES = 180;
    private static final float GUI_ITEM_SIZE = 16;
    private static final float GUI_ITEM_Z = 100;

    private static @Nullable ModelPart chest;

    private GiftTabIcon() {
    }

    static void draw(RenderContext rc, int x, int y) {
        rc.withPoseOnModelView(() -> drawOnModelView(x, y));
    }

    private static void drawOnModelView(int x, int y) {
        Minecraft mc = Minecraft.getInstance();
        PoseStack modelView = RenderSystem.getModelViewStack();
        modelView.pushPose();
        float half = GUI_ITEM_SIZE / 2;
        float z = GUI_ITEM_Z + mc.getItemRenderer().blitOffset;
        modelView.translate(x + half, y + half, z);
        modelView.scale(GUI_ITEM_SIZE, -GUI_ITEM_SIZE, GUI_ITEM_SIZE);
        RenderSystem.applyModelViewMatrix();
        MultiBufferSource.BufferSource buffers =
                mc.renderBuffers().bufferSource();
        VertexConsumer vertices = Sheets.CHEST_XMAS_LOCATION
                .buffer(buffers, RenderType::entityCutout);
        chestModel().render(chestItemPose(), vertices,
                LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
        buffers.endBatch();
        RenderSystem.enableDepthTest();
        modelView.popPose();
        RenderSystem.applyModelViewMatrix();
    }

    private static PoseStack chestItemPose() {
        PoseStack pose = new PoseStack();
        pose.mulPose(CHEST_ITEM_GUI_ROTATION);
        pose.scale(CHEST_ITEM_GUI_SCALE, CHEST_ITEM_GUI_SCALE,
                CHEST_ITEM_GUI_SCALE);
        pose.mulPose(Vector3f.YP.rotationDegrees(-CHEST_ITEM_FACING_DEGREES));
        pose.translate(-0.5, -0.5, -0.5);
        return pose;
    }

    private static ModelPart chestModel() {
        if (chest == null) {
            chest = Minecraft.getInstance().getEntityModels()
                    .bakeLayer(ModelLayers.CHEST);
        }
        return chest;
    }
}
