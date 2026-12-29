package ca.bradj.questown.items;

import ca.bradj.questown.town.entity.TownFlagBlockEntity;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;

/** Wand-on-campfire sleep lays the player on the ground by the fire, with no bed block. */
class CampfireGroundSleepTest {

    @BeforeAll
    static void init() {
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
    }

    @Test
    void sleepAtNight_placesNoBlockAndSleepsByTheFire() {
        BlockPos campfire = new BlockPos(0, 70, 0);
        ServerLevel level = CampfireSleepReentryTest.litCampfireInOpenAir(campfire);
        Mockito.when(level.isDay()).thenReturn(false);
        UUID uuid = UUID.randomUUID();
        ServerPlayer player = Mockito.mock(ServerPlayer.class);
        // Forge's default night check reads the field, not getLevel().
        player.level = level;
        Mockito.when(player.getLevel()).thenReturn(level);
        Mockito.when(player.isAlive()).thenReturn(true);
        Mockito.when(player.getUUID()).thenReturn(uuid);
        Mockito.when(player.getGameProfile()).thenReturn(new GameProfile(uuid, "Dev"));
        Mockito.when(player.position()).thenReturn(Vec3.atCenterOf(campfire).add(0, 0, -1));

        TownFlagBlockEntity flag = Mockito.mock(TownFlagBlockEntity.class);
        Mockito.when(flag.getBlockPos()).thenReturn(campfire.north(3));

        CampfireSleepHandler.beginCampfireSleep(player, level, campfire, flag);

        BlockPos spot = campfire.north(2);
        Mockito.verify(level, Mockito.never()).setBlock(any(BlockPos.class), any(BlockState.class), anyInt());
        Mockito.verify(player).startSleeping(spot);
        assertTrue(CampfireSleepHandler.isSleepingAt(uuid, spot));
        CampfireSleepHandler.onWake(player);
    }
}
