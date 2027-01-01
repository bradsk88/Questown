package ca.bradj.questown.town.entity;

import ca.bradj.questown.town.quests.MCQuest;
import ca.bradj.questown.town.special.SpecialQuests;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * QuestCardTooltip shows a quest's flavor text in place of its
 * Quest.QuestType text, so the gate card's flavor text is one short
 * sentence.
 */
class TownQuestsGateFlavorTest {

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void newlyPlacedFlag_gateFlavorIsOneSentence_becauseItReplacesTypeText() {
        TownQuests quests = OnboardingFilesOnDisk.townQuests();

        TownQuests.setUpQuestsForNewlyPlacedFlag(
                TutorialPhaseFixtures.facts(quests, 0).build(), quests
        );

        MCQuest gate = quests.questBatches.getAll().stream()
                .filter(q -> SpecialQuests.TOWN_GATE.equals(q.getWantedId()))
                .findFirst()
                .orElseThrow();
        assertEquals(
                "Craft a welcome mat and place it at your town's gate.",
                gate.getFlavorText()
        );
    }
}
