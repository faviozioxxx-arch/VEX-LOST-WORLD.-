package ru.vex.lostworld;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import java.util.*;

public final class DialogueManager {
    private final JavaPlugin plugin;
    private final PlayerDataManager data;
    private final GeminiManager gemini;
    private final Map<String, String> characters = Map.of(
            "elian", "Элиан — спокойный, наблюдательный проводник. Он скрывает прошлую попытку выбраться из этого мира. Не раскрывай тайну сразу.",
            "mira", "Мира — резкая, находчивая механик. Она слышит по радио неизвестного собеседника. Недоверчива, но заботлива.",
            "archivist", "Архивариус — вежливая система наблюдения, которая научилась бояться. Говорит точно и формально.");
    public DialogueManager(JavaPlugin plugin, PlayerDataManager data, GeminiManager gemini) {
        this.plugin = plugin; this.data = data; this.gemini = gemini;
    }
    public void talk(Player player, String character, String message) {
        String key = character.toLowerCase(Locale.ROOT);
        String prompt = characters.get(key);
        if (prompt == null) { player.sendMessage("§cПерсонаж не найден. Доступны: elian, mira, archivist."); return; }
        if (!Objects.equals(data.shared().playerOne, player.getUniqueId())
                && !Objects.equals(data.shared().playerTwo, player.getUniqueId())) {
            player.sendMessage("§cСначала начни историю: /vex start"); return;
        }
        var progress = data.get(player.getUniqueId());
        String context = prompt + "\nТекущая глава: " + data.shared().chapter
                + "\nОбщие события: " + String.join(", ", data.shared().flags)
                + "\nНедавние реплики: " + String.join(" | ", progress.history);
        player.sendMessage("§8[" + key + "] §7собеседник обдумывает ответ...");
        gemini.reply(context, message).thenAccept(reply -> Bukkit.getScheduler().runTask(plugin, () -> {
            if (!player.isOnline()) return;
            player.sendMessage("§2" + key + " §8» §f" + reply);
            progress.history.add("Игрок: " + message);
            progress.history.add(key + ": " + reply);
            int max = 20;
            while (progress.history.size() > max) progress.history.remove(0);
        }));
    }
}
