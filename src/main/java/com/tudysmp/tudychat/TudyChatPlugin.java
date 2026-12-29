package com.tudysmp.tudychat;

import com.tudysmp.tudychat.service.MessageService;
import com.tudysmp.tudychat.util.UpdateChecker;
import io.papermc.paper.chat.ChatRenderer;
import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextReplacementConfig;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.Sound;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class TudyChatPlugin extends JavaPlugin implements TabExecutor, Listener {

    private static final Pattern MENTION_PATTERN = Pattern.compile("@([a-zA-Z0-9_]{3,16})");
    private static final PlainTextComponentSerializer PLAIN = PlainTextComponentSerializer.plainText();

    private MessageService messageService;
    private NamespacedKey mentionsKey;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        getConfig().options().copyDefaults(true);
        saveConfig();

        this.mentionsKey = new NamespacedKey(this, "mentions_enabled");
        this.messageService = new MessageService(this);

        getServer().getPluginManager().registerEvents(this, this);

        for (String cmdName : List.of("mentiontoggle", "tudychat")) {
            PluginCommand cmd = getCommand(cmdName);
            if (cmd != null) {
                cmd.setExecutor(this);
                cmd.setTabCompleter(this);
            }
        }

        new UpdateChecker(this).checkAsync();
        getComponentLogger().info(Component.text("TudyChat enabled!", NamedTextColor.AQUA));
    }

    public boolean isMentionsEnabled(UUID uuid) {
        Player player = Bukkit.getPlayer(uuid);
        if (player == null) return true;
        Byte val = player.getPersistentDataContainer().get(mentionsKey, PersistentDataType.BYTE);
        return val == null || val != 0;
    }

    public boolean toggleMentions(UUID uuid) {
        boolean next = !isMentionsEnabled(uuid);
        Player player = Bukkit.getPlayer(uuid);
        if (player != null && player.isOnline()) {
            player.getPersistentDataContainer().set(mentionsKey, PersistentDataType.BYTE, (byte) (next ? 1 : 0));
        }
        return next;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onAsyncChat(AsyncChatEvent event) {
        Player sender = event.getPlayer();

        // 1. Mentions (@player)
        if (getConfig().getBoolean("mentions.enabled", true)) {
            String plain = PLAIN.serialize(event.message());
            Matcher matcher = MENTION_PATTERN.matcher(plain);
            Set<UUID> notified = new HashSet<>();
            Component updatedMessage = event.message();
            String highlightRaw = getConfig().getString("mentions.highlight-format", "<aqua>@<player></aqua>");

            while (matcher.find()) {
                String candidateName = matcher.group(1);
                Player mentioned = Bukkit.getPlayerExact(candidateName);
                if (mentioned == null || !mentioned.isOnline() || mentioned.getUniqueId().equals(sender.getUniqueId())) {
                    continue;
                }
                if (!notified.add(mentioned.getUniqueId())) {
                    continue;
                }

                Component replacement = messageService.parse(highlightRaw, Placeholder.unparsed("player", mentioned.getName()));
                updatedMessage = updatedMessage.replaceText(TextReplacementConfig.builder()
                        .match(Pattern.compile("@" + Pattern.quote(candidateName), Pattern.CASE_INSENSITIVE))
                        .replacement(replacement)
                        .build());

                if (isMentionsEnabled(mentioned.getUniqueId())) {
                    mentioned.getScheduler().run(this, t -> {
                        if (mentioned.isOnline()) {
                            messageService.send(mentioned, "mentioned", Placeholder.unparsed("sender", sender.getName()));
                            playMentionSound(mentioned);
                        }
                    }, null);
                }
            }
            event.message(updatedMessage);
        }

        // 2. Clickable / Hoverable chat name
        if (getConfig().getBoolean("chat-click.enabled", true)) {
            String actionType = getConfig().getString("chat-click.action", "SUGGEST_COMMAND").trim().toUpperCase(Locale.ROOT);
            String rawCommand = getConfig().getString("chat-click.command", "/msg <player> ")
                    .replace("<player>", sender.getName());
            String hoverRaw = messageService.getRawText("chat-hover",
                    getConfig().getString("chat-click.hover-text", "<gray>Click to send a private message</gray>"));

            ClickEvent clickEvent = "RUN_COMMAND".equals(actionType)
                    ? ClickEvent.runCommand(rawCommand)
                    : ClickEvent.suggestCommand(rawCommand);
            HoverEvent<Component> hoverEvent = HoverEvent.showText(
                    messageService.parse(hoverRaw, Placeholder.unparsed("player", sender.getName()))
            );

            ChatRenderer previousRenderer = event.renderer();
            event.renderer((source, sourceDisplayName, message, viewer) -> {
                Component decoratedName = sourceDisplayName.clickEvent(clickEvent).hoverEvent(hoverEvent);
                Component rendered = previousRenderer.render(source, decoratedName, message, viewer);
                String name = source.getName();
                String displayPlain = PLAIN.serialize(sourceDisplayName).trim();

                Component result = rendered.replaceText(TextReplacementConfig.builder()
                        .match(Pattern.compile(Pattern.quote(name), Pattern.CASE_INSENSITIVE))
                        .once()
                        .replacement(match -> match.clickEvent(clickEvent).hoverEvent(hoverEvent))
                        .build());

                if (!displayPlain.isEmpty() && !displayPlain.equalsIgnoreCase(name)) {
                    result = result.replaceText(TextReplacementConfig.builder()
                            .match(Pattern.compile(Pattern.quote(displayPlain), Pattern.CASE_INSENSITIVE))
                            .once()
                            .replacement(match -> match.clickEvent(clickEvent).hoverEvent(hoverEvent))
                            .build());
                }

                if (!hasClickEvent(result)) {
                    result = result.clickEvent(clickEvent).hoverEvent(hoverEvent);
                }
                return result;
            });
        }
    }

    private boolean hasClickEvent(Component component) {
        if (component.clickEvent() != null) return true;
        for (Component child : component.children()) {
            if (hasClickEvent(child)) return true;
        }
        return false;
    }

    private void playMentionSound(Player player) {
        if (!isChatSoundsEnabled(player.getUniqueId())) return;
        String soundName = getConfig().getString("mentions.sound", "ENTITY_EXPERIENCE_ORB_PICKUP");
        if (soundName == null || soundName.isBlank()) return;
        String normalized = soundName.trim().toLowerCase(Locale.ROOT).replace('_', '.');
        Sound sound = Registry.SOUNDS.get(NamespacedKey.minecraft(normalized));
        if (sound != null) {
            float vol = (float) getConfig().getDouble("mentions.volume", 0.7);
            float pitch = (float) getConfig().getDouble("mentions.pitch", 1.4);
            player.playSound(player.getLocation(), sound, vol, pitch);
        }
    }

    private boolean isChatSoundsEnabled(UUID uuid) {
        org.bukkit.plugin.Plugin settings = Bukkit.getPluginManager().getPlugin("TudySettings");
        if (settings == null || !settings.isEnabled()) return true;
        try {
            java.lang.reflect.Method m = settings.getClass().getMethod("isChatSoundsEnabled", UUID.class);
            Object res = m.invoke(settings, uuid);
            return !(res instanceof Boolean b) || b;
        } catch (ReflectiveOperationException ignored) {
            return true;
        }
    }

    @Override
    public boolean onCommand(
            @NotNull CommandSender sender,
            @NotNull Command command,
            @NotNull String label,
            @NotNull String[] args
    ) {
        if ("tudychat".equalsIgnoreCase(command.getName())) {
            if (!sender.hasPermission("tudychat.admin")) {
                messageService.send(sender, "no-permission");
                return true;
            }
            if (args.length == 1 && args[0].equalsIgnoreCase("reload")) {
                reloadConfig();
                messageService.reload();
                messageService.send(sender, "reloaded");
                return true;
            }
            sender.sendMessage(messageService.parse("<gray>Usage: <white>/tudychat reload</white></gray>"));
            return true;
        }

        if (!(sender instanceof Player player)) {
            messageService.send(sender, "only-players");
            return true;
        }

        boolean enabled = toggleMentions(player.getUniqueId());
        messageService.send(player, enabled ? "mentions-enabled" : "mentions-disabled");
        return true;
    }

    @Override
    public @Nullable List<String> onTabComplete(
            @NotNull CommandSender sender,
            @NotNull Command command,
            @NotNull String label,
            @NotNull String[] args
    ) {
        if ("tudychat".equalsIgnoreCase(command.getName()) && args.length == 1 && sender.hasPermission("tudychat.admin")) {
            return "reload".startsWith(args[0].toLowerCase(Locale.ROOT)) ? List.of("reload") : List.of();
        }
        return List.of();
    }
}
