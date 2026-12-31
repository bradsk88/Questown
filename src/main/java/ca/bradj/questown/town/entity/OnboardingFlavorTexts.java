package ca.bradj.questown.town.entity;

/** Onboarding flavor texts built from the town's live state. */
final class OnboardingFlavorTexts {

    private OnboardingFlavorTexts() {
    }

    static String topNeedRoom(String itemName, String producer) {
        return "Your town keeps running out of " + itemName + ". A " + producer
                + " can make it. Build the " + producer
                + " room and register its door.";
    }
}
