package ca.bradj.questown.gui;

import net.minecraft.core.BlockPos;
import org.jetbrains.annotations.Nullable;

/**
 * An open menu whose change-root tab behaviour carries over to the villager
 * menu the player opens from it. The server reads it from the player's open
 * menu, so a client can't choose its own behaviour.
 */
public interface PassesOnChangeRootTab {

    ChangeRootTabBehaviour changeRootTabFor(@Nullable BlockPos villagerFlagPos);
}
