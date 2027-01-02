package ca.bradj.questown.items;

import net.minecraft.world.item.Item;

/** Villagers eat this half meal through their food tags. Players cannot eat it. */
public class VillagerSnack extends Item {
    public static final String ITEM_ID = "villager_snack";

    public VillagerSnack() {
        super(new Item.Properties());
    }
}
