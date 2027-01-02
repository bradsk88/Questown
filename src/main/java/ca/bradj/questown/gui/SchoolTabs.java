package ca.bradj.questown.gui;

import ca.bradj.questown.mc.Compat;
import com.google.common.collect.ImmutableList;
import net.minecraft.world.item.Items;

/**
 * A school's villager list's tab strip: one lectern tab, shown selected.
 * It is the screen's only tab, so a click on it does nothing.
 */
public final class SchoolTabs extends Tabs {

    public SchoolTabs() {
        super(tabs());
    }

    static ImmutableList<Tab> tabs() {
        return ImmutableList.of(new Tab(
                (rc, x, y) -> Compat.renderItemAndDecorations(
                        rc.gui(), Items.LECTERN.getDefaultInstance(),
                        x + 10, y + 7
                ),
                () -> {
                },
                "tooltips.school",
                true,
                false
        ));
    }
}
