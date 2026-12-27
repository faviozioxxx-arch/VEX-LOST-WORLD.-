package ru.vex.lostworld;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

public final class ApiKeyManager {
    private final List<String> keys;
    private final Map<String, Long> cooldownUntil = new ConcurrentHashMap<>();
    private final AtomicInteger cursor = new AtomicInteger();
    private final long cooldownMillis;

    public ApiKeyManager(List<String> configured, long cooldownSeconds) {
        this.keys = configured.stream().filter(k -> k != null && !k.isBlank())
                .filter(k -> !k.startsWith("PUT_GEMINI_KEY")).toList();
        this.cooldownMillis = Math.max(10, cooldownSeconds) * 1000L;
    }

    public synchronized List<String> availableInRotation() {
        if (keys.isEmpty()) return List.of();
        long now = System.currentTimeMillis();
        List<String> result = new ArrayList<>();
        int start = Math.floorMod(cursor.getAndIncrement(), keys.size());
        for (int i = 0; i < keys.size(); i++) {
            String key = keys.get((start + i) % keys.size());
            if (cooldownUntil.getOrDefault(key, 0L) <= now) result.add(key);
        }
        return result;
    }

    public void markCoolingDown(String key) {
        cooldownUntil.put(key, System.currentTimeMillis() + cooldownMillis);
    }

    public int configuredCount() { return keys.size(); }
}
