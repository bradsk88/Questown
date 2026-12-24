package ca.bradj.questown.town;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.List;

class MatAwayListTest {

    private record V(String name, String job, boolean away) {
    }

    @Test
    void listsAwayVillagersWhoseJobLeavesByTheMat_only() {
        List<V> vs = List.of(
                new V("Villager 3", "Hunter", true),
                new V("Villager 1", "Gatherer", true),
                new V("Villager 2", "Miner", true),
                new V("Villager 4", "Hunter", false)
        );
        List<String> got = MatAwayList.entries(
                vs,
                V::away,
                v -> !v.job().equals("Miner"),
                v -> v.name() + " (" + v.job() + ")"
        );
        Assertions.assertEquals(List.of("Villager 1 (Gatherer)", "Villager 3 (Hunter)"), got);
    }
}
