package ca.bradj.questown.loader.forge;

import ca.bradj.questown.core.init.items.ItemsInit;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;

public class ItemsInteract {
    @SubscribeEvent
    public void onRightClickBlock_qii10(PlayerInteractEvent.RightClickBlock event) {
        if (!event.getSide().isServer() || !(event.getEntity() instanceof ServerPlayer sp)) {
            return;
        }
        if (event.getLevel() instanceof net.minecraft.server.level.ServerLevel sl
                && !sp.isShiftKeyDown()
                && sl.getBlockState(event.getPos()).is(net.minecraft.world.level.block.Blocks.LECTERN)) {
            // A school's lectern lists the town's villagers; their change tab offers the school's profession.
            ca.bradj.questown.town.entity.TownFlagBlockEntity town = ca.bradj.questown.town.SchoolRooms.townWithSchoolAt(event.getPos());
            if (town != null) {
                ca.bradj.questown.town.SchoolSessions.start(sp.getUUID(), sl.getGameTime());
                town.menus.showUI(sp, ca.bradj.questown.core.network.OpenFlagMenuMessage.VILLAGERS, town.getInfo(), town.getBlocksOfProgress());
                event.setCanceled(true);
                return;
            }
        }
        if (event.getLevel() instanceof net.minecraft.server.level.ServerLevel sl
                && ItemsInit.onInteractRightClick(sl, sp, event.getPos(), event.getItemStack())) {
            event.setCanceled(true);
        }
    }
}
