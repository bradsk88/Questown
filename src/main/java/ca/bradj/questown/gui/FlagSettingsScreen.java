package ca.bradj.questown.gui;

import ca.bradj.questown.blocks.FlagPhase;
import ca.bradj.questown.blocks.TownFlagBlock;
import ca.bradj.questown.core.ClientConfig;
import ca.bradj.questown.core.Coordinate;
import ca.bradj.questown.core.network.BeginTownRelocationMessage;
import ca.bradj.questown.core.network.CancelTownShutdownMessage;
import ca.bradj.questown.core.network.QuestownNetwork;
import ca.bradj.questown.core.network.SetFlagNotificationsMessage;
import ca.bradj.questown.mc.Compat;
import com.google.common.collect.ImmutableList;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/** The flag's Settings tab: per-player toggles and moving the town. */
public class FlagSettingsScreen extends CompatContainerScreen<FlagSettingsMenu> {
    private static final int backgroundWidth = 176;
    private static final int MARGIN = 12;
    private static final int TEXT_WIDTH = backgroundWidth - 2 * MARGIN;
    private static final int BLOCK_PAD = 6;
    private static final int BTN_HEIGHT = 20;

    private final FlagTabs tabs;
    private final NineSlice background;
    private final BlockPos flagPos;
    private final boolean showMove;
    private final boolean shuttingDown;
    private final int notifyPlayers;
    private boolean notificationsOn;

    private int panelHeight;
    private int titleY;
    private int notifyButtonY;
    private int seatingMarkersButtonY;
    private int moveButtonY;
    private int moveHintY;
    private boolean moveArmed;

    public FlagSettingsScreen(
            FlagSettingsMenu menu,
            Inventory playerInv,
            Component title
    ) {
        super(menu, playerInv, title);
        super.imageWidth = 256;
        super.imageHeight = 220;
        this.background = GuiArt.getRecipeGuiBackground();
        this.tabs = FlagTabs.forMenu(menu, "tooltips.settings");
        this.flagPos = menu.getFlagInfo().flagPos();
        // Moving needs at least one villager. While the town is packing, offer to cancel.
        this.shuttingDown = isShuttingDown(flagPos);
        this.showMove = menu.getFlagInfo().showVillagersTab() || shuttingDown;
        this.notificationsOn = menu.getNotificationSettings().on();
        this.notifyPlayers = menu.getNotificationSettings().notifyPlayers();
    }

    private Component notifyLabel() {
        if (notificationsOn) {
            return Compat.translatable("menu.flag_settings.notifications.on");
        }
        return Compat.translatable("menu.flag_settings.notifications.off");
    }

    private static Component seatingMarkersLabel() {
        if (ClientConfig.seatingMarkersHidden()) {
            return Compat.translatable(
                    "menu.flag_settings.seating_markers.hidden"
            );
        }
        return Compat.translatable("menu.flag_settings.seating_markers.shown");
    }

    private static Component seatingMarkersDesc() {
        return Compat.translatable("menu.flag_settings.seating_markers_desc");
    }

    private static Component moveNeedsVillager() {
        return Compat.translatable("menu.flag_settings.move_needs_villager");
    }

    private Component notifyDesc() {
        return Compat.translatable(
                "menu.flag_settings.notifications_desc", notifyPlayers
        );
    }

    private Component title() {
        return Compat.translatable("menu.flag_settings.title");
    }

    private Component moveDesc() {
        if (shuttingDown) {
            return Compat.translatable("menu.flag_crafting.cancel_moving_desc");
        }
        return Compat.translatable("menu.flag_crafting.begin_moving_desc");
    }

