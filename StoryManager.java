package ru.vex.lostworld;

import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import java.util.*;

public final class StoryManager {
    private final JavaPlugin plugin;
    private final PlayerDataManager data;
    private final Map<Integer, String> titles = Map.of(
            1, "Сигнал из-под земли", 2, "Станция, которой нет на карте",
            3, "Голоса в проводах", 4, "Архив ошибок", 5, "Человек из предыдущей версии",
            6, "Граница памяти", 7, "Последний протокол", 8, "Место, где заканчивается сигнал");
    private final Map<Integer, String> objectives = Map.of(
            1, "Найти источник радиосигнала и получить жетон с датой из будущего.",
            2, "Восстановить питание трёх отсеков и открыть карту нижних уровней.",
            3, "Проверить радиопередачи Миры и выяснить, кто отвечает.",
            4, "Собрать фрагменты записей о предыдущих экспедициях.",
            5, "Раскрыть часть прошлого Элиана и последствия старого выбора.",
            6, "Решить, какие воспоминания сохранить, а какие стереть.",
            7, "Согласовать план двух игроков и подготовить финальный переход.",
            8, "Сделать финальный совместный выбор.");
    public StoryManager(JavaPlugin plugin, PlayerDataManager data) { this.plugin = plugin; this.data = data; }

    public void start(Player player) {
        var shared = data.shared();
        if (shared.playerOne == null) shared.playerOne = player.getUniqueId();
        else if (!shared.playerOne.equals(player.getUniqueId()) && shared.playerTwo == null)
            shared.playerTwo = player.getUniqueId();
        if (!isParticipant(player.getUniqueId())) {
            player.sendMessage("§cВ этой истории уже зарегистрированы два участника.");
            return;
        }
        announce("§8[§2VEX§8] §fСигнал найден. История начинается для двух путешественников.");
        titleAll("ГЛАВА 1", "Сигнал из-под земли");
        player.playSound(player.getLocation(), Sound.AMBIENT_CAVE, 0.7f, 0.65f);
        player.sendMessage("§7Твоя задача: §f" + objectives.get(data.shared().chapter));
    }
    public boolean isParticipant(UUID id) {
        var s = data.shared();
        return id.equals(s.playerOne) || id.equals(s.playerTwo);
    }
    public void advanceIfReady(Player player, String flag) {
        if (!isParticipant(player.getUniqueId())) return;
        var shared = data.shared();
        shared.flags.add(flag);
        // Chapter advancement is intentionally admin/story-event driven, not controlled by AI output.
        player.sendMessage("§2Сюжетная отметка сохранена: §f" + flag);
    }
    public void showStatus(Player p) {
        var s = data.shared();
        p.sendMessage("§8§m--------------------------------");
        p.sendMessage("§2VEX: LOST WORLD §7— §fГлава " + s.chapter + "/8");
        p.sendMessage("§f" + titles.getOrDefault(s.chapter, "Неизвестная глава"));
        p.sendMessage("§7Цель: §f" + objectives.getOrDefault(s.chapter, "—"));
        p.sendMessage("§7Общие найденные отметки: §f" + s.flags.size());
        p.sendMessage("§8§m--------------------------------");
    }
    public void choose(Player p, String choice) {
        if (!isParticipant(p.getUniqueId())) { p.sendMessage("§cСначала зарегистрируйся через /vex start."); return; }
        String clean = choice.length() > 120 ? choice.substring(0, 120) : choice;
        data.shared().jointChoices.put(p.getUniqueId().toString(), clean);
        announce("§8[§2VEX§8] §7" + p.getName() + " зафиксировал выбор. Он повлияет на дальнейшую историю.");
    }
    public void announce(String message) {
        for (Player p : Bukkit.getOnlinePlayers()) if (isParticipant(p.getUniqueId())) p.sendMessage(message);
    }
    private void titleAll(String title, String subtitle) {
        for (Player p : Bukkit.getOnlinePlayers()) if (isParticipant(p.getUniqueId()))
            p.sendTitle("§2" + title, "§f" + subtitle, 10, 70, 20);
    }
    public void setChapter(int chapter) {
        if (chapter < 1 || chapter > 8) return;
        data.shared().chapter = chapter;
        data.shared().flags.clear();
        announce("§8[§2VEX§8] §fНовая глава: §2" + titles.get(chapter));
        for (Player p : Bukkit.getOnlinePlayers()) if (isParticipant(p.getUniqueId()))
            p.sendMessage("§7Цель: §f" + objectives.get(chapter));
    }
}
