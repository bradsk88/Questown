package ca.bradj.questown.core;

import ca.bradj.questown.loader.ConfigBuilder;
import ca.bradj.questown.loader.ConfigSpec;
import ca.bradj.questown.loader.Loader;
import ca.bradj.questown.loader.MutableConfigValue;

/**
 * Per-player display choices, kept on the client so one player's view never
 * changes another's.
 */
public class ClientConfig {

    private static final ConfigBuilder BUILDER = Loader.configBuilder();
    public static final ConfigSpec SPEC;

    public static final String FILENAME = "questown-client.toml";

    private static final MutableConfigValue<Boolean> HIDE_SEATING_MARKERS;

    static {
        BUILDER.push("Questown.Client.Display");
        HIDE_SEATING_MARKERS = BUILDER.comment(
                "Hides seating markers from this player's view. Villagers"
                        + " still sit on them, and other players still see"
                        + " them."
        ).defineMutable("HideSeatingMarkers", false);
        BUILDER.pop();
        SPEC = BUILDER.build();
    }

    /** Always false on a dedicated server, which loads no client config. */
    public static boolean seatingMarkersHidden() {
        return Loader.isClient() && HIDE_SEATING_MARKERS.get();
    }

    public static void setSeatingMarkersHidden(boolean hidden) {
        HIDE_SEATING_MARKERS.setAndSave(hidden);
    }
}
