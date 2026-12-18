package ca.bradj.questown.gui;

import ca.bradj.questown.mc.Compat;
import ca.bradj.questown.town.econ.NoMCEconomics;
import net.minecraft.network.chat.Component;

public record ItemEconomicsData(
        String ingredientKey,
        int timesNeeded
) implements NoMCEconomics.Needable {
    public static final int PERIOD_DAYS = 1;

    public static Component neededTooltip(Component itemName, int timesNeeded) {
        if (timesNeeded == 1) {
            return PERIOD_DAYS == 1
                    ? Compat.translatable("questown.menu.needs_once_in_past_day", itemName)
                    : Compat.translatable("questown.menu.needs_once_in_period", itemName, PERIOD_DAYS);
        }
        if (PERIOD_DAYS == 1) {
            return Compat.translatable("questown.menu.needs_in_past_day", itemName, timesNeeded);
        }
        return Compat.translatable("questown.menu.needs_in_period", itemName, timesNeeded, PERIOD_DAYS);
    }

    public static Component neededAllTimeTooltip(Component itemName, int timesNeeded) {
        if (timesNeeded == 1) {
            return Compat.translatable("questown.menu.needs_once_all_time", itemName);
        }
        return Compat.translatable("questown.menu.needs_all_time", itemName, timesNeeded);
    }
}
