package ca.bradj.questown.gui.villager.advancements;

import ca.bradj.questown.jobs.JobID;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class VillagerAdvancementsTest {

    @BeforeAll
    static void boot() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void rootIcon_isEmpty_forARootTheClientHasNotHeardOf() {
        Assertions.assertTrue(
                VillagerAdvancements.rootIcon("never_registered").isEmpty()
        );
    }

    @Test
    void rootIcon_isEmpty_whileTheRootsIconIsNotSynced() {
        VillagerAdvancements.registerOnClientSide(
                new JobID("icon_not_synced", "icon_not_synced"), null
        );

        Assertions.assertTrue(
                VillagerAdvancements.rootIcon("icon_not_synced").isEmpty()
        );
    }
}
