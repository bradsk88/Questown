package ca.bradj.questown.town.recreation;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.Optional;

/** {@link Seat#serialize} and {@link Seat#parse}, the villager-data form. */
class SeatTest {

    private static final BlockPos POS = new BlockPos(10, 64, -3);

    @Test
    void serialize_roundTrips() {
        Seat seat = new Seat(POS, Direction.EAST);
        Assertions.assertEquals(
                Optional.of(seat), Seat.parse(seat.serialize())
        );
    }

    @ParameterizedTest(name = "{1}")
    @CsvSource(delimiter = '|', value = {
            "{pos},MARKER,west,{pos} | a save with a height and approach",
            "{pos},MARKER,west | a save with a height, before approach",
            "{pos},west | this form",
    })
    void parse_readsOlderSaves(String template, String reason) {
        String saved = template.replace("{pos}", Long.toString(POS.asLong()));
        Assertions.assertEquals(
                Optional.of(new Seat(POS, Direction.WEST)),
                Seat.parse(saved),
                reason
        );
    }

    @Test
    void parse_ofNothing_isNoSeat() {
        Assertions.assertEquals(Optional.empty(), Seat.parse(null));
        Assertions.assertEquals(Optional.empty(), Seat.parse(""));
    }
}
