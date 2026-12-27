package ca.bradj.questown.blocks;

import ca.bradj.questown.items.TownWand;
import ca.bradj.questown.mc.Compat;
import ca.bradj.questown.mc.CompatBlockColor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A flat seat for villagers on downtime. The white line is on the {@link #FACING} edge, and a seated villager's
 * feet point at it. Right-clicking it with the town wand turns it a quarter clockwise.
 */
public class SeatingMarkerBlock extends HorizontalDirectionalBlock {
    public static final String ID = "seating_marker_block";
    protected static final VoxelShape SHAPE = Block.box(0.0D, 0.0D, 0.0D, 16.0D, 1.0D, 16.0D);

    public SeatingMarkerBlock() {
        super(Compat.blockProps(CompatBlockColor.COLOR_BROWN).noCollission());
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(FACING);
    }

    /** The line goes on the far edge, so a villager sits facing the way the player looked. */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        if (ctx.getLevel() instanceof net.minecraft.server.level.ServerLevel sl) {
            ca.bradj.questown.town.entity.TownFlagBlockEntity town = townFor(sl, ctx.getItemInHand(), ctx.getClickedPos());
            if (town != null) {
                town.registerSeatMarker(ctx.getClickedPos());
            }
        }
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection());
    }

    /**
     * The town a placed marker seats villagers for, wherever it is: the flag it was crafted at, else the
     * nearest flag within its door search radius. Null for none: it then seats villagers only inside a room.
     */
    private static @org.jetbrains.annotations.Nullable ca.bradj.questown.town.entity.TownFlagBlockEntity townFor(
            net.minecraft.server.level.ServerLevel sl, net.minecraft.world.item.ItemStack item, BlockPos pos
    ) {
        // A /give or re-placed marker has no stamp; that is normal here, so skip the parent lookup's error log.
        ca.bradj.questown.town.entity.TownFlagBlockEntity parent = Compat.itemDataTag(item).isEmpty()
                ? null
                : TownFlagBlock.GetParentFromNBT(sl, item);
        if (parent != null) {
            return parent;
        }
        int r = ca.bradj.questown.core.Config.DOOR_SEARCH_RADIUS.get();
        ca.bradj.questown.town.entity.TownFlagBlockEntity best = null;
        double bestDist = (double) r * r;
        for (ca.bradj.questown.town.entity.TownFlagBlockEntity f : ca.bradj.questown.town.entity.TownFlags.all()) {
            BlockPos fp = f.getBlockPos();
            double dx = fp.getX() - pos.getX(), dz = fp.getZ() - pos.getZ();
            double d = dx * dx + dz * dz;
            if (d <= bestDist) {
                best = f;
                bestDist = d;
            }
        }
        return best;
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        // Turning it with the wand keeps the block; only removing it forgets the seat.
        if (!state.is(newState.getBlock()) && !level.isClientSide()) {
            for (ca.bradj.questown.town.entity.TownFlagBlockEntity f : ca.bradj.questown.town.entity.TownFlags.all()) {
                f.removeSeatMarker(pos);
            }
        }
        super.onRemove(state, level, pos, newState, isMoving);
    }

    @Override
    public InteractionResult use(
            BlockState state,
            Level level,
            BlockPos pos,
            Player player,
            InteractionHand hand,
            BlockHitResult hit
    ) {
        if (!(player.getItemInHand(hand).getItem() instanceof TownWand)) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide()) {
            level.setBlockAndUpdate(pos, rotated(state));
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    public static BlockState rotated(BlockState state) {
        return state.setValue(FACING, state.getValue(FACING).getClockWise());
    }

    @Override
    public boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return true;
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        // A player who hid seating markers (the flag's Settings tab) sees nothing here; the outline and the seat stay.
        return ca.bradj.questown.core.ClientConfig.seatingMarkersHidden() ? RenderShape.INVISIBLE : RenderShape.MODEL;
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPE;
    }
}
