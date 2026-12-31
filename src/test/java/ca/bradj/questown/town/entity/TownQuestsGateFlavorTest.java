package ca.bradj.questown.town.entity;

import ca.bradj.questown.town.quests.MCQuest;
import ca.bradj.questown.town.special.SpecialQuests;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** The town gate card's flavor text replaces its fixed hint, so it stays as short as the hint. */
class TownQuestsGateFlavorTest {

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void newlyPlacedFlag_gateQuestAsksForAWelcomeMatAtTheGate() {
        TownQuests quests = new TownQuests();

        TownQuests.setUpQuestsForNewlyPlacedFlag(null, quests);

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
