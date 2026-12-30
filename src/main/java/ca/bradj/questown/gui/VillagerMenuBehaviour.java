package ca.bradj.questown.gui;

import net.minecraft.network.FriendlyByteBuf;

/** How a villager's menus behave: whether they show the villager tabs, and what the change-profession tab offers. */
public record VillagerMenuBehaviour(
        boolean showsVillagerTabs,
        ProfessionChoices professionChoices
) {

    public static final VillagerMenuBehaviour DEFAULT =
            new VillagerMenuBehaviour(true, ProfessionChoices.STARTERS);

    public void write(FriendlyByteBuf buf) {
        buf.writeBoolean(showsVillagerTabs);
        buf.writeEnum(professionChoices);
    }

    public static VillagerMenuBehaviour read(FriendlyByteBuf buf) {
        return new VillagerMenuBehaviour(
                buf.readBoolean(),
                buf.readEnum(ProfessionChoices.class)
        );
    }
}
