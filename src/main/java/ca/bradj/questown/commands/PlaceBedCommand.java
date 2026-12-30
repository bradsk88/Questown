package ca.bradj.questown.commands;

import ca.bradj.questown.QT;
import ca.bradj.questown.blocks.WholeBeds;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.commands.arguments.coordinates.Coordinates;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/** `_qtdev place_bed <x> <y> <z> <facing>`: a whole bed, foot at xyz. */
public class PlaceBedCommand {

    public static void register(CommandDispatcher<CommandSourceStack> src) {
        RequiredArgumentBuilder<CommandSourceStack, Coordinates> footArg =
                Commands.argument("foot", BlockPosArgument.blockPos());
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            footArg.then(Commands.literal(facing.getName())
                    .executes(css -> placeWholeBed(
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

    private static int placeWholeBed(
            CommandSourceStack source,
            BlockPos foot,
            Direction facing
    ) {
        WholeBeds.place(source.getLevel(), foot, facing);
        QT.FLAG_LOGGER.info(
                "[place_bed] placed a whole bed, foot at {} {} {}, "
                        + "head toward {}",
                foot.getX(), foot.getY(), foot.getZ(), facing.getName()
        );
        return 0;
    }
}
