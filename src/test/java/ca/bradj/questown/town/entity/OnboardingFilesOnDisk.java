package ca.bradj.questown.town.entity;

import ca.bradj.questown.jobs.JobID;
import ca.bradj.questown.town.quests.paths.OnboardingPaths;
import ca.bradj.questown.town.quests.paths.QuestPath;
import ca.bradj.questown.town.quests.paths.QuestPathParser;
import com.google.gson.Gson;
import com.google.gson.JsonObject;

import java.io.IOException;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * The shipped onboarding files, read from disk: unit tests run with no
 * resource manager, so {@code OnboardingPaths} stays empty in them.
 */
final class OnboardingFilesOnDisk {

    private static final Path DIRECTORY = Path.of(
            "src", "main", "resources", "data", "questown",
            "questown_onboarding"
    );

    private OnboardingFilesOnDisk() {
    }

    static TownQuests townQuests() {
        return new TownQuests(OnboardingFilesOnDisk::onboarding);
    }

    static JobID onboardingMinerJob() {
        return onboardingJobChange(OnboardingPaths.MINER_BATCH);
    }

    /** The job the onboarding file's cook batch changes a villager to. */
    static JobID onboardingCookJob() {
        return onboardingJobChange(OnboardingPaths.COOK_BATCH);
    }

    private static JobID onboardingJobChange(String batchId) {
        String job = batch(batchId).quests().stream()
                .filter(s -> s.kind() == QuestPath.Kind.JOB_CHANGE)
                .findFirst().orElseThrow().id();
        String[] parts = job.split("/");
        return new JobID(parts[0], parts[1]);
    }

    static QuestPath.Batch batch(String id) {
        return onboarding().flatMap(p -> p.batch(id)).orElseThrow();
    }

    static Optional<QuestPath> onboarding() {
        return all().stream()
                .filter(p -> p.id().equals(OnboardingPaths.ID))
                .findFirst();
    }

    private static List<QuestPath> all() {
        try (Stream<Path> files = Files.list(DIRECTORY)) {
            return files.filter(f -> f.toString().endsWith(".json"))
                    .map(OnboardingFilesOnDisk::parse)
                    .toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static QuestPath parse(Path file) {
        try (Reader r = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            JsonObject json = new Gson().fromJson(r, JsonObject.class);
            return QuestPathParser.parse(json);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
