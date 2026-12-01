package com.niuqu.chatbubble.platform;

import com.niuqu.chatbubble.service.ChatClientHandlers;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

// 群组列表同步包（1.20.6 - 1.21.10 自定义负载）
public record GroupListPayload(boolean enabled, List<String> names,
                               List<Integer> memberCounts, List<String> myGroups)
    implements CustomPacketPayload {
    private static final int MAX_GROUPS = 200;

    // 负载标识
    public static final CustomPacketPayload.Type<GroupListPayload> TYPE =
        new CustomPacketPayload.Type<>(ResourceLocation.tryBuild("e33chat", "group_list"));

    // 负载编解码器
    public static final StreamCodec<FriendlyByteBuf, GroupListPayload> CODEC =
        StreamCodec.ofMember(GroupListPayload::write, GroupListPayload::read);

    // 读取包体
    public static GroupListPayload read(FriendlyByteBuf buf) {
        boolean enabled = buf.readBoolean();
        return new GroupListPayload(enabled, cap(readUtfList(buf)), cap(readVarIntList(buf)),
            cap(readUtfList(buf)));
    }

    // 写入包体
    public void write(FriendlyByteBuf buf) {
        buf.writeBoolean(enabled);
        writeUtfList(buf, names);
        writeVarIntList(buf, memberCounts);
        writeUtfList(buf, myGroups);
    }

    // 写入字符串列表
    private static void writeUtfList(FriendlyByteBuf buf, List<String> list) {
        buf.writeVarInt(list.size());
        for (String s : list) buf.writeUtf(s, 64);
    }

    // 读取字符串列表
    private static List<String> readUtfList(FriendlyByteBuf buf) {
        int n = buf.readVarInt();
        List<String> out = new ArrayList<>(Math.min(n, 1024));
        for (int i = 0; i < n; i++) out.add(buf.readUtf(64));
        return out;
    }

    // 写入整数列表
    private static void writeVarIntList(FriendlyByteBuf buf, List<Integer> list) {
        buf.writeVarInt(list.size());
        for (int v : list) buf.writeVarInt(v);
    }

    // 读取整数列表
    private static List<Integer> readVarIntList(FriendlyByteBuf buf) {
        int n = buf.readVarInt();
        List<Integer> out = new ArrayList<>(Math.min(n, 1024));
        for (int i = 0; i < n; i++) out.add(buf.readVarInt());
        return out;
    }

    // 截断列表长度
    private static <T> List<T> cap(List<T> list) {
        return list.size() > MAX_GROUPS ? list.subList(0, MAX_GROUPS) : list;
    }

    // 获取包标识
    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() { return TYPE; }

    // 客户端应用
    public static void handleClient(GroupListPayload payload) {
        ChatClientHandlers.onGroupList(payload.enabled(), payload.names(), payload.memberCounts(), payload.myGroups());
    }
}
