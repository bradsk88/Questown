package ca.bradj.questown.commands;

import ca.bradj.questown.QT;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.commands.arguments.coordinates.Coordinates;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.DirectionalPlaceContext;

/**
 * `_qtdev place_bed <x> <y> <z> <facing>`: places a bed with its foot at xyz
 * the way a player placing one toward that facing would, so BedBlock decides
 * whether the head fits.
 */
public class PlaceBedCommand {

    public static void register(CommandDispatcher<CommandSourceStack> src) {
        RequiredArgumentBuilder<CommandSourceStack, Coordinates> footArg =
                Commands.argument("foot", BlockPosArgument.blockPos());
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            footArg.then(Commands.literal(facing.getName())
                    .executes(css -> executePlaceBed(
                            css.getSource(),
                            BlockPosArgument.getLoadedBlockPos(css, "foot"),
                            facing
                    )));
        }
        LiteralArgumentBuilder<CommandSourceStack> placeBed =
                Commands.literal("place_bed")
                        .requires(AddExperienceCommand::isCreative)
                        .then(footArg);
        src.register(Commands.literal("_qtdev").then(placeBed));
    }

    private static int executePlaceBed(
            CommandSourceStack source,
            BlockPos foot,
            Direction facing
    ) {
        boolean placed = tryPlaceWithBedItem(source.getLevel(), foot, facing);
        QT.FLAG_LOGGER.info(
                "[place_bed] vanilla {} the bed, foot at {} {} {}, "
                        + "head toward {}",
                placed ? "placed" : "refused",
                foot.getX(), foot.getY(), foot.getZ(), facing.getName()
        );
        Component feedback = feedbackFor(placed, foot);
        if (placed) {
            source.sendSuccess(() -> feedback, false);
            return 1;
        }
        source.sendFailure(feedback);
        return 0;
    }

    /**
     * BedBlock refuses when the head spot is not replaceable or is outside
     * the world border. The context has no player, so a console can run it.
     */
    private static boolean tryPlaceWithBedItem(
            ServerLevel level,
            BlockPos foot,
            Direction facing
    ) {
        ItemStack bed = new ItemStack(Items.RED_BED);
        DirectionalPlaceContext context = new DirectionalPlaceContext(
                level, foot, facing, bed, Direction.UP
        );
        BlockItem bedItem = (BlockItem) bed.getItem();
        return bedItem.place(context).consumesAction();
    }

    static Component feedbackFor(
            boolean placed,
            BlockPos foot
    ) {
        String verdict = placed ? "Placed" : "Can't place";
        return Component.literal(verdict + " a bed at " + xyz(foot));
    }

    private static String xyz(BlockPos pos) {
        return pos.getX() + " " + pos.getY() + " " + pos.getZ();
    }
}
