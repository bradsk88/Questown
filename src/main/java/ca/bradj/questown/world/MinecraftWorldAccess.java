package ca.bradj.questown.world;

import ca.bradj.questown.QT;
import ca.bradj.questown._vanilla.TreeFeatureResolver;
import ca.bradj.questown._vanilla.VoidLevel;
import ca.bradj.questown.mc.Compat;
import ca.bradj.questown.integration.minecraft.DisplaySlots;
import net.minecraft.tags.BlockTags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import ca.bradj.questown.loader.ItemHandler;
import ca.bradj.questown.loader.Loader;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.ArrayDeque;
import java.util.Collection;
import java.util.Collections;
import java.util.Deque;
import java.util.List;
import java.util.OptionalInt;

public class MinecraftWorldAccess implements QTWorldAccess {

    private final ServerLevel level;
    private final boolean silent;

    public MinecraftWorldAccess(ServerLevel level) {
        this(level, false);
    }

    private MinecraftWorldAccess(ServerLevel level, boolean silent) {
        this.level = level;
        this.silent = silent;
    }

    public static MinecraftWorldAccess silent(ServerLevel level) {
        return new MinecraftWorldAccess(level, true);
    }

    @Nullable
    private static IntegerProperty findIntProperty(BlockState bs, String propertyName) {
        for (Property<?> prop : bs.getProperties()) {
            if (prop.getName().equals(propertyName) && prop instanceof IntegerProperty ip) {
                return ip;
            }
        }
        return null;
    }

    @Override
    public OptionalInt getBlockIntProperty(BlockPos pos, String propertyName) {
        BlockState bs = level.getBlockState(pos);
        IntegerProperty ip = findIntProperty(bs, propertyName);
        return ip != null ? OptionalInt.of(bs.getValue(ip)) : OptionalInt.empty();
    }

    @Override
    public OptionalInt getMaxBlockIntProperty(BlockPos pos, String propertyName) {
        BlockState bs = level.getBlockState(pos);
        IntegerProperty ip = findIntProperty(bs, propertyName);
        return ip != null ? OptionalInt.of(Collections.max(ip.getPossibleValues())) : OptionalInt.empty();
    }

    @Override
    public void setBlockIntProperty(BlockPos pos, String propertyName, int value) {
        BlockState bs = level.getBlockState(pos);
        IntegerProperty ip = findIntProperty(bs, propertyName);
        if (ip != null) {
            bs = bs.setValue(ip, value);
            level.setBlock(pos, bs, 10);
        }
    }

    @Override
    public boolean isAir(BlockPos pos) {
        return level.getBlockState(pos).isAir();
    }

    @Override
    public List<ItemStack> getBlockDrops(BlockPos pos, @Nullable ItemStack tool) {
        BlockState bs = level.getBlockState(pos);
        return Block.getDrops(bs, level, pos, null);
    }

    @Override
    public void removeBlock(BlockPos pos) {
        level.removeBlock(pos, true);
    }

    @Override
    public List<ItemStack> chopTree(BlockPos trunkPos) {
        BlockState trunkState = level.getBlockState(trunkPos);
        // Only logs.
        if (!trunkState.is(BlockTags.LOGS)) {
            return List.of();
        }
        Block trunkBlock = trunkState.getBlock();
        List<ItemStack> drops = new ArrayList<>();
        chopTreeRecursive(trunkPos, trunkBlock, drops);
        return drops;
    }

    private void chopTreeRecursive(BlockPos center, Block matchBlock, List<ItemStack> drops) {
        // Iterative, so a large log region doesn't overflow the stack.
        Deque<BlockPos> work = new ArrayDeque<>();
        work.push(center);
        while (!work.isEmpty()) {
            BlockPos cur = work.pop();
            if (!level.getBlockState(cur).is(matchBlock)) {
                continue;
            }
            level.removeBlock(cur, true);
            drops.add(matchBlock.asItem().getDefaultInstance());
            for (BlockPos adjacent : BlockPos.betweenClosed(
                    cur.offset(-1, 0, -1), cur.offset(1, 1, 1)
            )) {
                if (level.getBlockState(adjacent).is(matchBlock)) {
                    work.push(adjacent.immutable());
                }
            }
        }
    }

    @Override
    public boolean canTreeGrowAt(BlockPos pos, ItemStack sapling) {
        TreeFeatureResolver.Resolved r = TreeFeatureResolver.resolve(sapling, level.registryAccess());
        if (r == null) {
            return false;
        }
        // A dry run: only whether it would grow.
        return r.feature().place(
                r.config(), new VoidLevel(level),
                level.getChunkSource().getGenerator(), TreeFeatureResolver.seededFor(pos), pos
        );
    }

