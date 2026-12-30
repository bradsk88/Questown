package ca.bradj.questown.loader.forge;

import ca.bradj.questown.core.init.items.ItemsInit;
import ca.bradj.questown.core.network.OpenFlagMenuMessage;
import ca.bradj.questown.town.SchoolRooms;
import ca.bradj.questown.town.SchoolSessions;
import ca.bradj.questown.town.entity.TownFlagBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;

public class ItemsInteract {
    @SubscribeEvent
    public void onRightClickBlock_qii10(PlayerInteractEvent.RightClickBlock event) {
        if (!event.getSide().isServer() || !(event.getEntity() instanceof ServerPlayer sp)) {
            return;
        }
        if (!(event.getLevel() instanceof ServerLevel sl)) {
            return;
        }
        if (openSchoolVillagers(sl, sp, event.getPos())) {
            event.setCanceled(true);
            return;
        }
        boolean handled = ItemsInit.onInteractRightClick(
                sl, sp, event.getPos(), event.getItemStack()
        );
        if (handled) {
            event.setCanceled(true);
        }
    }

    /**
     * A school's lectern lists the town's villagers; their change tab offers
     * the school's profession.
     */
    private static boolean openSchoolVillagers(
            ServerLevel sl,
            ServerPlayer sp,
            BlockPos lecternPos
    ) {
        if (sp.isShiftKeyDown()) {
            return false;
        }
        if (!sl.getBlockState(lecternPos).is(Blocks.LECTERN)) {
            return false;
        }
        TownFlagBlockEntity town = SchoolRooms.townWithSchoolAt(sl, lecternPos);
        if (town == null) {
            return false;
        }
        SchoolSessions.start(sp.getUUID(), town.getUUID(), sl.getGameTime());
        town.menus.showUI(
                sp,
                OpenFlagMenuMessage.VILLAGERS,
                town.getInfo(),
                town.getBlocksOfProgress()
        );
        return true;
    }
}
