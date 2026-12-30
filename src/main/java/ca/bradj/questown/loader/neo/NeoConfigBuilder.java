package ca.bradj.questown.loader.neo;

import ca.bradj.questown.loader.ConfigBuilder;
import ca.bradj.questown.loader.ConfigSpec;
import ca.bradj.questown.loader.ConfigValue;
import ca.bradj.questown.loader.MutableConfigValue;
import net.neoforged.neoforge.common.ModConfigSpec;

/** The NeoForge {@link ConfigBuilder}, over {@code ModConfigSpec.Builder}. */
public final class NeoConfigBuilder implements ConfigBuilder {
    private final ModConfigSpec.Builder builder;

    public NeoConfigBuilder() {
        this.builder = new ModConfigSpec.Builder();
    }

    @Override
    public ConfigBuilder push(String path) {
        builder.push(path);
        return this;
    }

    @Override
    public ConfigBuilder pop() {
        builder.pop();
        return this;
    }

    @Override
    public ConfigBuilder comment(String comment) {
        builder.comment(comment);
        return this;
    }

    @Override
    public <T> ConfigValue<T> define(String name, T defaultVal) {
        return new NeoConfigValue<>(builder.define(name, defaultVal));
    }

    @Override
    public <T> MutableConfigValue<T> defineMutable(String name, T defaultVal) {
        return new NeoConfigValue<>(builder.define(name, defaultVal));
    }

    @Override
    public <T extends Comparable<T>> ConfigValue<T> defineInRange(String name, T defaultVal, T min, T max) {
        if (defaultVal instanceof Integer) {
            return (ConfigValue<T>) (ConfigValue<?>) new NeoConfigValue<>(builder.defineInRange(name, (Integer) defaultVal, (Integer) min, (Integer) max));
        }
        if (defaultVal instanceof Long) {
            return (ConfigValue<T>) (ConfigValue<?>) new NeoConfigValue<>(builder.defineInRange(name, (Long) defaultVal, (Long) min, (Long) max));
        }
        if (defaultVal instanceof Double) {
            return (ConfigValue<T>) (ConfigValue<?>) new NeoConfigValue<>(builder.defineInRange(name, (Double) defaultVal, (Double) min, (Double) max));
        }
        throw new UnsupportedOperationException("Neo defineInRange: unsupported value type " + defaultVal.getClass());
    }

    @Override
    public ConfigSpec build() {
        return new NeoConfigSpec(builder.build());
    }
}
