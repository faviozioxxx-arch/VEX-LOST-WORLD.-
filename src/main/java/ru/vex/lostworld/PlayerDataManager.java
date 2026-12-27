package ru.vex.lostworld;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class PlayerDataManager {
    public static final class PlayerProgress {
        public int chapter = 1;
        public String objective = "Найти источник радиосигнала.";
        public Set<String> flags = new LinkedHashSet<>();
        public List<String> history = new ArrayList<>();
        public Map<String, String> choices = new LinkedHashMap<>();
    }
    public static final class SharedProgress {
        public int chapter = 1;
        public Set<String> flags = new LinkedHashSet<>();
        public Map<String, String> jointChoices = new LinkedHashMap<>();
        public UUID playerOne;
        public UUID playerTwo;
    }

    private final Path folder;
    private final Gson gson = new GsonBuilder().setPrettyPrinting().create();
    private final ExecutorService io = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "VEX-Storage"); t.setDaemon(true); return t;
    });
    private final Map<UUID, PlayerProgress> players = new HashMap<>();
    private SharedProgress shared = new SharedProgress();

    public PlayerDataManager(Path dataFolder) {
        folder = dataFolder.resolve("progress");
    }
    public synchronized PlayerProgress get(UUID id) {
        return players.computeIfAbsent(id, k -> new PlayerProgress());
    }
    public synchronized SharedProgress shared() { return shared; }

    public CompletableFuture<Void> load() {
        return CompletableFuture.runAsync(() -> {
            try {
                Files.createDirectories(folder);
                Path sharedFile = folder.resolve("shared.json");
                if (Files.exists(sharedFile)) {
                    SharedProgress loaded = gson.fromJson(Files.readString(sharedFile), SharedProgress.class);
                    if (loaded != null) shared = loaded;
                }
                try (DirectoryStream<Path> stream = Files.newDirectoryStream(folder, "*.json")) {
                    for (Path p : stream) {
                        if (p.getFileName().toString().equals("shared.json")) continue;
                        String name = p.getFileName().toString().replace(".json", "");
                        try {
                            UUID id = UUID.fromString(name);
                            PlayerProgress data = gson.fromJson(Files.readString(p), PlayerProgress.class);
                            if (data != null) players.put(id, data);
                        } catch (IllegalArgumentException ignored) { }
                    }
                }
            } catch (IOException e) { throw new RuntimeException("Cannot load VEX progress", e); }
        }, io);
    }

    public CompletableFuture<Void> saveAll() {
        final Map<UUID, PlayerProgress> playerCopy;
        final SharedProgress sharedCopy;
        synchronized (this) {
            playerCopy = new HashMap<>();
            players.forEach((id, p) -> playerCopy.put(id, gson.fromJson(gson.toJson(p), PlayerProgress.class)));
            sharedCopy = gson.fromJson(gson.toJson(shared), SharedProgress.class);
        }
        return CompletableFuture.runAsync(() -> {
            try {
                Files.createDirectories(folder);
                Files.writeString(folder.resolve("shared.json"), gson.toJson(sharedCopy), StandardCharsets.UTF_8);
                for (var entry : playerCopy.entrySet())
                    Files.writeString(folder.resolve(entry.getKey() + ".json"), gson.toJson(entry.getValue()), StandardCharsets.UTF_8);
            } catch (IOException e) { throw new RuntimeException("Cannot save VEX progress", e); }
        }, io);
    }

    public void shutdown() {
        try { saveAll().join(); } finally { io.shutdown(); }
    }
}