    @Override
    public boolean growTreeAt(BlockPos pos, ItemStack sapling) {
        TreeFeatureResolver.Resolved r = TreeFeatureResolver.resolve(sapling, level.registryAccess());
        if (r == null) {
            return false;
        }
        // Clear the sapling first, as vanilla does; restore it if growth fails.
        BlockState previous = level.getBlockState(pos);
        level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
        boolean placed = r.feature().place(
                r.config(), level, level.getChunkSource().getGenerator(),
                TreeFeatureResolver.seededFor(pos), pos
        );
        if (!placed) {
            level.setBlock(pos, previous, 3);
        }
        return placed;
    }

    @Override
    public Collection<PlantedSapling> getPlantedSaplings() {
        // In real time, vanilla grows saplings.
        return List.of();
    }

    @Override
    public void clearPlantedSapling(BlockPos pos) {
    }

    @Override
    public boolean useItemOnBlock(ItemStack item, BlockPos pos) {
        BlockHitResult bhr = new BlockHitResult(
                Vec3.atCenterOf(pos), Direction.UP, pos, false
        );
        InteractionResult result = item.getItem().useOn(new UseOnContext(
                level, null, InteractionHand.MAIN_HAND, item, bhr
        ));
        return result.consumesAction();
    }

    private static ItemStack toolForAction(QTToolAction toolAction) {
        return switch (toolAction) {
            case HOE_TILL -> Items.WOODEN_HOE.getDefaultInstance();
            case AXE_STRIP, AXE_SCRAPE -> Items.WOODEN_AXE.getDefaultInstance();
            case SHOVEL_FLATTEN -> Items.WOODEN_SHOVEL.getDefaultInstance();
        };
    }

    private UseOnContext toolContext(BlockPos pos, QTToolAction toolAction) {
        BlockHitResult bhr = new BlockHitResult(
                Vec3.atCenterOf(pos), Direction.UP, pos, false
        );
        return new UseOnContext(
                level, null, InteractionHand.MAIN_HAND,
                toolForAction(toolAction), bhr
        );
    }

    @Override
    public boolean canToolTransformBlock(BlockPos pos, QTToolAction toolAction) {
        BlockState bs = level.getBlockState(pos);
        BlockState modified = Compat.toolModifiedState(
                bs, toolContext(pos, toolAction), toolAction
        );
        return modified != null;
    }

    @Override
    public void applyToolTransformation(BlockPos pos, QTToolAction toolAction) {
        BlockState bs = level.getBlockState(pos);
        BlockState modified = Compat.toolModifiedState(
                bs, toolContext(pos, toolAction), toolAction
        );
        if (modified == null) {
            return;
        }
        IntegerProperty moisture = findIntProperty(modified, "moisture");
        if (moisture != null) {
            modified = modified.setValue(moisture, 2);
        }
        level.setBlockAndUpdate(pos, modified);
    }

    @Override
    public <T> List<T> getShuffledCopy(Collection<T> items) {
        return Compat.shuffle(items.iterator(), level);
    }

    @Override
    public void playSound(BlockPos pos, SoundEvent sound) {
        if (silent) return;
        Compat.playNeutralSound(level, pos, sound);
    }

    @Override
    public void playSound(BlockPos pos, SoundEvent sound, SoundSource source) {
        if (silent) return;
        Compat.playSound(level, pos, sound, source);
    }

    @Nullable
    private Container resolveContainer(BlockPos pos) {
        BlockState bs = level.getBlockState(pos);
        if (bs.getBlock() instanceof ChestBlock cb) {
            return ChestBlock.getContainer(cb, bs, level, pos, true);
        }
        BlockEntity be = level.getBlockEntity(pos);
        if (be instanceof Container c) {
            return c;
        }
        return null;
    }

    @Nullable
    private ItemHandler resolveItemHandler(BlockPos pos) {
        BlockEntity be = level.getBlockEntity(pos);
        if (be == null) {
            return null;
        }
        return Loader.handlerOf(be).orElse(null);
    }

    @Override
    public boolean isContainer(BlockPos pos) {
        return resolveContainer(pos) != null || resolveItemHandler(pos) != null;
    }

    @Override
    public int getContainerSlotCount(BlockPos pos) {
        ItemHandler handler = resolveItemHandler(pos);
        if (handler != null) {
            return handler.getSlots();
        }
        Container c = resolveContainer(pos);
        if (c != null) {
            return c.getContainerSize();
        }
        return 0;
    }

    @Override
    public ItemStack getContainerSlot(BlockPos pos, int slot) {
        ItemHandler handler = resolveItemHandler(pos);
        if (handler != null) {
            return handler.getStackInSlot(slot);
        }
        Container c = resolveContainer(pos);
        if (c != null) {
            return c.getItem(slot);
        }
        return ItemStack.EMPTY;
    }

