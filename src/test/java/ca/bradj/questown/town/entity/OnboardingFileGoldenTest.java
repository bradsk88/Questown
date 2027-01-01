package ca.bradj.questown.town.entity;

import ca.bradj.questown.town.quests.paths.QuestPath;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import static ca.bradj.questown.town.entity.OnboardingBeatPostings.onboarding;
import static ca.bradj.questown.town.entity.OnboardingBeatPostings.walk;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Each onboarding beat, as the engine posts it, matches its golden file
 * under {@code onboarding_golden}: the same quests in the same order, the
 * same reward, and the same effects as it posts.
 */
class OnboardingFileGoldenTest {

    private static final Path GOLDEN = Path.of(
            "src", "test", "resources", "onboarding_golden"
    );

    /**
     * The beats before the hunter-gatherer post the same whether beds are
     * short or not, so they have one golden file each.
     */
    private static final Set<String> BEDS_BLIND = Set.of(
            "campfire", "gate", "empty_room", "basics", "first_work_request"
    );

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    static Stream<Arguments> beats() {
        return Stream.of(
                labelled(walk(1), "beds_short"),
                labelled(walk(0), "beds_enough")
        ).flatMap(s -> s);
    }

    private static Stream<Arguments> labelled(
            Map<String, BeatPosting> postings,
            String beds
    ) {
        return postings.entrySet().stream()
                .map(e -> Arguments.of(
                        goldenName(e.getKey(), beds), e.getValue()
                ));
    }

    private static String goldenName(String batchId, String beds) {
        if (BEDS_BLIND.contains(batchId)) {
            return batchId;
        }
        return batchId + "-" + beds;
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("beats")
    void theEnginesPosting_matchesTheJavaBeatsGoldenFile(
            String golden,
            BeatPosting posting
    ) throws IOException {
        String expected = Files.readString(GOLDEN.resolve(golden + ".txt"));

        assertEquals(expected, posting.describe(), golden);
    }

    @Test
    void everyBatchOfTheFile_isPostedByTheWalk_soNoneGoesUnchecked() {
        assertEquals(
                Set.copyOf(onboarding().batches().stream()
                        .map(QuestPath.Batch::id).toList()),
                walk(1).keySet()
        );
    }
}
