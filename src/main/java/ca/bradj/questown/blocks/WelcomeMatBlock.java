package ca.bradj.questown.blocks;

import ca.bradj.questown.mc.Compat;
import ca.bradj.questown.mc.MapC;

import ca.bradj.questown.QT;
import ca.bradj.questown.core.init.TilesInit;
import ca.bradj.questown.jobs.JobID;
import ca.bradj.questown.jobs.ServerJobsRegistry;
import ca.bradj.questown.mobs.visitor.VisitorMobEntity;
import ca.bradj.questown.town.MatAwayList;
import ca.bradj.questown.town.entity.TownFlagBlockEntity;
import ca.bradj.questown.town.entity.TownFlags;
import ca.bradj.questown.town.special.SpecialQuests;
import com.google.common.collect.ImmutableList;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

import static net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING;

public class WelcomeMatBlock extends TownFlagSubBlock<WelcomeMatBlock.Entity> {
    public static final MapCodec<WelcomeMatBlock> CODEC = MapCodec.unit(WelcomeMatBlock::new);

    public static final String ITEM_ID = "welcome_mat_block";
    protected static final VoxelShape SHAPE = Block.box(0.0D, 0.0D, 0.0D, 16.0D, 1.0D, 16.0D);

    public WelcomeMatBlock(
    ) {
        super(
                Compat.P
                        .of().mapColor(MapC.COLOR_BROWN)
                        .strength(1.0F, 10.0F)
                        .noCollission().impl(),
                Entity::new,
                Entity::tick
        );
    }

    @Override
    public List<ItemStack> getDrops(
            BlockState p_60537_,
            LootContext.Builder p_60538_
    ) {
        // The drop is handled by Entity.dropWhenOrphaned
        return ImmutableList.of();
    }

    @Override
    public RenderShape getRenderShape(BlockState p_49232_) {
        return RenderShape.MODEL;
    }

    @Override
    public VoxelShape getShape(
            BlockState p_60555_,
            BlockGetter p_60556_,
            BlockPos p_60557_,
            CollisionContext p_60558_
    ) {
        return SHAPE;
    }

    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        BlockState blockState = this.defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
        if (!(ctx.getLevel() instanceof ServerLevel sl)) {
            return blockState;
        }
        ItemStack item = ctx.getItemInHand();
        @Nullable TownFlagBlockEntity parent = TownFlagBlock.GetParentFromNBT(sl, item);

        BlockPos matPos = ctx.getClickedPos();
        if (parent == null) {
            QT.BLOCK_LOGGER.error("Welcome mat is not associated to an existing flag");
            TownFlagBlock.tellPlacerNotLinked(ctx, "message.welcome_mat.not_linked");
            // Null cancels the placement and keeps the stack.
            return null;
        }

