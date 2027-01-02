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
import java.util.Optional;
import java.util.function.Consumer;

/**
 * Loads every path-format file in one data directory and hands the valid
 * ones on. A file that fails to parse or validate is skipped with an error.
 */
public class PathFileListener extends SimpleJsonResourceReloadListener {

    private final String directory;
    private final Consumer<ImmutableList<QuestPath>> onLoaded;

    PathFileListener(
            String directory,
            Consumer<ImmutableList<QuestPath>> onLoaded
    ) {
        super(new Gson(), directory);
        this.directory = directory;
        this.onLoaded = onLoaded;
    }

    public void loadFromFiles(ResourceManager man) {
        InactiveProfiler profiler = InactiveProfiler.INSTANCE;
        apply(prepare(man, profiler), man, profiler);
    }

    @Override
    protected void apply(
            Map<ResourceLocation, JsonElement> files,
            ResourceManager man,
            ProfilerFiller profiler
    ) {
        ImmutableList<QuestPath> paths = files.entrySet().stream()
                .map(this::loadValid)
                .flatMap(Optional::stream)
                .collect(ImmutableList.toImmutableList());
        onLoaded.accept(paths);
        QT.QUESTS_LOGGER.info(
                "Loaded {} file(s) from {}: {}",
                paths.size(),
                directory,
                paths.stream().map(QuestPath::id).toList()
        );
    }

    private Optional<QuestPath> loadValid(
            Map.Entry<ResourceLocation, JsonElement> file
    ) {
        try {
            JsonElement json = file.getValue();
            QuestPath path = QuestPathParser.parse(json.getAsJsonObject());
            List<String> errors = QuestPathValidator.errors(path);
            if (!errors.isEmpty()) {
                QT.QUESTS_LOGGER.error(
                        "Skipping {} file {}: {}",
                        directory, file.getKey(), errors
                );
                return Optional.empty();
            }
            return Optional.of(path);
        } catch (RuntimeException ex) {
            QT.QUESTS_LOGGER.error(
                    "Skipping {} file {}", directory, file.getKey(), ex
            );
            return Optional.empty();
        }
    }
}
