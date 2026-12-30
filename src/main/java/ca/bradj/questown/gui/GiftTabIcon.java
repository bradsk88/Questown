package ca.bradj.questown.gui;

import ca.bradj.questown.mc.Util;
import com.google.common.collect.ImmutableList;
import net.minecraft.resources.ResourceLocation;

/**
 * The flag's gift tab icon: the front of vanilla's Christmas chest, drawn all
 * year. Chest model textures are stored upside down, so each face's rows are
 * drawn bottom row first.
 */
final class GiftTabIcon {

    private static final ResourceLocation TEXTURE =
            new ResourceLocation("textures/entity/chest/christmas.png");
    private static final int TEXTURE_SIZE = 64;

    private record Face(int u, int v, int width, int height, int dx, int dy) {
    }

    private static final Face BASE_FRONT = new Face(42, 33, 14, 10, 0, 4);
    private static final Face LID_FRONT = new Face(42, 14, 14, 5, 0, 0);
    private static final Face LATCH_FRONT = new Face(1, 1, 2, 4, 6, 3);
    private static final ImmutableList<Face> BACK_TO_FRONT =
            ImmutableList.of(BASE_FRONT, LID_FRONT, LATCH_FRONT);

    private GiftTabIcon() {
    }

    static void draw(RenderContext rc, int x, int y) {
        Util.blitState();
        for (Face face : BACK_TO_FRONT) {
            drawUpsideDown(rc, face, x + face.dx(), y + face.dy());
        }
    }

    private static void drawUpsideDown(RenderContext rc, Face f, int x, int y) {
        for (int row = 0; row < f.height(); row++) {
            int sourceRow = f.v() + f.height() - 1 - row;
            rc.blit(TEXTURE, x, y + row, f.u(), sourceRow, f.width(), 1,
                    TEXTURE_SIZE, TEXTURE_SIZE);
        }
    }
}
