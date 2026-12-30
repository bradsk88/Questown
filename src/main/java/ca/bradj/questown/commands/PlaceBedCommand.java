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
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;

import java.util.Optional;
import java.util.function.Predicate;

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
        ServerLevel level = source.getLevel();
        Optional<Component> problem = whyBedCannotGoAt(
                foot,
                facing,
                level::hasChunkAt,
                level.getWorldBorder()::isWithinBounds
        );
        if (problem.isPresent()) {
            source.sendFailure(problem.get());
            return 0;
        }
        if (!WholeBeds.place(level, foot, facing)) {
            source.sendFailure(notPlacedMessage(foot));
            return 0;
        }
        QT.FLAG_LOGGER.info(
                "[place_bed] placed a whole bed, foot at {} {} {}, "
                        + "head toward {}",
                foot.getX(), foot.getY(), foot.getZ(), facing.getName()
        );
        source.sendSuccess(placedMessage(foot), false);
        return 1;
    }

    static Optional<Component> whyBedCannotGoAt(
            BlockPos foot,
            Direction facing,
            Predicate<BlockPos> isLoaded,
            Predicate<BlockPos> isInsideBorder
    ) {
        return whyHalfCannotGoAt("foot", foot, isLoaded, isInsideBorder)
                .or(() -> whyHalfCannotGoAt(
                        "head",
                        foot.relative(facing),
                        isLoaded,
                        isInsideBorder
                ));
    }

    private static Optional<Component> whyHalfCannotGoAt(
            String halfName,
            BlockPos pos,
            Predicate<BlockPos> isLoaded,
            Predicate<BlockPos> isInsideBorder
    ) {
        if (!isLoaded.test(pos)) {
            return Optional.of(cannotPlaceMessage(
                    halfName, pos, "is not loaded"
            ));
        }
        if (!isInsideBorder.test(pos)) {
            return Optional.of(cannotPlaceMessage(
                    halfName, pos, "is outside the world border"
            ));
        }
        return Optional.empty();
    }

    static Component placedMessage(BlockPos foot) {
        return Component.literal("Placed a bed at " + xyz(foot));
    }

    static Component notPlacedMessage(BlockPos foot) {
        return Component.literal("Could not place a bed at " + xyz(foot));
    }

    private static Component cannotPlaceMessage(
            String halfName,
            BlockPos pos,
            String problem
    ) {
        return Component.literal(String.format(
                "Can't place a bed: its %s at %s %s",
                halfName, xyz(pos), problem
        ));
    }

    private static String xyz(BlockPos pos) {
        return pos.getX() + " " + pos.getY() + " " + pos.getZ();
    }
}
