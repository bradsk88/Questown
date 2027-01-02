package ca.bradj.questown.gui;

import ca.bradj.questown.QT;
import ca.bradj.questown.core.init.items.ItemsInit;
import ca.bradj.questown.core.network.OpenFlagMenuMessage;
import ca.bradj.questown.core.network.QuestownNetwork;
import ca.bradj.questown.mc.Compat;
import ca.bradj.questown.mc.Util;
import com.google.common.collect.ImmutableList;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.world.item.Items;
import org.jetbrains.annotations.NotNull;

import javax.annotation.Nullable;
import java.util.Collection;
import java.util.Optional;
import java.util.function.Function;

public class FlagTabs extends Tabs implements SubUI {

    static final String GIFT_TAB_KEY = "tooltips.gift";

    public FlagTabs(
            @Nullable Runnable giftScreenFn,
            @Nullable Runnable questsScreenFn,
            @Nullable Runnable villagerScreenFn,
            @Nullable Runnable econScreenFn,
            @Nullable Runnable bopScreenFn,
            @Nullable Runnable craftingScreenFn,
            @Nullable Runnable settingsScreenFn,
            FlagTabsEmbedding.FlagInfo showBOPTab,
            @Nullable String activeTabKey
    ) {
        super(build(
                giftScreenFn, questsScreenFn, villagerScreenFn, econScreenFn,
                bopScreenFn, craftingScreenFn, settingsScreenFn, showBOPTab,
                activeTabKey
        ));
    }

    private static boolean isSelected(String titleKey, @Nullable String activeTabKey) {
        return activeTabKey != null && activeTabKey.equals(titleKey);
    }

    private static @NotNull ImmutableList<Tab> build(
            @Nullable Runnable giftScreenFn,
            @Nullable Runnable questsScreenFn,
            @Nullable Runnable villagerScreenFn,
            @Nullable Runnable econScreenFn,
            @Nullable Runnable bopScreenFn,
            @Nullable Runnable craftingScreenFn,
            @Nullable Runnable settingsScreenFn,
            FlagTabsEmbedding.FlagInfo fi,
            @Nullable String activeTabKey
    ) {
        ImmutableList.Builder<Tab> b = ImmutableList.builder();
        if (fi.showGiftTab()) {
            b.add(giftTab(giftScreenFn, activeTabKey));
        }
        if (fi.showVillagersTab()) {
            b.add(new Tab(
                    (rc, x, y) -> Compat.renderItemAndDecorations(rc.gui(), Items.PLAYER_HEAD.getDefaultInstance(), x + 10, y + 7),
                    setScreen(villagerScreenFn),
                    "tooltips.villagers",
                    isSelected("tooltips.villagers", activeTabKey),
                    fi.villagersTabAttention()
            ));
        }
        if (fi.showQuestsTab()) {
            b.add(new Tab(
                    (rc, x, y) -> Compat.renderItemAndDecorations(rc.gui(), Items.BOOK.getDefaultInstance(), x + 10, y + 7),
                    setScreen(questsScreenFn),
                    "tooltips.quests",
                    isSelected("tooltips.quests", activeTabKey),
                    fi.questsTabAttention()
            ));
        }
        if (fi.showEconTab()) {
            b.add(new Tab(
                    (rc, x, y) -> {
                        int txBefore = RenderSystem.getShaderTexture(0);
                        Util.blitTab(rc.gui(), x, y, 0);
                        RenderSystem.setShaderTexture(0, txBefore);
                    },
                    setScreen(econScreenFn),
                    "tooltips.economics",
                    isSelected("tooltips.economics", activeTabKey),
                    false
            ));
        }
        if (fi.showBlockOfProgressTab()) {
            b.add(new Tab(
                    (rc, x, y) -> RenderUtil.renderItemScaled(
                            rc.itemRenderer(),
                            0.8f,
                            ItemsInit.BLOCK_OF_PROGRESS.get().getDefaultInstance(),
                            x + 10,
                            y + 7
                    ),
                    setScreen(bopScreenFn),
                    "tooltips.blocks_of_progress",
                    isSelected("tooltips.blocks_of_progress", activeTabKey),
                    fi.bopTabAttention()
            ));
        }
        b.add(new Tab(
                (rc, x, y) -> Compat.renderItemAndDecorations(rc.gui(), Items.CRAFTING_TABLE.getDefaultInstance(), x + 10, y + 7),
                setScreen(craftingScreenFn),
                "tooltips.crafting",
                isSelected("tooltips.crafting", activeTabKey),
                false
        ));
        b.add(new Tab(
                (rc, x, y) -> Compat.renderItemAndDecorations(rc.gui(), Items.COMPARATOR.getDefaultInstance(), x + 10, y + 7),
                setScreen(settingsScreenFn),
                "tooltips.settings",
                isSelected("tooltips.settings", activeTabKey),
                false
        ));
        return b.build();
    }

    private static Tab giftTab(
            @Nullable Runnable giftScreenFn,
            @Nullable String activeTabKey
    ) {
        return new Tab(
                (rc, x, y) -> GiftTabIcon.draw(rc, x + 10, y + 7),
                setScreen(giftScreenFn),
                GIFT_TAB_KEY,
                isSelected(GIFT_TAB_KEY, activeTabKey),
                true
        );
    }

