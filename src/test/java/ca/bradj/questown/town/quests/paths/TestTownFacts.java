package ca.bradj.questown.town.quests.paths;

import java.util.Set;

/** A town as {@code when} conditions see it, set by each test. */
record TestTownFacts(
        int villagerCount,
        Set<String> roots,
        int bedroomQuestsNeeded,
        Set<QuestPath.QuestRef> done
) implements TownFacts {

    TestTownFacts {
        roots = Set.copyOf(roots);
        done = Set.copyOf(done);
    }

    static TestTownFacts withVillagers(int count) {
        return new TestTownFacts(count, Set.of(), 0, Set.of());
    }

    @Override
    public boolean anyVillagerOnRoot(String rootId) {
        return roots.contains(rootId);
    }

    @Override
    public boolean questDone(QuestPath.QuestRef ref) {
        return done.contains(ref);
    }
}
