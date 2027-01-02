package ca.bradj.questown;

import ca.bradj.questown.jobs.JobID;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/** Reads roots and jobs from table-test cells: space-separated, '' for none. */
public final class RootsCsv {

    private RootsCsv() {
    }

    public static List<String> roots(String spaced) {
        if (spaced.isEmpty()) {
            return List.of();
        }
        return Arrays.asList(spaced.split(" "));
    }

    public static Optional<String> root(String cell) {
        if (cell.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(cell);
    }

    /** A {@code root/job} cell. */
    public static Optional<JobID> job(String cell) {
        if (cell.isEmpty()) {
            return Optional.empty();
        }
        String[] parts = cell.split("/");
        return Optional.of(new JobID(parts[0], parts[1]));
    }

    public static List<JobID> jobs(String spaced) {
        return roots(spaced).stream()
                .map(j -> job(j).orElseThrow())
                .toList();
    }
}