    private static boolean isShuttingDown(BlockPos flagPos) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            return false;
        }
        BlockState state = level.getBlockState(flagPos);
        return state.hasProperty(TownFlagBlock.PHASE) && state.getValue(TownFlagBlock.PHASE) == FlagPhase.SHUTTING_DOWN;
    }

    private int wrappedHeight(Component text) {
        return Compat.splitText(font, text, TEXT_WIDTH).size() * (int) (font.lineHeight * 1.5);
    }

    private void computeLayout() {
        int y = 8;
        titleY = y;
        y += wrappedHeight(title()) + BLOCK_PAD;
        notifyButtonY = y;
        y += BTN_HEIGHT + BLOCK_PAD;
        seatingMarkersButtonY = y;
        y += BTN_HEIGHT + BLOCK_PAD;
        if (showMove) {
            moveButtonY = y;
            y += BTN_HEIGHT + 8;
        } else {
            moveHintY = y;
            y += wrappedHeight(moveNeedsVillager()) + 8;
        }
        panelHeight = y;
    }

    @Override
    protected void init() {
        super.init();
        computeLayout();
        int bgX = (this.width - backgroundWidth) / 2;
        int bgY = (this.height - panelHeight) / 2;
        addNotificationsButton(bgX, bgY);
        addSeatingMarkersButton(bgX, bgY);
        if (!showMove) {
            return;
        }
        moveArmed = false;
        this.addRenderableWidget(Compat.button(
                Compat.translatable(shuttingDown ? "menu.flag_crafting.cancel_moving" : "menu.flag_crafting.begin_moving"),
                shuttingDown ? this::onCancelMoving : this::onBeginMoving,
                bgX + MARGIN, bgY + moveButtonY, TEXT_WIDTH, BTN_HEIGHT
        ));
    }

    private void addNotificationsButton(int bgX, int bgY) {
        this.addRenderableWidget(Compat.button(
                notifyLabel(), this::onToggleNotifications,
                bgX + MARGIN, bgY + notifyButtonY, TEXT_WIDTH, BTN_HEIGHT
        ));
    }

    private void addSeatingMarkersButton(int bgX, int bgY) {
        this.addRenderableWidget(Compat.button(
                seatingMarkersLabel(), this::onToggleSeatingMarkers,
                bgX + MARGIN, bgY + seatingMarkersButtonY,
                TEXT_WIDTH, BTN_HEIGHT
        ));
    }

    private void onToggleNotifications(Button btn) {
        notificationsOn = !notificationsOn;
        btn.setMessage(notifyLabel());
        QuestownNetwork.sendToServer(
                new SetFlagNotificationsMessage(flagPos, notificationsOn)
        );
    }

    // Only this player's view changes, so one click, with no confirm as
    // moving has. The render shape is baked into the chunk meshes, so they
    // must rebuild before the change shows.
    private void onToggleSeatingMarkers(Button btn) {
        ClientConfig.setSeatingMarkersHidden(
                !ClientConfig.seatingMarkersHidden()
        );
        btn.setMessage(seatingMarkersLabel());
        Minecraft.getInstance().levelRenderer.allChanged();
    }

    // Moving the town can't be undone, so the first click only asks.
    private void onBeginMoving(Button btn) {
        if (!moveArmed) {
            moveArmed = true;
            btn.setMessage(Compat.translatable("menu.flag_crafting.begin_moving.confirm"));
            return;
        }
        QuestownNetwork.sendToServer(new BeginTownRelocationMessage(flagPos));
        this.onClose();
    }

    // Cancelling is safe, so one click.
    private void onCancelMoving(Button btn) {
        btn.active = false;
        QuestownNetwork.sendToServer(new CancelTownShutdownMessage(flagPos));
        this.onClose();
    }

    @Override
    protected void renderScreenContent(RenderContext ctx, int mouseX, int mouseY, float partialTicks) {
        int bgX = (this.width - backgroundWidth) / 2;
        int bgY = (this.height - panelHeight) / 2;
        ctx.darkTextWrap(new Coordinate(bgX + MARGIN, bgY + titleY), TEXT_WIDTH, title());
        int x = bgX + MARGIN;
        if (isOverButton(mouseX, mouseY, x, bgY + notifyButtonY)) {
            showTooltip(notifyDesc());
        }
        if (isOverButton(mouseX, mouseY, x, bgY + seatingMarkersButtonY)) {
            showTooltip(seatingMarkersDesc());
        }
        if (!showMove) {
            ctx.darkTextWrap(new Coordinate(x, bgY + moveHintY), TEXT_WIDTH,
                    moveNeedsVillager());
            return;
        }
        if (isOverButton(mouseX, mouseY, x, bgY + moveButtonY)) {
            showTooltip(moveDesc());
        }
    }

    private static boolean isOverButton(
            int mouseX,
            int mouseY,
            int x,
            int y
    ) {
        return mouseX >= x && mouseX < x + TEXT_WIDTH
                && mouseY >= y && mouseY < y + BTN_HEIGHT;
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