    private static Runnable setScreen(Runnable s) {
        if (s == null) {
            return () -> {
            };
        }
        return s;
    }

    public static Runnable makeOpenFn(
            FlagTabsEmbedding.FlagInfo fp,
            String type
    ) {
        Runnable fn = () -> {
            QT.LOGGER.info("[gui] flag menu request: {}", type);
            QuestownNetwork.sendToServer(new OpenFlagMenuMessage(fp, type));
        };
        return fn;
    }

    public static FlagTabs forMenu(FlagTabsEmbedding menu) {
        return forMenu(menu, null);
    }

    /** Like {@link #forMenu(FlagTabsEmbedding)}, with the open tab highlighted. */
    public static FlagTabs forMenu(FlagTabsEmbedding menu, @Nullable String activeTabKey) {
        Collection<String> enabledTabs = menu.getEnabledTabs();

        Function<String, Runnable> factory = typ -> {
            if (enabledTabs.contains(typ)) {
                return makeOpenFn(menu.getFlagInfo(), typ);
            }
            return null;
        };
        return new FlagTabs(
                factory.apply(OpenFlagMenuMessage.GIFT),
                factory.apply(OpenFlagMenuMessage.QUESTS),
                factory.apply(OpenFlagMenuMessage.VILLAGERS),
                factory.apply(OpenFlagMenuMessage.ECONOMICS),
                factory.apply(OpenFlagMenuMessage.BOP),
                factory.apply(OpenFlagMenuMessage.CRAFTING),
                factory.apply(OpenFlagMenuMessage.SETTINGS),
                menu.getFlagInfo(),
                activeTabKey
        );
    }

    public record TabDecision(String titleKey, boolean visible, boolean hasNotification) {}

    public static ImmutableList<TabDecision> computeTabDecisions(FlagTabsEmbedding.FlagInfo fi) {
        ImmutableList.Builder<TabDecision> b = ImmutableList.builder();
        boolean showGiftTab = fi.showGiftTab();
        b.add(new TabDecision(GIFT_TAB_KEY, showGiftTab, showGiftTab));
        b.add(new TabDecision("tooltips.villagers", fi.showVillagersTab(), fi.villagersTabAttention()));
        b.add(new TabDecision("tooltips.quests", fi.showQuestsTab(), fi.questsTabAttention()));
        b.add(new TabDecision("tooltips.economics", fi.showEconTab(), false));
        b.add(new TabDecision("tooltips.blocks_of_progress", fi.showBlockOfProgressTab(), fi.bopTabAttention()));
        b.add(new TabDecision("tooltips.crafting", true, false));
        b.add(new TabDecision("tooltips.settings", true, false));
        return b.build();
    }

    /**
     * The tab a flag click opens on. While the gift tab is shown, the gift
     * tab. Otherwise a full flag opens the Blocks of Progress tab, then the
     * first tab with a red dot, in the order villagers, Blocks of Progress,
     * quests; with no red dot, villagers.
     */
    static String initialFlagTab(
            boolean showGiftTab,
            boolean bopFull,
            boolean villagersTabAttention,
            boolean bopTabUnseen,
            boolean questsTabAttention
    ) {
        if (showGiftTab) {
            return OpenFlagMenuMessage.GIFT;
        }
        if (bopFull) {
            return OpenFlagMenuMessage.BOP;
        }
        if (villagersTabAttention) {
            return OpenFlagMenuMessage.VILLAGERS;
        }
        if (bopTabUnseen) {
            return OpenFlagMenuMessage.BOP;
        }
        if (questsTabAttention) {
            return OpenFlagMenuMessage.QUESTS;
        }
        return OpenFlagMenuMessage.VILLAGERS;
    }

    /**
     * {@link #initialFlagTab(boolean, boolean, boolean, boolean, boolean)}
     * for a flag's tab info. The Blocks of Progress dot only counts when
     * {@code preSelectBopTab} says so.
     */
    public static String initialFlagTab(
            FlagTabsEmbedding.FlagInfo info,
            boolean preSelectBopTab
    ) {
        return initialFlagTab(
                info.showGiftTab(),
                info.bopFull(),
                info.villagersTabAttention(),
                info.bopTabAttention() && preSelectBopTab,
                info.questsTabAttention()
        );
    }

    /**
     * The tab to open after a Block of Progress is taken: none while the
     * flag still holds some, since the open tab still has blocks to show,
     * and the flag's initial tab once it holds none.
     */
    public static Optional<String> tabAfterTake(
            int blocksLeft,
            FlagTabsEmbedding.FlagInfo info,
            boolean preSelectBopTab
    ) {
        if (blocksLeft > 0) {
            return Optional.empty();
        }
        return Optional.of(initialFlagTab(info, preSelectBopTab));
    }

    public static Collection<String> allExcept(String except) {
        ImmutableList<String> all = ImmutableList.of(
                OpenFlagMenuMessage.GIFT,
                OpenFlagMenuMessage.VILLAGERS,
                OpenFlagMenuMessage.QUESTS,
                OpenFlagMenuMessage.ECONOMICS,
                OpenFlagMenuMessage.BOP,
                OpenFlagMenuMessage.CRAFTING,
                OpenFlagMenuMessage.SETTINGS
        );
        return ImmutableList.copyOf(all.stream().filter(v -> !v.equals(except)).toList());
    }
}
