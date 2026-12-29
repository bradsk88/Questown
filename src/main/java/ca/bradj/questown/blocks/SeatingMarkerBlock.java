package ca.bradj.questown.blocks;

import ca.bradj.questown.core.Config;
import ca.bradj.questown.items.TownWand;
import ca.bradj.questown.mc.Compat;
import ca.bradj.questown.mc.CompatBlockColor;
import ca.bradj.questown.town.entity.TownFlagBlockEntity;
import ca.bradj.questown.town.entity.TownFlags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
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

import java.util.Comparator;
import java.util.Optional;

/**
 * A flat seat for villagers on downtime. The white line is on the
 * {@link #FACING} edge, and a seated villager's feet point at it.
 * Right-clicking it with a {@link TownWand} turns it a quarter clockwise.
 */
public class SeatingMarkerBlock extends HorizontalDirectionalBlock {
    public static final String ID = "seating_marker_block";
    private static final VoxelShape SHAPE = Block.box(
            0.0D, 0.0D, 0.0D, 16.0D, 1.0D, 16.0D
    );

    public SeatingMarkerBlock() {
        super(Compat.blockProps(CompatBlockColor.COLOR_BROWN).noCollission());
        registerDefaultState(
                stateDefinition.any().setValue(FACING, Direction.NORTH)
        );
    }

    @Override
    protected void createBlockStateDefinition(
            StateDefinition.Builder<Block, BlockState> b
    ) {
        b.add(FACING);
    }

    /**
     * The line goes on the far edge, so a villager sits facing the way the
     * player looked.
     */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        if (ctx.getLevel() instanceof ServerLevel sl) {
            BlockPos pos = ctx.getClickedPos();
            townFor(sl, ctx.getItemInHand(), pos)
                    .ifPresent(town -> town.registerSeatMarker(pos));
        }
        Direction looking = ctx.getHorizontalDirection();
        return defaultBlockState().setValue(FACING, looking);
    }

    /**
     * The town a placed marker seats villagers for, wherever it is: the flag
     * it was crafted at, else the nearest flag within its door search radius.
     * With none, it seats villagers only inside a room.
     */
    private static Optional<TownFlagBlockEntity> townFor(
            ServerLevel sl,
            ItemStack item,
            BlockPos pos
    ) {
        Optional<TownFlagBlockEntity> parent = craftedAt(sl, item);
        if (parent.isPresent()) {
            return parent;
        }
        return nearestFlag(pos);
    }

    /**
     * A /give or re-placed marker has no stamp; that is normal here, so the
     * parent lookup (which logs an error for a missing stamp) is skipped.
     */
    private static Optional<TownFlagBlockEntity> craftedAt(
            ServerLevel sl,
            ItemStack item
    ) {
        if (Compat.itemDataTag(item).isEmpty()) {
            return Optional.empty();
        }
        return Optional.ofNullable(TownFlagBlock.GetParentFromNBT(sl, item));
    }

    private static Optional<TownFlagBlockEntity> nearestFlag(BlockPos pos) {
        int radius = Config.DOOR_SEARCH_RADIUS.get();
        double maxDistSqr = (double) radius * radius;
        return TownFlags.all().stream()
                .filter(f -> horizontalDistSqr(f, pos) <= maxDistSqr)
                .min(Comparator.comparingDouble(
                        f -> horizontalDistSqr(f, pos)
                ));
    }

    private static double horizontalDistSqr(
            TownFlagBlockEntity flag,
            BlockPos pos
    ) {
        BlockPos flagPos = flag.getBlockPos();
        double dx = flagPos.getX() - pos.getX();
        double dz = flagPos.getZ() - pos.getZ();
        return dx * dx + dz * dz;
    }

    /** Turning it with the wand keeps the block, and so the seat. */
    @Override
    public void onRemove(
            BlockState state,
            Level level,
            BlockPos pos,
            BlockState newState,
            boolean isMoving
    ) {
        boolean removed = !state.is(newState.getBlock());
        if (removed && !level.isClientSide()) {
            TownFlags.all().forEach(f -> f.removeSeatMarker(pos));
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

    private static BlockState rotated(BlockState state) {
        return state.setValue(FACING, state.getValue(FACING).getClockWise());
    }

    @Override
    public boolean propagatesSkylightDown(
            BlockState state,
            BlockGetter level,
            BlockPos pos
    ) {
        return true;
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        // A player who hid seating markers (the flag's Settings tab) sees nothing here; the outline and the seat stay.
        return ca.bradj.questown.core.ClientConfig.seatingMarkersHidden() ? RenderShape.INVISIBLE : RenderShape.MODEL;
    }

    @Override
    public VoxelShape getShape(
            BlockState state,
            BlockGetter level,
            BlockPos pos,
            CollisionContext ctx
    ) {
        return SHAPE;
    }
}
