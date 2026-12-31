package ca.bradj.questown.town.entity;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class OnboardingFlavorTextsTest {

    @Test
    void topNeedRoom_namesTheItemAndTheProducer() {
        assertEquals(
                "Your town keeps running out of Coal. A miner can make it. "
                        + "Build the miner room and register its door.",
                OnboardingFlavorTexts.topNeedRoom("Coal", "miner"));
    }
}
