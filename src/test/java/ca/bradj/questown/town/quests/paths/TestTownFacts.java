package ca.bradj.questown.town.quests.paths;

record TestTownFacts(int villagerCount) implements TownFacts {

    static TestTownFacts withVillagers(int count) {
        return new TestTownFacts(count);
    }
}
