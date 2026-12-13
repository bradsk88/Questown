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

        assertEquals("menu.common.job_name", translationKeyOfArg(msg, 1));
    }

    private static String translationKeyOfArg(Component msg, int i) {
        Component arg = (Component) ((TranslatableContents) msg.getContents()).getArgs()[i];
        return ((TranslatableContents) arg.getContents()).getKey();
    }
}
