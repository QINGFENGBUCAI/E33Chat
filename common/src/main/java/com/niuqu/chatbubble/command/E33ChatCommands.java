package com.niuqu.chatbubble.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.niuqu.chatbubble.chat.TemplateMatcher;
import com.niuqu.chatbubble.config.ServerConfig;
import com.niuqu.chatbubble.config.ServerConfigManager;
import com.niuqu.chatbubble.server.GroupManager;
import com.niuqu.chatbubble.server.ServerChatState;
import com.niuqu.chatbubble.service.Permissions;
import com.niuqu.chatbubble.service.Services;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

// 服务端命令注册器
public final class E33ChatCommands {
    // 禁止实例化
    private E33ChatCommands() {}

    // 注册全部命令
    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        var tpl = Commands.literal("template").requires(Permissions.opPredicate());
        tpl.then(Commands.literal("list").executes(ctx -> list(ctx.getSource())));
        tpl.then(Commands.literal("set")
            .then(Commands.literal("chat")
                .then(Commands.argument("template", CommandArgs.greedyString())
                    .executes(ctx -> set(ctx.getSource(), true, StringArgumentType.getString(ctx, "template")))))
            .then(Commands.literal("whisper")
                .then(Commands.argument("template", CommandArgs.greedyString())
                    .executes(ctx -> set(ctx.getSource(), false, StringArgumentType.getString(ctx, "template"))))));
        tpl.then(Commands.literal("remove")
            .then(Commands.literal("chat")
                .then(Commands.argument("index", CommandArgs.integer(1))
                    .executes(ctx -> remove(ctx.getSource(), true, IntegerArgumentType.getInteger(ctx, "index")))))
            .then(Commands.literal("whisper")
                .then(Commands.argument("index", CommandArgs.integer(1))
                    .executes(ctx -> remove(ctx.getSource(), false, IntegerArgumentType.getInteger(ctx, "index"))))));
        tpl.then(Commands.literal("clear")
            .then(Commands.literal("chat").executes(ctx -> clear(ctx.getSource(), true)))
            .then(Commands.literal("whisper").executes(ctx -> clear(ctx.getSource(), false))));
        tpl.then(Commands.literal("test")
            .then(Commands.literal("chat")
                .then(Commands.argument("index", CommandArgs.integer(1))
                    .then(Commands.argument("text", CommandArgs.greedyString())
                        .executes(ctx -> test(ctx.getSource(), true,
                            IntegerArgumentType.getInteger(ctx, "index"),
                            StringArgumentType.getString(ctx, "text"))))))
            .then(Commands.literal("whisper")
                .then(Commands.argument("index", CommandArgs.integer(1))
                    .then(Commands.argument("text", CommandArgs.greedyString())
                        .executes(ctx -> test(ctx.getSource(), false,
                            IntegerArgumentType.getInteger(ctx, "index"),
                            StringArgumentType.getString(ctx, "text")))))));
        dispatcher.register(Commands.literal("e33chat")
            .then(Commands.literal("gui")
                .requires(Permissions.opPredicate())
                .executes(ctx -> openServerGui(ctx.getSource())))
            .then(tpl)
            .then(groupCommands()));
    }

    // 构建分组命令
    private static LiteralArgumentBuilder<CommandSourceStack> groupCommands() {
        var cm = Commands.literal("group");
        cm.then(Commands.literal("list").executes(ctx -> groupList(ctx.getSource())));
        cm.then(Commands.literal("create")
            .then(Commands.argument("name", CommandArgs.greedyString())
                .executes(ctx -> groupCreate(ctx.getSource(), greedyName(ctx, "name")))));
        cm.then(Commands.literal("createprivate")
            .then(Commands.argument("name", CommandArgs.greedyString())
                .executes(ctx -> groupCreatePrivate(ctx.getSource(), greedyName(ctx, "name")))));
        cm.then(Commands.literal("invite")
            .then(Commands.argument("rest", CommandArgs.greedyString())
                .executes(ctx -> {
                    String[] parts = splitPair(StringArgumentType.getString(ctx, "rest"));
                    return parts != null ? groupInvite(ctx.getSource(), parts[0], parts[1])
                        : groupUsage(ctx.getSource(), "invite");
                })));
        cm.then(Commands.literal("kick")
            .then(Commands.argument("rest", CommandArgs.greedyString())
                .executes(ctx -> {
                    String[] parts = splitPair(StringArgumentType.getString(ctx, "rest"));
                    return parts != null ? groupKick(ctx.getSource(), parts[0], parts[1])
                        : groupUsage(ctx.getSource(), "kick");
                })));
        cm.then(Commands.literal("admin")
            .then(Commands.argument("rest", CommandArgs.greedyString())
                .executes(ctx -> {
                    String[] parts = splitPair(StringArgumentType.getString(ctx, "rest"));
                    return parts != null ? groupSetAdmin(ctx.getSource(), parts[0], parts[1], true)
                        : groupUsage(ctx.getSource(), "admin");
                })));
        cm.then(Commands.literal("unadmin")
            .then(Commands.argument("rest", CommandArgs.greedyString())
                .executes(ctx -> {
                    String[] parts = splitPair(StringArgumentType.getString(ctx, "rest"));
                    return parts != null ? groupSetAdmin(ctx.getSource(), parts[0], parts[1], false)
                        : groupUsage(ctx.getSource(), "unadmin");
                })));
        cm.then(Commands.literal("join")
            .then(Commands.argument("name", CommandArgs.greedyString())
                .executes(ctx -> groupJoin(ctx.getSource(), greedyName(ctx, "name")))));
        cm.then(Commands.literal("leave")
            .then(Commands.argument("name", CommandArgs.greedyString())
                .executes(ctx -> groupLeave(ctx.getSource(), greedyName(ctx, "name")))));
        cm.then(Commands.literal("delete")
            .then(Commands.argument("name", CommandArgs.greedyString())
                .executes(ctx -> groupDelete(ctx.getSource(), greedyName(ctx, "name")))));
        cm.then(Commands.literal("msg")
            .then(Commands.argument("rest", CommandArgs.greedyString())
                .executes(ctx -> {
                    String[] parts = GroupManager.splitSay(StringArgumentType.getString(ctx, "rest"));
                    return groupSay(ctx.getSource(), parts[0], parts[1]);
                })));
        return cm;
    }

    // 提取命令名称
    private static String greedyName(CommandContext<CommandSourceStack> ctx, String key) {
        return StringArgumentType.getString(ctx, key).trim();
    }

    // 拆分“群组 玩家”
    private static String[] splitPair(String raw) {
        if (raw == null) return null;
        String[] parts = raw.trim().split("\\s+");
        return parts.length == 2 && !parts[0].isEmpty() && !parts[1].isEmpty() ? parts : null;
    }

    // 输出用法提示
    private static int groupUsage(CommandSourceStack src, String sub) {
        src.sendFailure(Component.translatable("e33chat.group.usage", sub));
        return 0;
    }

    // 获取玩家或空
    private static ServerPlayer playerOrNull(CommandSourceStack src) {
        return src.getEntity() instanceof ServerPlayer player ? player : null;
    }

    // 列出分组
    private static int groupList(CommandSourceStack src) {
        ServerPlayer p = playerOrNull(src);
        if (p == null) {
            src.sendFailure(Component.translatable("e33chat.server.console_only"));
            return 0;
        }
        var groups = GroupManager.snapshot();
        List<Map.Entry<String, GroupManager.Group>> visible = new ArrayList<>();
        boolean op = Permissions.isOp(p);
        for (var e : groups.entrySet()) {
            boolean member = GroupManager.isMember(e.getKey(), p.getUUID());
            boolean invited = GroupManager.isInvited(e.getKey(), p.getUUID());
            if (e.getValue().inviteOnly && !member && !invited && !op) continue;
            visible.add(e);
        }
        if (visible.isEmpty()) {
            src.sendSuccess(() -> Component.translatable("e33chat.group.list_empty"), false);
            return 1;
        }
        final int size = visible.size();
        src.sendSuccess(() -> Component.translatable("e33chat.group.list_header", size), false);
        for (var e : visible) {
            String gname = e.getKey();
            boolean member = GroupManager.isMember(gname, p.getUUID());
            boolean invited = GroupManager.isInvited(gname, p.getUUID());
            int count = e.getValue().members.size();
            String key = member ? "e33chat.group.list_entry_joined"
                : invited ? "e33chat.group.list_entry_invited" : "e33chat.group.list_entry";
            src.sendSuccess(() -> Component.translatable(key, gname, count), false);
        }
        return 1;
    }

    // 创建分组（私密）
    private static int groupCreatePrivate(CommandSourceStack src, String name) {
        ServerPlayer p = playerOrNull(src);
        if (p == null) { src.sendFailure(Component.translatable("e33chat.server.console_only")); return 0; }
        GroupManager.create(p, name, true);
        return 1;
    }

    // 邀请玩家
    private static int groupInvite(CommandSourceStack src, String name, String target) {
        ServerPlayer p = playerOrNull(src);
        if (p == null) { src.sendFailure(Component.translatable("e33chat.server.console_only")); return 0; }
        GroupManager.invite(p, name, target);
        return 1;
    }

    // 踢出成员
    private static int groupKick(CommandSourceStack src, String name, String target) {
        ServerPlayer p = playerOrNull(src);
        if (p == null) { src.sendFailure(Component.translatable("e33chat.server.console_only")); return 0; }
        GroupManager.kick(p, name, target);
        return 1;
    }

    // 设置管理员
    private static int groupSetAdmin(CommandSourceStack src, String name, String target, boolean admin) {
        ServerPlayer p = playerOrNull(src);
        if (p == null) { src.sendFailure(Component.translatable("e33chat.server.console_only")); return 0; }
        GroupManager.setAdmin(p, name, target, admin);
        return 1;
    }

    // 创建分组
    private static int groupCreate(CommandSourceStack src, String name) {
        ServerPlayer p = playerOrNull(src);
        if (p == null) { src.sendFailure(Component.translatable("e33chat.server.console_only")); return 0; }
        GroupManager.create(p, name);
        return 1;
    }

    // 加入分组
    private static int groupJoin(CommandSourceStack src, String name) {
        ServerPlayer p = playerOrNull(src);
        if (p == null) { src.sendFailure(Component.translatable("e33chat.server.console_only")); return 0; }
        GroupManager.join(p, name);
        return 1;
    }

    // 离开分组
    private static int groupLeave(CommandSourceStack src, String name) {
        ServerPlayer p = playerOrNull(src);
        if (p == null) { src.sendFailure(Component.translatable("e33chat.server.console_only")); return 0; }
        GroupManager.leave(p, name);
        return 1;
    }

    // 删除分组
    private static int groupDelete(CommandSourceStack src, String name) {
        ServerPlayer p = playerOrNull(src);
        if (p == null) { src.sendFailure(Component.translatable("e33chat.server.console_only")); return 0; }
        GroupManager.delete(p, name);
        return 1;
    }

    // 发送分组消息
    private static int groupSay(CommandSourceStack src, String name, String text) {
        ServerPlayer p = playerOrNull(src);
        if (p == null) { src.sendFailure(Component.translatable("e33chat.server.console_only")); return 0; }
        GroupManager.say(p, name, text);
        return 1;
    }

    // 打开服务端配置界面
    private static int openServerGui(CommandSourceStack src) {
        ServerPlayer player = playerOrNull(src);
        if (player == null) {
            src.sendFailure(Component.translatable("e33chat.server.console_only"));
            return 0;
        }
        Services.chatNetwork().sendServerConfigScreen(player, ServerChatState.toServerConfig());
        return 1;
    }

    // 获取模板列表
    private static List<String> templates(boolean chat) {
        return chat ? ServerChatState.chatTemplates() : ServerChatState.whisperTemplates();
    }

    // 列出模板
    private static int list(CommandSourceStack src) {
        src.sendSuccess(() -> Component.translatable("e33chat.server.tpl_list_chat_header", templates(true).size()), false);
        printTemplates(src, templates(true));
        src.sendSuccess(() -> Component.translatable("e33chat.server.tpl_list_whisper_header", templates(false).size()), false);
        printTemplates(src, templates(false));
        return 1;
    }

    // 输出模板内容
    private static void printTemplates(CommandSourceStack src, List<String> templates) {
        if (templates.isEmpty()) {
            src.sendSuccess(() -> Component.translatable("e33chat.server.tpl_list_empty"), false);
            return;
        }
        int i = 1;
        for (String t : templates) {
            int idx = i++;
            src.sendSuccess(() -> Component.literal("  " + idx + ". " + t), false);
        }
    }

    // 添加模板
    private static int set(CommandSourceStack src, boolean chat, String raw) {
        TemplateMatcher.CompileResult result = TemplateMatcher.compile(raw);
        if (result.template() == null) {
            src.sendFailure(Component.translatable("e33chat.server.tpl_set_invalid", result.error()));
            return 0;
        }
        if (!result.template().unknownFields().isEmpty()) {
            src.sendSuccess(() -> Component.translatable("e33chat.server.tpl_set_unknown_fields",
                result.template().unknownFields()), false);
        }
        List<String> next = new ArrayList<>(templates(chat));
        if (next.contains(raw)) {
            src.sendFailure(Component.translatable("e33chat.server.tpl_set_duplicate"));
            return 0;
        }
        next.add(raw);
        updateTemplates(src, chat, next);
        src.sendSuccess(() -> Component.translatable("e33chat.server.tpl_set_added", next.size(), raw), false);
        return 1;
    }

    // 移除模板
    private static int remove(CommandSourceStack src, boolean chat, int index) {
        List<String> next = new ArrayList<>(templates(chat));
        if (index < 1 || index > next.size()) {
            src.sendFailure(Component.translatable("e33chat.server.tpl_remove_bad_index", next.size()));
            return 0;
        }
        String removed = next.remove(index - 1);
        updateTemplates(src, chat, next);
        src.sendSuccess(() -> Component.translatable("e33chat.server.tpl_remove_done", removed), false);
        return 1;
    }

    // 清空模板
    private static int clear(CommandSourceStack src, boolean chat) {
        updateTemplates(src, chat, List.of());
        src.sendSuccess(() -> Component.translatable("e33chat.server.tpl_clear_done",
            Component.translatable(chat ? "e33chat.server.kind_chat" : "e33chat.server.kind_whisper")), false);
        return 1;
    }

    // 测试模板匹配
    private static int test(CommandSourceStack src, boolean chat, int index, String text) {
        List<String> raws = templates(chat);
        if (index < 1 || index > raws.size()) {
            src.sendFailure(Component.translatable("e33chat.server.tpl_test_bad_index", raws.size()));
            return 0;
        }
        TemplateMatcher.CompileResult result = TemplateMatcher.compile(raws.get(index - 1));
        if (result.template() == null) {
            src.sendFailure(Component.translatable("e33chat.server.tpl_test_unparseable", result.error()));
            return 0;
        }
        boolean whisper = result.template().whisper();
        var match = TemplateMatcher.match(text,
            whisper ? List.of() : List.of(result.template()),
            whisper ? List.of(result.template()) : List.of(),
            name -> isKnownOnServer(src, name));
        if (match.isEmpty()) {
            src.sendSuccess(() -> Component.translatable("e33chat.server.tpl_test_no_match"), false);
            return 1;
        }
        var r = match.orElseThrow();
        src.sendSuccess(() -> Component.translatable("e33chat.server.tpl_test_matched",
            Component.translatable(whisper ? "e33chat.server.kind_whisper" : "e33chat.server.kind_chat")), false);
        if (r.prefix() != null) {
            src.sendSuccess(() -> Component.translatable("e33chat.server.tpl_test_field_prefix", r.prefix()), false);
        }
        if (r.displayName() != null) {
            src.sendSuccess(() -> Component.translatable("e33chat.server.tpl_test_field_name",
                    whisper ? "sender/target" : "display_name", r.displayName())
                .copy().append(Component.translatable("e33chat.server.tpl_test_verified")), false);
        }
        if (r.sender() != null && r.target() != null) {
            src.sendSuccess(() -> Component.translatable("e33chat.server.tpl_test_field_sender",
                r.sender(), r.target()), false);
        }
        src.sendSuccess(() -> Component.translatable("e33chat.server.tpl_test_field_content", r.content()), false);
        src.sendSuccess(() -> Component.translatable("e33chat.server.tpl_test_field_offset",
            r.nameStart(), r.nameEnd(), r.contentStart(), r.contentEnd()), false);
        return 1;
    }

    // 保存模板配置
    private static void updateTemplates(CommandSourceStack src, boolean chat, List<String> next) {
        ServerConfig cfg = ServerChatState.toServerConfig();
        if (chat) cfg.chat_templates = new ArrayList<>(next);
        else cfg.whisper_templates = new ArrayList<>(next);
        var server = src.getServer();
        ServerConfigManager.save(ServerChatState.configPath(server), cfg);
        ServerChatState.loadConfig(cfg);
        ServerChatState.broadcastServerConfig(server);
    }

    // 判断玩家是否在线
    private static boolean isKnownOnServer(CommandSourceStack src, String name) {
        if (name == null || name.isEmpty()) return false;
        var server = src.getServer();
        ServerPlayer self = playerOrNull(src);
        if (self != null) {
            String selfName = self.getName().getString();
            if (!selfName.isEmpty() && (name.equals(selfName) || name.contains(selfName))) return true;
        }
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            String n = p.getName().getString();
            if (!n.isEmpty() && (name.equals(n) || name.contains(n))) return true;
        }
        return false;
    }
}
