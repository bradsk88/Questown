package ca.bradj.questown.jobs;

import ca.bradj.questown.town.special.SpecialQuests;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RootIconsTest {

    private static final JobID HUNT = new JobID("hunter", "sword");
    private static final JobID GATHER = new JobID("gatherer", "gather");
    private static final JobID HARVEST = new JobID("farmer", "harvest");
    private static final JobID COOK_EXTRACT = new JobID("cook", "extract");
    private static final JobID COOK_FOOD = new JobID("cook", "food");
    private static final JobID STICK = new JobID("crafter", "stick");
    private static final JobID MINE = new JobID("miner", "coal");

    private static final ResourceLocation KITCHEN =
            new ResourceLocation("questown", "kitchen_small");
    private static final ResourceLocation CRAFTING_ROOM =
            new ResourceLocation("questown", "crafting_room");
    private static final ResourceLocation MINESHAFT =
            new ResourceLocation("questown", "mineshaft");

    private static final Map<JobID, ResourceLocation> ROOMS = Map.of(
            HUNT, SpecialQuests.TOWN_GATE,
            GATHER, SpecialQuests.TOWN_GATE,
            HARVEST, SpecialQuests.FARM,
            COOK_EXTRACT, KITCHEN,
            COOK_FOOD, KITCHEN,
            STICK, CRAFTING_ROOM,
            MINE, MINESHAFT
    );

    private static final Map<ResourceLocation, String> FIRST_ROOM_BLOCKS =
            Map.of(
                    SpecialQuests.TOWN_GATE, "welcome_mat",
                    SpecialQuests.FARM, "dirt",
                    KITCHEN, "furnace",
                    CRAFTING_ROOM, "crafting_table"
            );

    private static final Map<JobID, String> JOB_ICONS = Map.of(
            HUNT, "iron_sword",
            GATHER, "leather_boots",
            HARVEST, "wheat",
            COOK_EXTRACT, "cooked_beef",
            COOK_FOOD, "beef",
            STICK, "stick",
            MINE, "coal"
    );

    private static final RootIcons.Sources<String> SOURCES =
            new RootIcons.Sources<>(
                    List.of(
                            HUNT, GATHER, HARVEST, COOK_EXTRACT,
                            COOK_FOOD, STICK, MINE
                    ),
                    Map.of(COOK_FOOD, COOK_EXTRACT)::get,
                    ROOMS::get,
                    room -> Optional.ofNullable(FIRST_ROOM_BLOCKS.get(room)),
                    JOB_ICONS::get
            );

    static Stream<Arguments> roots() {
        return Stream.of(
                Arguments.of("hunter", Optional.of("iron_sword"),
                        "hunting starts at the town gate, which is no room,"
                                + " so the hunter shows its job icon"),
                Arguments.of("gatherer", Optional.of("leather_boots"),
                        "gathering starts at the town gate too"),
                Arguments.of("farmer", Optional.of("wheat"),
                        "the farm is a town place, not a room"),
                Arguments.of("cook", Optional.of("furnace"),
                        "the cook starts in the kitchen, so it shows the"
                                + " kitchen's first block"),
                Arguments.of("crafter", Optional.of("crafting_table"),
                        "the crafter starts in the crafting room"),
                Arguments.of("miner", Optional.of("coal"),
                        "a room with no known recipe falls back to the"
                                + " job icon"),
                Arguments.of("baker", Optional.empty(),
                        "a root with no jobs has no picture")
        );
    }

    @ParameterizedTest(name = "{2}")
    @MethodSource("roots")
    void of_showsTheStartingRoomsBlockOrTheJobIcon(
            String root,
            Optional<String> expected,
            String why
    ) {
        assertEquals(expected, RootIcons.of(root, SOURCES));
    }
}
