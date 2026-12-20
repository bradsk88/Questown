package ca.bradj.questown.loader.forge;

import ca.bradj.questown.Questown;
import ca.bradj.questown.core.Config;
import ca.bradj.questown.mc.Compat;
import ca.bradj.questown.mobs.visitor.VisitorMobEntity;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.AbstractIllager;
import net.minecraft.world.entity.monster.AbstractSkeleton;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.monster.ZombifiedPiglin;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;

@EventBusSubscriber(modid = Questown.MODID, bus = EventBusSubscriber.Bus.FORGE)
public class ForgeHostileMobEvents {

    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() || !(event.getEntity() instanceof Monster m) || !attacksVillagers(m)) {
            return;
        }
        if (!Compat.configGet(Config.HOSTILE_MOBS_TARGET_VILLAGERS).get()) {
            return;
        }
        // Priority 3 matches vanilla zombies hunting vanilla villagers.
        m.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(
                m, VisitorMobEntity.class, 10, true, false, e -> !((VisitorMobEntity) e).isAwayOnTrip()
        ));
    }

    // Neutral mobs (zombified piglins) and block-breakers (creepers) are left alone.
    private static boolean attacksVillagers(Monster m) {
        if (m instanceof ZombifiedPiglin) {
            return false;
        }
        return m instanceof Zombie || m instanceof AbstractSkeleton || m instanceof AbstractIllager;
    }
}
