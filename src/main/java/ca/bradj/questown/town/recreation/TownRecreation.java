package ca.bradj.questown.town.recreation;

import ca.bradj.questown.integration.RecreationWorkSpot;
import ca.bradj.questown.integration.jobs.UnsafeVillagerData;
import ca.bradj.questown.mc.Compat;
import ca.bradj.questown.mc.Util;
import ca.bradj.questown.mobs.visitor.VisitorMobEntity;
import ca.bradj.questown.town.PoseInPlace;
import ca.bradj.questown.town.interfaces.TownInterface;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** A villager's {@link RecreationContext}, read from its town. */
public final class TownRecreation implements RecreationContext {

    private final TownInterface town;
    private final UUID villager;
    private final ServerLevel level;

    private TownRecreation(TownInterface town, UUID villager) {
        this.town = town;
        this.villager = villager;
        this.level = town.getServerLevel();
    }

    public static RecreationContext of(TownInterface town, UUID villager) {
        if (town.getServerLevel() == null) {
            return RecreationContext.NONE;
        }
        return new TownRecreation(town, villager);
    }

    @Override
    public RecreationSites sites() {
        return RecreationSiteScanner.scan(
                level, town.getRoomHandle().getMatches(m -> true)
        );
    }

    @Override
    public long now() {
        return Util.getTick(level);
    }

    @Override
    public int random(int bound) {
        return Compat.getRandomInt(level, bound);
    }

    @Override
    public Set<BlockPos> claimedSeats() {
        Set<BlockPos> out = new HashSet<>();
        town.getVillagerHandle().entities().forEach(e -> {
            if (!(e instanceof VisitorMobEntity v)
                    || v.getUUID().equals(villager)) {
                return;
            }
            UnsafeVillagerData d = town.getVillagerHandle()
                    .getUnprotectedDataHandle(v.getVUID());
            BlockPos seat = RecreationWorkSpot.claimedSeat(d);
            if (seat != null) {
                out.add(seat);
            }
        });
        return out;
    }

    @Override
    public boolean isStillASeat(BlockPos pos) {
        return RecreationSiteScanner.isSeat(level, pos);
    }

    @Override
    public void sit(Seat seat) {
        town.getVillagerHandle().requestPose(
                villager,
                PoseInPlace.seated(
                        seat.pos(),
                        seat.sitterFeetY(),
                        seat.facing().toYRot(),
                        seat.approach()
                )
        );
    }

    @Override
    public void standUp() {
        town.getVillagerHandle().clearPoseRequests(villager);
    }
}
