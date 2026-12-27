package ca.bradj.questown.core;

import ca.bradj.questown.loader.ConfigBuilder;
import ca.bradj.questown.loader.ConfigSpec;
import ca.bradj.questown.loader.ConfigValue;
import ca.bradj.questown.loader.Loader;

/** Settings for this player's game only, kept in questown-client.toml. */
public class ClientConfig {

    public static final ConfigBuilder BUILDER = Loader.configBuilder();
    public static final ConfigSpec SPEC;

    public static final String FILENAME = "questown-client.toml";

    public static final ConfigValue<Boolean> HIDE_SEATING_MARKERS;

    static {
        BUILDER.push("Questown.Client.Display");
        HIDE_SEATING_MARKERS = BUILDER.comment(
                "Seating markers draw nothing for this player (the flag's Settings tab toggles it). Villagers still sit on them."
        ).define("HideSeatingMarkers", false);
        BUILDER.pop();
        SPEC = BUILDER.build();
    }

    /** Whether seating markers are hidden here. Always false on a dedicated server, which loads no client config. */
    public static boolean seatingMarkersHidden() {
        return Loader.isClient() && Boolean.TRUE.equals(HIDE_SEATING_MARKERS.get());
    }
}
