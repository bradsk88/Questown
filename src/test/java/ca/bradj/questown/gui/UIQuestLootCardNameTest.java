package ca.bradj.questown.gui;

import ca.bradj.questown.core.init.TagsInit;
import ca.bradj.questown.mc.Compat;
import ca.bradj.questown.town.quests.Quest;
import net.minecraft.SharedConstants;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** An ITEM or LOOT quest card's name: a tag is named the way its item icons are, an item by its own name. */
public class UIQuestLootCardNameTest {

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    public void loot_card_for_a_tag_uses_the_tags_icon_name() {
        ResourceLocation food = TagsInit.Items.VILLAGER_FOOD.location();
        String iconName = Ingredients.getName(Ingredient.of(TagsInit.Items.VILLAGER_FOOD)).getString();
        assertEquals(iconName, card(food, Quest.QuestType.LOOT).getName().getString());
    }

    @Test
    public void item_card_for_a_tag_uses_the_tags_icon_name() {
        ResourceLocation saplings = new ResourceLocation("minecraft", "saplings");
        String iconName = Ingredients.getName(Ingredient.of(Compat.itemTag(saplings))).getString();
        // Unit tests load no mod lang file, so the tag is named by its path in words.
        assertEquals("Saplings", iconName);
        assertEquals(iconName, UIQuest.lootName(saplings).getString());
    }

    @Test
    public void loot_card_for_an_item_uses_the_items_name() {
        assertEquals("Coal", card(Compat.getItemId(Items.COAL), Quest.QuestType.LOOT).getName().getString());
    }

    private static UIQuest card(ResourceLocation wanted, Quest.QuestType type) {
        return new UIQuest(
                UUID.randomUUID(),
                wanted,
                type,
                null,
                Quest.QuestStatus.ACTIVE,
                null,
                null,
                null,
                null,
                null
        );
    }
}
