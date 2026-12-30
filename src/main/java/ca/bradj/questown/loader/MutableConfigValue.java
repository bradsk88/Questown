package ca.bradj.questown.loader;

/** A {@link ConfigValue} the game itself may change, such as a client toggle. */
public interface MutableConfigValue<T> extends ConfigValue<T> {
    /** Sets the value and writes the config file. */
    void setAndSave(T value);
}
