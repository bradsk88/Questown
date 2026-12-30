package ca.bradj.questown.blocks;

import ca.bradj.questown.items.TownWand;
import ca.bradj.questown.mc.Compat;
import ca.bradj.questown.mc.CompatBlockColor;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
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

/**
 * A flat seat for villagers on downtime. The white line is on the
 * {@link #FACING} edge, and a seated villager's feet point at it.
 * Right-clicking it with a {@link TownWand} or another seating marker turns
 * it a quarter clockwise.
 */
public class SeatingMarkerBlock extends HorizontalDirectionalBlock {
    public static final MapCodec<SeatingMarkerBlock> CODEC = MapCodec.unit(SeatingMarkerBlock::new);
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
    protected MapCodec<SeatingMarkerBlock> codec() {
        return CODEC;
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
        Direction looking = ctx.getHorizontalDirection();
        return defaultBlockState().setValue(FACING, looking);
    }

    @Override
    public ItemInteractionResult useItemOn(
            ItemStack held,
            BlockState state,
            Level level,
            BlockPos pos,
            Player player,
            InteractionHand hand,
            BlockHitResult hit
    ) {
        if (!turnsMarkers(held)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (!level.isClientSide()) {
            level.setBlockAndUpdate(pos, rotated(state));
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide());
    }

    private boolean turnsMarkers(ItemStack held) {
        return held.getItem() instanceof TownWand || held.is(asItem());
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
        return RenderShape.MODEL;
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
