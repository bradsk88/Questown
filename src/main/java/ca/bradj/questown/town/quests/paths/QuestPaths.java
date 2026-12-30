package ca.bradj.questown.town.quests.paths;

import ca.bradj.questown.QT;
import com.google.common.collect.ImmutableList;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.InactiveProfiler;
import net.minecraft.util.profiling.ProfilerFiller;

import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/** The loaded curated paths. A file that fails to load is skipped with an error. */
public final class QuestPaths {

    private static volatile ImmutableList<QuestPath> loaded = ImmutableList.of();

    public static final Listener LISTENER = new Listener(
            "questown_paths",
            paths -> loaded = paths
    );

    private QuestPaths() {
    }

    public static ImmutableList<QuestPath> all() {
        return loaded;
    }

    /** Loads every path-format file in one data directory. */
    public static class Listener extends SimpleJsonResourceReloadListener {

        private final String directory;
        private final Consumer<ImmutableList<QuestPath>> onLoaded;

        Listener(
                String directory,
                Consumer<ImmutableList<QuestPath>> onLoaded
        ) {
            super(new Gson(), directory);
            this.directory = directory;
            this.onLoaded = onLoaded;
        }

        public void loadFromFiles(ResourceManager man) {
            apply(prepare(man, InactiveProfiler.INSTANCE), man, InactiveProfiler.INSTANCE);
        }

        @Override
        protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager man, ProfilerFiller profiler) {
            ImmutableList.Builder<QuestPath> b = ImmutableList.builder();
            for (Map.Entry<ResourceLocation, JsonElement> e : files.entrySet()) {
                try {
                    QuestPath path = QuestPathParser.parse(e.getValue().getAsJsonObject());
                    List<String> errors = QuestPathValidator.errors(path);
                    if (!errors.isEmpty()) {
                        QT.QUESTS_LOGGER.error("Skipping quest path {}: {}", e.getKey(), errors);
                        continue;
                    }
                    b.add(path);
                } catch (RuntimeException ex) {
                    QT.QUESTS_LOGGER.error("Skipping quest path {}: {}", e.getKey(), ex.getMessage());
                }
            }
            ImmutableList<QuestPath> paths = b.build();
            onLoaded.accept(paths);
            QT.QUESTS_LOGGER.info(
                    "Loaded {} quest path(s) from {}: {}",
                    paths.size(),
                    directory,
                    paths.stream().map(QuestPath::id).toList()
            );
        }
    }
}
