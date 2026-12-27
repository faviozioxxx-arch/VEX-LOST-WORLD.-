package ru.vex.lostworld;

import org.bukkit.command.*;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import java.util.*;
import java.util.concurrent.CompletableFuture;

public final class VEXLostWorld extends JavaPlugin implements CommandExecutor {
    private PlayerDataManager data;
    private StoryManager story;
    private DialogueManager dialogue;
    private GeminiManager gemini;

    @Override public void onEnable() {
        saveDefaultConfig();
        data = new PlayerDataManager(getDataFolder().toPath());
        data.load().whenComplete((v, error) -> getLogger().info(error == null
                ? "Player progress loaded." : "Progress load failed: " + error.getMessage()));
        List<String> configured = getConfig().getStringList("gemini.keys");
        ApiKeyManager keyManager = new ApiKeyManager(configured,
                getConfig().getLong("gemini.key-cooldown-seconds", 60));
        gemini = new GeminiManager(keyManager,
                getConfig().getString("gemini.endpoint"),
                getConfig().getString("gemini.model", "gemini-2.5-flash"),
                getConfig().getInt("gemini.timeout-seconds", 18),
                getConfig().getInt("gemini.max-output-tokens", 180),
                getConfig().getInt("gemini.max-input-chars", 700));
        story = new StoryManager(this, data);
        dialogue = new DialogueManager(this, data, gemini);
        Objects.requireNonNull(getCommand("vex")).setExecutor(this);
        Objects.requireNonNull(getCommand("aitest")).setExecutor(this);
        long interval = Math.max(30, getConfig().getLong("story.autosave-seconds", 90));
        getServer().getScheduler().runTaskTimerAsynchronously(this, () ->
                data.saveAll().exceptionally(ex -> { getLogger().warning("Autosave failed: " + ex.getMessage()); return null; }),
                interval * 20L, interval * 20L);
        getLogger().info("VEX: LOST WORLD enabled. Configured Gemini keys: " + keyManager.configuredCount());
    }

    @Override public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (command.getName().equalsIgnoreCase("aitest")) {
            if (!sender.hasPermission("vex.admin")) { sender.sendMessage("§cНет прав."); return true; }
            sender.sendMessage("§7Проверяю Gemini API...");
            gemini.test().thenAccept(result -> getServer().getScheduler().runTask(this,
                    () -> sender.sendMessage("§2VEX API: §f" + result)));
            return true;
        }
        if (args.length == 0 || args[0].equalsIgnoreCase("help")) {
            sender.sendMessage("§2VEX: LOST WORLD §7— команды:");
            sender.sendMessage("§f/vex start §7— начать/присоединиться к истории");
            sender.sendMessage("§f/vex status §7— текущая глава и цель");
            sender.sendMessage("§f/vex talk <elian|mira|archivist> <текст>");
            sender.sendMessage("§f/vex choose <твой выбор>");
            sender.sendMessage("§f/vex admin chapter <1-8> §7— сменить главу");
            return true;
        }
        if (!(sender instanceof Player p)) { sender.sendMessage("Команда доступна игроку."); return true; }
        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "start" -> story.start(p);
            case "status" -> story.showStatus(p);
            case "choose" -> {
                if (args.length < 2) p.sendMessage("§cИспользование: /vex choose <выбор>");
                else story.choose(p, String.join(" ", Arrays.copyOfRange(args, 1, args.length)));
            }
            case "talk" -> {
                if (args.length < 3) p.sendMessage("§cИспользование: /vex talk <персонаж> <сообщение>");
                else dialogue.talk(p, args[1], String.join(" ", Arrays.copyOfRange(args, 2, args.length)));
            }
            case "admin" -> {
                if (!p.hasPermission("vex.admin")) { p.sendMessage("§cНет прав."); break; }
                if (args.length == 3 && args[1].equalsIgnoreCase("chapter")) {
                    try { story.setChapter(Integer.parseInt(args[2])); }
                    catch (NumberFormatException ex) { p.sendMessage("§cНомер главы должен быть от 1 до 8."); }
                } else p.sendMessage("§c/vex admin chapter <1-8>");
            }
            default -> p.sendMessage("§cНеизвестная команда. /vex help");
        }
        return true;
    }

    @Override public void onDisable() {
        if (data != null) {
            try { data.shutdown(); } catch (Exception ex) { getLogger().warning("Final save failed: " + ex.getMessage()); }
        }
    }
}
