package com.niuqu.chatbubble.devtest;

import com.niuqu.chatbubble.config.ServerConfig;
import com.niuqu.chatbubble.config.ServerConfigManager;
import com.niuqu.chatbubble.server.GroupManager;
import com.niuqu.chatbubble.server.MediaServerState;
import com.niuqu.chatbubble.server.PendingQuoteStore;
import com.niuqu.chatbubble.store.BlockList;
import net.minecraft.server.MinecraftServer;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

// C 层服务端行为测试
public final class ServerTestRunner {
    private static boolean done;
    private static MinecraftServer server;

    // 禁止实例化
    private ServerTestRunner() {}

    // 服务端启动后执行
    public static void onServerStarted(Object serverObj) {
        if (done) return;
        server = (MinecraftServer) serverObj;
        // 客户端内置服务器不跑服务端用例
        if (!server.isDedicatedServer()) return;
        done = true;
        try {
            runCases();
        } catch (Throwable t) {
            TestReport.fail("server_driver", 0, t);
        }
        boolean ok = TestReport.write("server", version());
        System.out.println("[e33devtest] server tests finished, passed=" + ok);
        try {
            server.halt(false);
        } catch (Throwable ignored) {
        }
    }

    // 取游戏版本号
    private static String version() {
        return System.getProperty("e33.mcVersion", "unknown");
    }

    // 执行全部服务端用例
    private static void runCases() {
        pendingQuoteLifecycle();
        serverConfigRoundtrip();
        groupNameAndSplit();
        mediaServerState();
        blockListStripMatch();
    }

    // 待引用消息生命周期
    private static void pendingQuoteLifecycle() {
        long s = System.currentTimeMillis();
        try {
            UUID id = UUID.randomUUID();
            PendingQuoteStore.clear();
            PendingQuoteStore.put(id, "Alice", "hello world", "hash1");
            PendingQuoteStore.PendingQuote q = PendingQuoteStore.take(id);
            if (q == null || !"Alice".equals(q.quotedSenderName()) || !"hello world".equals(q.quotedContent())) {
                throw new AssertionError("quote mismatch: " + q);
            }
            if (PendingQuoteStore.take(id) != null) throw new AssertionError("quote not consumed");
            if (PendingQuoteStore.take(UUID.randomUUID()) != null) throw new AssertionError("unknown quote returned");
            TestReport.ok("pending_quote_lifecycle", s);
        } catch (Throwable t) {
            TestReport.fail("pending_quote_lifecycle", s, t);
        }
    }

    // 群组名校验与发言拆分
    private static void groupNameAndSplit() {
        long s = System.currentTimeMillis();
        try {
            if (!GroupManager.isValidGroupName("general")) throw new AssertionError("normal name rejected");
            if (GroupManager.isValidGroupName("")) throw new AssertionError("empty name accepted");
            if (GroupManager.isValidGroupName("has space")) throw new AssertionError("space accepted");
            if (GroupManager.isValidGroupName("#topic")) throw new AssertionError("hash prefix accepted");
            if (GroupManager.isValidGroupName("<tag>")) throw new AssertionError("angle bracket accepted");
            if (GroupManager.isValidGroupName("§cred")) throw new AssertionError("color code accepted");

            String[] split = GroupManager.splitSay("  alpha rest of text  ");
            if (!"alpha".equals(split[0])) throw new AssertionError("split head wrong: " + split[0]);
            if (!"rest of text".equals(split[1])) throw new AssertionError("split tail wrong: " + split[1]);

            String[] single = GroupManager.splitSay("onlyname");
            if (!"onlyname".equals(single[0]) || !"".equals(single[1])) {
                throw new AssertionError("single token split wrong: " + single[0] + "/" + single[1]);
            }

            if (GroupManager.exists("never-created")) throw new AssertionError("phantom group exists");
            if (GroupManager.isMember("never-created", UUID.randomUUID())) throw new AssertionError("phantom member");
            TestReport.ok("group_name_and_split", s);
        } catch (Throwable t) {
            TestReport.fail("group_name_and_split", s, t);
        }
    }

    // 服务端媒体状态按存档路径初始化
    private static void mediaServerState() {
        long s = System.currentTimeMillis();
        try {
            ServerConfig cfg = MediaServerState.config(server);
            if (cfg == null) throw new AssertionError("media config null");
            if (!cfg.media_enabled) throw new AssertionError("media disabled by default");
            if (MediaServerState.store(server) == null) throw new AssertionError("media store null");
            Path cfgFile = server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT)
                .resolve("serverconfig").resolve("e33chat-server.json");
            if (!Files.exists(cfgFile)) throw new AssertionError("server config not created at " + cfgFile);
            TestReport.ok("media_server_state", s);
        } catch (Throwable t) {
            TestReport.fail("media_server_state", s, t);
        }
    }

    // 屏蔽名匹配（含颜色代码剥离）
    private static void blockListStripMatch() {
        long s = System.currentTimeMillis();
        try {
            if (BlockList.matchesBlocked("Tester", List.of("Other"))) throw new AssertionError("false positive");
            if (!BlockList.matchesBlocked("Tester", List.of("Tester"))) throw new AssertionError("exact match failed");
            if (!BlockList.matchesBlocked("tester", List.of("Tester"))) throw new AssertionError("case-insensitive failed");
            if (!BlockList.matchesBlocked("§aTester", List.of("Tester"))) throw new AssertionError("color strip failed");
            if (!BlockList.matchesBlocked("Tester", List.of("§bTester"))) throw new AssertionError("blocked color strip failed");
            if (BlockList.matchesBlocked("", List.of("Tester"))) throw new AssertionError("empty name matched");
            TestReport.ok("blocklist_strip_match", s);
        } catch (Throwable t) {
            TestReport.fail("blocklist_strip_match", s, t);
        }
    }

    // 服务端配置落盘往返
    private static void serverConfigRoundtrip() {
        long s = System.currentTimeMillis();
        try {
            Path dir = Files.createTempDirectory("e33devtest");
            Path file = dir.resolve("server-config.json");
            Files.createDirectories(dir);
            Files.deleteIfExists(file);
            ServerConfig cfg = ServerConfig.defaults();
            cfg.use_tpa = true;
            cfg.history_enabled = true;
            cfg.chat_templates = List.of("<{player}> {message}");
            cfg.group_max_count = 7;
            ServerConfigManager.save(file, cfg);
            ServerConfig loaded = ServerConfigManager.load(file);
            if (!loaded.use_tpa || !loaded.history_enabled) throw new AssertionError("bool fields lost");
            if (loaded.chat_templates == null || !loaded.chat_templates.contains("<{player}> {message}")) {
                throw new AssertionError("template list lost: " + loaded.chat_templates);
            }
            if (loaded.group_max_count == null || loaded.group_max_count != 7) {
                throw new AssertionError("int field lost: " + loaded.group_max_count);
            }
            Files.deleteIfExists(file);
            Files.deleteIfExists(dir);
            TestReport.ok("server_config_roundtrip", s);
        } catch (Throwable t) {
            TestReport.fail("server_config_roundtrip", s, t);
        }
    }
}