        parent.registerWelcomeMat(matPos);
        return blockState;
    }

    /** Right-click lists the villagers away through the town's welcome mats; every mat shows the same list. */
    public InteractionResult useWithoutItem(
            BlockState blockState,
            Level level,
            BlockPos pos,
            Player player,
            BlockHitResult hitResult
    ) {
        if (!(level instanceof ServerLevel)) {
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        @Nullable TownFlagBlockEntity flag = TownFlags.ownerOfWelcomeMat(pos).orElse(null);
        if (flag == null) {
            return InteractionResult.PASS;
        }
        List<String> away = MatAwayList.entries(
                flag.getVillagerHandle().entities().stream()
                        .filter(e -> e instanceof VisitorMobEntity)
                        .map(e -> (VisitorMobEntity) e)
                        .toList(),
                VisitorMobEntity::isAwayOnTrip,
                v -> leavesByMat(v.getJobId()),
                v -> awayEntry(flag, v)
        );
        player.displayClientMessage(away.isEmpty()
                ? Compat.translatable("message.welcome_mat.away_none")
                : Compat.translatable("message.welcome_mat.away", String.join(", ", away)), false);
        return InteractionResult.SUCCESS;
    }

    private static boolean leavesByMat(JobID job) {
        try {
            return SpecialQuests.TOWN_GATE.equals(ServerJobsRegistry.getRoomForJobId(job));
        } catch (RuntimeException e) {
            return false;
        }
    }

    private static String awayEntry(TownFlagBlockEntity flag, VisitorMobEntity v) {
        String name = flag.getVillagerHandle().displayNameFor(v.getUUID());
        if (name.isEmpty()) {
            name = v.getName().getString();
        }
        return name + " (" + Compat.translatable("jobs." + v.getJobId().rootId()).getString() + ")";
    }

    @Override
    public net.minecraft.world.InteractionResult use(
            net.minecraft.world.level.block.state.BlockState qtState,
            net.minecraft.world.level.Level qtLevel,
            net.minecraft.core.BlockPos qtPos,
            net.minecraft.world.entity.player.Player qtPlayer,
            net.minecraft.world.InteractionHand qtHand,
            net.minecraft.world.phys.BlockHitResult qtHit
    ) {
        if (qtHand == net.minecraft.world.InteractionHand.MAIN_HAND) {
            return useWithoutItem(qtState, qtLevel, qtPos, qtPlayer, qtHit);
        }
        return net.minecraft.world.InteractionResult.PASS;
    }

    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> p_51385_) {
        p_51385_.add(FACING);
    }

    @Override
    public BlockState rotate(
            BlockState p_54125_,
            Rotation p_54126_
    ) {
        return p_54125_.setValue(FACING, p_54126_.rotate(p_54125_.getValue(FACING)));
    }

    @Override
    public BlockState mirror(
            BlockState p_54122_,
            Mirror p_54123_
    ) {
        return p_54122_.rotate(p_54123_.getRotation(p_54122_.getValue(FACING)));
    }

    @Override
    protected BlockEntityType<Entity> getTickerEntityType() {
        return TilesInit.WELCOME_MAT.get();
    }

    public static class Entity extends BlockEntity implements TownFlagSubEntity {

        private final List<Runnable> tickListeners = new ArrayList<>();

        private static final int TICKS_FOR_LOADING_FLAGS_TO_REGISTER_THEIR_MATS = 120;
        private int ownerCheckTicks = 0;
        private boolean ownerChecked = false;

        public Entity(
                BlockPos p_155229_,
                BlockState p_155230_
        ) {
            super(TilesInit.WELCOME_MAT.get(), p_155229_, p_155230_);
        }

        @Override
        public Block getBlock() {
            return this.getBlockState().getBlock();
        }

        @Override
        public void runWhenOrphaned(
                ServerLevel sl,
                Block childBlock,
                BlockPos childPos,
                BlockPos flagPos
        ) {
            ItemStack toDrop = Items.OAK_PRESSURE_PLATE.getDefaultInstance();
            TownFlagBlock.StoreParentOnNBT(toDrop, flagPos);
            TownFlagSubBlocks.dropDrops(sl, childPos, ImmutableList.of(toDrop));
        }

        @Override
        public void addTickListener(Runnable listener) {
            this.tickListeners.add(listener);
        }

        public static void tick(
                Level level,
                BlockPos pos,
                BlockState blockState,
                Entity entity
        ) {
            if (level instanceof ServerLevel sl && revertedToItemBecauseNoFlagOwnsIt(sl, pos, entity)) {
                return;
            }
            entity.tickListeners.forEach(Runnable::run);
        }

        private static boolean revertedToItemBecauseNoFlagOwnsIt(
                ServerLevel sl,
                BlockPos pos,
                Entity entity
        ) {
            if (entity.ownerCheckTicks < TICKS_FOR_LOADING_FLAGS_TO_REGISTER_THEIR_MATS) {
                entity.ownerCheckTicks++;
                return false;
            }
            if (entity.ownerChecked) {
                return false;
            }
            entity.ownerChecked = true;
            if (TownFlags.ownsWelcomeMat(pos)) {
                return false;
            }
            QT.BLOCK_LOGGER.warn(
                    "Welcome mat at {} belongs to no town flag; removing it and dropping the item", pos
            );
            sl.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
            TownFlagSubBlocks.dropDrops(sl, pos, ImmutableList.of(Items.OAK_PRESSURE_PLATE.getDefaultInstance()));
            return true;
        }
    }
}
