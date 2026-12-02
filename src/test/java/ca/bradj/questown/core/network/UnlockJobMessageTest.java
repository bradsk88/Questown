package ca.bradj.questown.core.network;

import ca.bradj.questown.jobs.JobID;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class UnlockJobMessageTest {

    @Test
    void unlockedMessage_namesTheJob_notItsId() {
        Component msg = UnlockJobMessage.unlockedMessage(
                Component.literal("Dev"), new JobID("cook", "potato"), "Villager 2"
        );

        TranslatableContents contents = (TranslatableContents) msg.getContents();
        Component job = (Component) contents.getArgs()[1];
        assertEquals("menu.common.job_name", ((TranslatableContents) job.getContents()).getKey());
    }
}
