package ca.bradj.questown.jobs;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** The job files whose work ends by putting an item into a container. */
public final class StockJobFiles {

    private static final Path JOBS =
            Path.of("src/main/resources/data/questown/questown_jobs");
    private static final Gson GSON = new Gson();

    private StockJobFiles() {
    }

    /** File name (without .json) to job JSON, in file name order. */
    public static Map<String, JsonObject> fillingAContainer() {
        Map<String, JsonObject> out = new LinkedHashMap<>();
        for (Path f : jsonFiles()) {
            JsonObject job = read(f);
            boolean hasSpecial = job.has("special");
            if (hasSpecial && hasAddItemToContainerRule(special(job))) {
                out.put(f.getFileName().toString().replace(".json", ""), job);
            }
        }
        return out;
    }

    public static String blockId(JsonObject job) {
        return job.getAsJsonObject("block").get("id").getAsString();
    }

    public static JobID jobId(JsonObject job) {
        String[] parts = job.get("id").getAsString().split("/");
        return new JobID(parts[0], parts[1]);
    }

    private static JsonArray special(JsonObject job) {
        return job.getAsJsonArray("special");
    }

    private static boolean hasAddItemToContainerRule(JsonArray special) {
        for (JsonElement s : special) {
            JsonArray rules = s.getAsJsonObject().getAsJsonArray("rules");
            for (JsonElement r : rules) {
                if ("add_item_to_container".equals(r.getAsString())) {
                    return true;
                }
            }
        }
        return false;
    }

    private static List<Path> jsonFiles() {
        try (var files = Files.list(JOBS)) {
            return files.filter(p -> p.toString().endsWith(".json"))
                        .sorted()
                        .toList();
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to list " + JOBS, e);
        }
    }

    private static JsonObject read(Path file) {
        try {
            String json = Files.readString(file, StandardCharsets.UTF_8);
            return GSON.fromJson(json, JsonObject.class);
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to read " + file, e);
        }
    }
}
