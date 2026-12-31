package ca.bradj.questown.town.entity;

import com.google.common.collect.ImmutableSet;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Set;

/** The roots this town's villagers got from a random job change roll. */
final class RolledRoots {

    private final Set<String> roots = new LinkedHashSet<>();

    void add(String root) {
        roots.add(root);
    }

    void restore(Collection<String> saved) {
        roots.clear();
        roots.addAll(saved);
    }

    ImmutableSet<String> roots() {
        return ImmutableSet.copyOf(roots);
    }
}
