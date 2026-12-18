package com.niuqu.chatbubble.store;

import com.niuqu.chatbubble.service.Services;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

// 玩家名称登记表
public final class PlayerRegistry {
    // 禁止实例化
    private PlayerRegistry() {}

    public record SeenPlayer(UUID uuid, String profileName, String displayName) {}

    private static final int CAP = 512;

    private static final Map<UUID, SeenPlayer> SEEN = new LinkedHashMap<>(16, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<UUID, SeenPlayer> eldest) {
            return size() > CAP;
        }
    };

    private static final Map<String, Component> DECORATED = new LinkedHashMap<>(16, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Component> eldest) {
            return size() > CAP;
        }
    };

    // 记录玩家装饰名
    static void rememberDecoratedName(String rawName, Component decorated) {
        if (rawName == null || rawName.isEmpty() || decorated == null) return;
        DECORATED.put(rawName.toLowerCase(Locale.ROOT), decorated);
    }

    // 获取玩家装饰名
    static Component decoratedNameFor(String rawName) {
        if (rawName == null || rawName.isEmpty()) return null;
        return DECORATED.get(rawName.toLowerCase(Locale.ROOT));
    }

    // 清空玩家装饰名
    static void clearDecoratedNames() {
        DECORATED.clear();
    }

    // 记录玩家名称
    static void rememberPlayer(UUID uuid, String profileName, String displayName) {
        if (uuid == null || uuid.equals(new UUID(0, 0)) || profileName == null || profileName.isEmpty()) return;
        SeenPlayer existing = SEEN.get(uuid);
        String newDisplay = (displayName != null && !displayName.isEmpty()) ? displayName
            : (existing != null ? existing.displayName() : null);
        SEEN.put(uuid, new SeenPlayer(uuid, profileName, newDisplay));
    }

    // 获取已知名称变体
    static List<String> knownNameVariants() {
        Set<String> out = new LinkedHashSet<>();
        for (SeenPlayer sp : SEEN.values()) {
            if (sp.profileName() != null && !sp.profileName().isEmpty()) {
                out.add(sp.profileName());
                String stripped = sp.profileName().replaceAll("§.", "");
                if (!stripped.isEmpty()) out.add(stripped);
            }
            if (sp.displayName() != null && !sp.displayName().isEmpty()) {
                out.add(sp.displayName());
                String stripped = sp.displayName().replaceAll("§.", "");
                if (!stripped.isEmpty()) out.add(stripped);
            }
        }
        return new ArrayList<>(out);
    }

    // 按名称查找UUID
    static UUID findSeenUuid(String name) {
        if (name == null || name.isEmpty()) return null;
        String stripped = name.replaceAll("§.", "");
        for (SeenPlayer sp : SEEN.values()) {
            if (matchesSeenName(name, stripped, sp.profileName())) return sp.uuid();
            if (matchesSeenName(name, stripped, sp.displayName())) return sp.uuid();
        }
        return null;
    }

    // 匹配已记录名称
    private static boolean matchesSeenName(String raw, String stripped, String stored) {
        if (stored == null || stored.isEmpty()) return false;
        if (raw.equals(stored)) return true;
        if (!stripped.isEmpty() && stripped.equals(stored)) return true;
        String storedStripped = stored.replaceAll("§.", "");
        return raw.equals(storedStripped) || (!stripped.isEmpty() && stripped.equals(storedStripped));
    }

    // 判断是否为已知玩家
    static boolean isKnownPlayerName(String name) {
        if (name == null || name.isEmpty()) return false;
        var player = Minecraft.getInstance().player;
        if (player == null) return false;
        String myName = player.getName().getString();
        if (!myName.isEmpty() && (name.equals(myName) || name.contains(myName))) return true;
        if (player.connection != null) {
            for (var info : player.connection.getOnlinePlayers()) {
                String profile = Services.profileName(info.getProfile());
                if (!profile.isEmpty() && (name.equals(profile) || name.contains(profile))) return true;
                var tab = info.getTabListDisplayName();
                if (tab != null) {
                    String ts = tab.getString();
                    if (!ts.isEmpty() && (name.equals(ts) || name.contains(ts))) return true;
                }
            }
        }
        return findSeenUuid(name) != null;
    }
}