    @Override
    public boolean insertIntoSlot(BlockPos pos, int slot, ItemStack item) {
        Container c = resolveContainer(pos);
        if (c == null) {
            return false;
        }
        if (!c.getItem(slot).isEmpty()) {
            return false;
        }
        if (slot == 0 && c instanceof AbstractFurnaceBlockEntity furnace) {
            PendingConversions.limitToOutput(furnace.getPersistentData(), c.getItem(2).getCount());
        }
        c.setItem(slot, item);
        return true;
    }

    @Override
    public ItemStack extractFromSlot(BlockPos pos, int slot, int count) {
        Container c = resolveContainer(pos);
        if (c == null) {
            return ItemStack.EMPTY;
        }
        return c.removeItem(slot, count);
    }

    @Override
    public void addPendingConversion(BlockPos pos, String conversionId) {
        BlockEntity be = level.getBlockEntity(pos);
        if (be == null) {
            QT.BLOCK_LOGGER.error(
                    "No block entity at {} to hold pending {}: the load will "
                            + "come out unconverted",
                    pos,
                    conversionId
            );
            return;
        }
        PendingConversions.add(be.getPersistentData(), conversionId);
        be.setChanged();
    }

    @Override
    public boolean trySpendPendingConversion(
            BlockPos pos,
            String conversionId
    ) {
        BlockEntity be = level.getBlockEntity(pos);
        if (be == null) {
            return false;
        }
        boolean spent = PendingConversions.trySpend(
                be.getPersistentData(),
                conversionId
        );
        if (spent) {
            be.setChanged();
        }
        return spent;
    }

    @Override
    public List<ItemStack> getDisplaySlots(BlockPos pos) {
        DisplaySlots d = DisplaySlots.at(level, pos);
        return d == null ? List.of() : d.items();
    }

    @Override
    public void dropItem(BlockPos pos, ItemStack item) {
        net.minecraft.world.level.block.Block.popResource(level, pos, item);
    }

    @Override
    public boolean setDisplaySlot(BlockPos pos, int slot, ItemStack item) {
        DisplaySlots d = DisplaySlots.at(level, pos);
        if (d == null || slot < 0 || slot >= d.getContainerSize()) {
            return false;
        }
        d.setItem(slot, item);
        return true;
    }

    @Override
    public boolean insertIntoContainer(BlockPos pos, ItemStack item) {
        ItemHandler handler = resolveItemHandler(pos);
        if (handler == null) {
            return false;
        }
        // One per slot: villager items never stack.
        return Compat.insertInNextOpenSlot(handler, item, 1);
    }

    // A full stack (64) at 200 ticks/item = 12,800 ticks.
    // Cap higher to allow some headroom but prevent
    // runaway loops from huge tick deltas.
    private static final int MAX_PROCESSING_TICKS = 13_000;

    @Override
    public void advanceProcessing(BlockPos pos, int ticks) {
        BlockEntity be = level.getBlockEntity(pos);
        if (be instanceof ca.bradj.questown.blocks.BreadOvenBlockEntity oven) {
            QT.FLAG_LOGGER.debug(
                    "advanceProcessing (bread oven) at {} for {} ticks. Slot0={}, Slot1={}, Slot2={}",
                    pos.toShortString(), ticks,
                    oven.getItem(0), oven.getItem(1), oven.getItem(2)
            );
            oven.advanceBake(ticks);
            return;
        }
        if (!(be instanceof AbstractFurnaceBlockEntity furnace)) {
            return;
        }
        QT.FLAG_LOGGER.debug(
                "advanceProcessing at {} for {} ticks. Slot0={}, Slot1={}, Slot2={}",
                pos.toShortString(), ticks,
                furnace.getItem(0), furnace.getItem(1), furnace.getItem(2)
        );
        int capped = Math.min(ticks, MAX_PROCESSING_TICKS);
        int ticksRun = 0;
        for (int i = 0; i < capped; i++) {
            BlockState bs = level.getBlockState(pos);
            AbstractFurnaceBlockEntity.serverTick(level, pos, bs, furnace);
            ticksRun++;
            if (noSmeltingPossible(furnace, pos)) {
                break;
            }
        }
        QT.FLAG_LOGGER.debug(
                "advanceProcessing done after {} ticks. Slot0={}, Slot1={}, Slot2={}",
                ticksRun,
                furnace.getItem(0), furnace.getItem(1), furnace.getItem(2)
        );
    }

    private boolean noSmeltingPossible(AbstractFurnaceBlockEntity furnace, BlockPos pos) {
        if (furnace.getItem(0).isEmpty()) {
            return true;
        }
        BlockState bs = level.getBlockState(pos);
        boolean lit = bs.hasProperty(AbstractFurnaceBlock.LIT) && bs.getValue(AbstractFurnaceBlock.LIT);
        return !lit && furnace.getItem(1).isEmpty();
    }

    @Override
    public @Nullable ServerLevel asServerLevel() {
        return level;
    }
}