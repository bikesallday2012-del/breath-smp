package gg.breathsmp;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Saves each player's ability and cooldown to config/breath_smp/players.json. */
final class DataStore {
    static final class Entry {
        String ability;
        long cooldownUntil;
    }

    private final Gson gson = new GsonBuilder().setPrettyPrinting().create();
    private final Path file = FabricLoader.getInstance().getConfigDir()
            .resolve("breath_smp").resolve("players.json");
    private final Map<UUID, Entry> players = new HashMap<>();
    private boolean dirty;

    void load() {
        players.clear();
        if (!Files.exists(file)) return;
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            Map<UUID, Entry> loaded = gson.fromJson(reader,
                    new TypeToken<Map<UUID, Entry>>() {}.getType());
            if (loaded != null) players.putAll(loaded);
        } catch (IOException e) {
            throw new UncheckedIOException("Could not read " + file, e);
        } catch (RuntimeException e) {
            // Stop here rather than overwrite everyone's abilities with new random ones.
            throw new IllegalStateException(file + " is damaged. Fix or delete it, then restart.", e);
        }
    }

    Entry get(UUID id) {
        return players.get(id);
    }

    Entry create(UUID id) {
        return players.computeIfAbsent(id, k -> new Entry());
    }

    void markDirty() {
        dirty = true;
    }

    void save() {
        if (!dirty) return;
        try {
            Files.createDirectories(file.getParent());
            Path temp = file.resolveSibling("players.json.tmp");
            try (Writer writer = Files.newBufferedWriter(temp, StandardCharsets.UTF_8)) {
                gson.toJson(players, writer);
            }
            Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
            dirty = false;
        } catch (IOException e) {
            BreathSmp.LOGGER.error("Could not save {}", file, e);
        }
    }
}
