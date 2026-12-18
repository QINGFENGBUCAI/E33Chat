package com.niuqu.chatbubble.platform;

import com.niuqu.chatbubble.service.ChatClientHandlers;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

// 群组成员列表包（1.20.1 / 1.20.4 原始通道）
public record GroupMembersPayload(String group, int total, List<String> names, List<String> roles) {
    private static final int MAX_MEMBERS = 100;
    private static final int MAX_ROLE = 8;

    // 通道标识
    public static final ResourceLocation ID = new ResourceLocation("e33chat", "group_members");

    // 读取包体
    public static GroupMembersPayload read(FriendlyByteBuf buf) {
        String group = buf.readUtf(64);
        int total = buf.readVarInt();
        int n = Math.min(buf.readVarInt(), MAX_MEMBERS);
        List<String> names = new ArrayList<>(n);
        List<String> roles = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            names.add(buf.readUtf(32));
            roles.add(buf.readUtf(MAX_ROLE));
        }
        return new GroupMembersPayload(group, total, names, roles);
    }

    // 写入包体
    public FriendlyByteBuf write(FriendlyByteBuf buf) {
        buf.writeUtf(group != null ? group : "", 64);
        buf.writeVarInt(total);
        int n = Math.min(names.size(), MAX_MEMBERS);
        buf.writeVarInt(n);
        for (int i = 0; i < n; i++) {
            buf.writeUtf(names.get(i), 32);
            String role = i < roles.size() && roles.get(i) != null ? roles.get(i) : "";
            buf.writeUtf(role, MAX_ROLE);
        }
        return buf;
    }

    // 客户端应用
    public static void handleClient(GroupMembersPayload payload) {
        ChatClientHandlers.onGroupMembers(payload.group(), payload.total(), payload.names(), payload.roles());
    }
}
