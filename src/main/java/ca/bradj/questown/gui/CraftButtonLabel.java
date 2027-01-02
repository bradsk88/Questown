package ca.bradj.questown.gui;

import ca.bradj.questown.mc.Compat;
import net.minecraft.network.chat.Component;

/** The Craft button's label, naming the Blocks of Progress it spends. */
final class CraftButtonLabel {

    private CraftButtonLabel() {
    }

    static Component forBopCost(int blocksOfProgress) {
        if (blocksOfProgress <= 0) {
            return Compat.translatable("menu.flag_crafting.craft");
        }
        return Compat.translatable(
                "menu.flag_crafting.craft_for_bops", blocksOfProgress
        );
    }
}
