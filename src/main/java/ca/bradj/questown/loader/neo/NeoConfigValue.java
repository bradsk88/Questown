package ca.bradj.questown.loader.neo;

import ca.bradj.questown.loader.MutableConfigValue;
import net.neoforged.neoforge.common.ModConfigSpec;
import org.jetbrains.annotations.Nullable;

public final class NeoConfigValue<T> implements MutableConfigValue<T> {
    private final ModConfigSpec.ConfigValue<T> value;

    public NeoConfigValue(ModConfigSpec.ConfigValue<T> value) {
        this.value = value;
    }

    @Nullable
    @Override
    public T get() {
        return value.get();
    }

    @Nullable
    @Override
    public T getDefault() {
        return value.getDefault();
    }

    @Override
    public void setAndSave(T v) {
        value.set(v);
        value.save();
    }
}
