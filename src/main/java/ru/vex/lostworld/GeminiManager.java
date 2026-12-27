package ru.vex.lostworld;

import com.google.gson.*;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.*;

public final class GeminiManager {
    private final HttpClient client;
    private final ApiKeyManager keys;
    private final String endpoint;
    private final String model;
    private final int maxTokens;
    private final int maxInputChars;

    public GeminiManager(ApiKeyManager keys, String endpoint, String model, int timeout,
                         int maxTokens, int maxInputChars) {
        this.keys = keys; this.endpoint = endpoint; this.model = model;
        this.maxTokens = maxTokens; this.maxInputChars = maxInputChars;
        this.client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(timeout))
                .followRedirects(HttpClient.Redirect.NEVER).build();
    }

    public CompletableFuture<String> reply(String systemPrompt, String userText) {
        if (keys.configuredCount() == 0) return CompletableFuture.completedFuture(
                "Радио шипит. Кажется, канал временно недоступен.");
        String safeInput = userText.length() > maxInputChars ? userText.substring(0, maxInputChars) : userText;
        return tryKey(keys.availableInRotation(), 0, systemPrompt, safeInput);
    }

    private CompletableFuture<String> tryKey(List<String> available, int index, String system, String user) {
        if (index >= available.size()) return CompletableFuture.completedFuture(
                "Связь прервалась. Попробуйте поговорить ещё раз чуть позже.");
        String key = available.get(index);
        JsonObject body = new JsonObject();
        JsonArray contents = new JsonArray();
        JsonObject content = new JsonObject(); JsonArray parts = new JsonArray();
        JsonObject part = new JsonObject();
        part.addProperty("text", "Контекст персонажа: " + system + "\n\nСообщение игрока: " + user);
        parts.add(part); content.add("parts", parts); contents.add(content);
        body.add("contents", contents);
        JsonObject generation = new JsonObject();
        generation.addProperty("maxOutputTokens", maxTokens);
        generation.addProperty("temperature", 0.85);
        body.add("generationConfig", generation);

        String url = endpoint.replace("{model}", model) + "?key=" + key;
        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(20)).header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body.toString())).build();

        return client.sendAsync(request, HttpResponse.BodyHandlers.ofString())
                .handle((response, error) -> {
                    if (error != null) return tryKey(available, index + 1, system, user);
                    int code = response.statusCode();
                    if (code == 429 || code == 403 || code == 400) {
                        keys.markCoolingDown(key);
                        return tryKey(available, index + 1, system, user);
                    }
                    if (code < 200 || code >= 300) return CompletableFuture.completedFuture(
                            "Архивариус: запрос не прошёл. Код канала " + code + ".");
                    try {
                        JsonObject root = JsonParser.parseString(response.body()).getAsJsonObject();
                        String text = root.getAsJsonArray("candidates").get(0).getAsJsonObject()
                                .getAsJsonObject("content").getAsJsonArray("parts").get(0)
                                .getAsJsonObject().get("text").getAsString();
                        return CompletableFuture.completedFuture(text);
                    } catch (Exception ex) {
                        return CompletableFuture.completedFuture("Радио передало неразборчивый ответ.");
                    }
                }).thenCompose(x -> x);
    }

    public CompletableFuture<String> test() {
        return reply("Ты диагностический канал. Ответь коротко: VEX API OK.", "Проверь соединение.");
    }
}
