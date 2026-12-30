package ca.bradj.questown.gui;

import ca.bradj.questown.mc.Compat;
import net.minecraft.network.chat.Component;

/** The words on the flag's gift tab. */
public final class GiftTabText {

    private GiftTabText() {
    }

    public static Component title() {
        return Compat.translatable("menu.flag_gift.title");
    }

    public static Component claimButton() {
        return Compat.translatable("menu.flag_gift.claim");
    }
}
