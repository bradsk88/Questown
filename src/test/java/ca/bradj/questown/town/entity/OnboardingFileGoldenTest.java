package ca.bradj.questown.town.entity;

import ca.bradj.questown.jobs.JobID;
import ca.bradj.questown.town.quests.paths.OnboardingPaths;
import ca.bradj.questown.town.quests.paths.QuestPath;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import static ca.bradj.questown.town.entity.OnboardingBeatPostings.afterTheBasics;
import static ca.bradj.questown.town.entity.OnboardingBeatPostings.completeAll;
import static ca.bradj.questown.town.entity.OnboardingBeatPostings.dayOne;
import static ca.bradj.questown.town.entity.OnboardingBeatPostings.onboarding;
import static ca.bradj.questown.town.entity.OnboardingBeatPostings.view;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Each onboarding.json batch matches the batch the Java builder posts for
 * that beat: the same quests in the same order, the same reward, and the
 * same effects as it posts.
 */
class OnboardingFileGoldenTest {

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private static Stream<Arguments> labelled(
            Map<String, JavaAndFileBeat> beats,
            String suffix
    ) {
        return beats.entrySet().stream()
                .map(e -> Arguments.of(e.getKey() + suffix, e.getValue()));
    }

    static Stream<Arguments> beats() {
        return Stream.of(
                labelled(dayOne(), ""),
                labelled(afterTheBasics(1), ", beds short"),
                labelled(afterTheBasics(0), ", beds enough")
        ).flatMap(s -> s);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("beats")
    void theFilesBatch_asksForWhatTheJavaBeatAsksFor(
            String beat,
            JavaAndFileBeat b
    ) {
        assertEquals(b.java().quests(), b.file().quests(), beat);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("beats")
    void theFilesBatch_givesWhatTheJavaBeatGives(
            String beat,
            JavaAndFileBeat b
    ) {
        assertEquals(b.java().gives(), b.file().gives(), beat);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("beats")
    void theFilesBatch_postsWithTheJavaBeatsEffects(
            String beat,
            JavaAndFileBeat b
    ) {
        assertEquals(b.java().triggers(), b.file().triggers(), beat);
        assertEquals(b.java().messages(), b.file().messages(), beat);
        assertEquals(
                b.java().blocksOfProgress(), b.file().blocksOfProgress(), beat
        );
    }

    @Test
    void aJavaPostedCookBatch_isTagged_soTheFollowUpsQuestsDoneSeesIt() {
        TownQuests town = TutorialPhaseFixtures.questsAtPhase2_5();
        TestTutorialTownView view = view(2, 0).build();
        town.addTutorialBatches(view);
        completeAll(town, JobID.toRL(TownQuests.ONBOARDING_COOK_JOB));
        QuestPath.QuestRef cookJobChange = onboarding()
                .batch(OnboardingPaths.COOK_FOLLOW_UP_BATCH).orElseThrow()
                .when().questsDone().get(0);

        assertEquals(true, PathBatches.isDone(
                view, town.questBatches.getAll(), cookJobChange
        ));
    }

    @Test
    void everyBatchOfTheFile_isComparedWithAJavaBeat_soNoneGoesUnchecked() {
        Set<String> covered = new HashSet<>(dayOne().keySet());
        covered.addAll(afterTheBasics(1).keySet());

        assertEquals(
                Set.copyOf(onboarding().batches().stream()
                        .map(QuestPath.Batch::id).toList()),
                covered
        );
    }
}
