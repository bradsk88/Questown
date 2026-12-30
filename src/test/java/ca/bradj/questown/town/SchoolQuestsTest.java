package ca.bradj.questown.town;

import ca.bradj.questown.jobs.JobID;
import ca.bradj.questown.town.quests.MCQuest;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.Optional;
import java.util.UUID;

class SchoolQuestsTest {

    @ParameterizedTest
    @CsvSource({
            "miner, false, true",
            "crafter, false, true",
            "miner, true, false",
            "cook, false, false",
            "hunter, false, false",
            "gatherer, false, false",
    })
    void schoolFirst_asksOnceForProfessionsOnlyASchoolTeaches(
            String root,
            boolean schoolQuestPosted,
            boolean expectSchoolQuest
    ) {
        Optional<MCQuest> school = SchoolQuests.schoolFirst(
                UUID.randomUUID(),
                new JobID(root, "any"),
                schoolQuestPosted
        );

        Assertions.assertEquals(expectSchoolQuest, school.isPresent());
    }

    @Test
    void schoolFirst_postsARoomQuestForTheSchoolRecipe() {
        MCQuest school = SchoolQuests.schoolFirst(
                UUID.randomUUID(), new JobID("miner", "any"), false
        ).orElseThrow();

        Assertions.assertTrue(SchoolQuests.isSchoolQuest(school));
    }

    @ParameterizedTest
    @CsvSource({
            "miner, true",
            "cook, false",
    })
    void jobChangeFlavorText_pointsAtTheLecternOnlyWhenASchoolTeachesIt(
            String root,
            boolean expectLectern
    ) {
        String text = SchoolQuests.jobChangeFlavorText(new JobID(root, "x"));

        Assertions.assertEquals(expectLectern, text.contains("lectern"));
    }
}
