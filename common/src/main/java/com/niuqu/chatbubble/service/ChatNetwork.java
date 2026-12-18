package com.niuqu.chatbubble.service;

import com.niuqu.chatbubble.chat.HistoryEntryView;
import com.niuqu.chatbubble.config.ServerConfig;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;
import java.util.UUID;

// 聊天网络双向门面
public interface ChatNetwork {
    int GROUP_CREATE = 0;
    int GROUP_JOIN = 1;
    int GROUP_LEAVE = 2;
    int GROUP_DELETE = 3;
    int GROUP_CREATE_PRIVATE = 4;
    int GROUP_MEMBERS = 5;

    // 聊天元数据
    record ChatMeta(UUID senderUUID, String senderName, String messageHash,
                    String quoteSender, String quoteContent, List<String> mentionTargets) {}

    // 空实现
    ChatNetwork NONE = new ChatNetwork() {};

    // 服务端 -> 客户端
    default void sendChatMeta(ServerPlayer player, ChatMeta meta) {}

    default void sendHistory(ServerPlayer player, List<? extends HistoryEntryView> entries) {}

    default void sendConfig(ServerPlayer player, boolean useTpa) {}

    default void sendConfigV2(ServerPlayer player, boolean useTpa, List<String> chat,
                              List<String> whisper, boolean debug) {}

    default void sendEasyBot(ServerPlayer player, boolean enabled) {}

    default void sendMediaCap(ServerPlayer player, boolean enabled) {}

    default void sendGroupChat(ServerPlayer player, UUID sender, String senderName, String group,
                               String content, String quoteSender, String quoteContent) {}

    default void sendGroupList(ServerPlayer player, boolean enabled, List<String> names,
                               List<Integer> counts, List<String> myGroups) {}

    default void sendGroupState(ServerPlayer player, List<String> groups, List<Boolean> inviteOnly,
                                List<Boolean> invited, List<String> roles) {}

    default void sendGroupMembers(ServerPlayer player, String group, int total,
                                  List<String> names, List<String> roles) {}

    default void sendServerConfigScreen(ServerPlayer player, ServerConfig config) {}

    // 客户端 -> 服务端
    default void sendClientHello() {}

    default void sendGroupAction(int action, String groupName) {}

    default void saveServerConfig(boolean useTpa, boolean history, boolean debug, boolean media,
                                  boolean autoClean, boolean easyBot, boolean groups,
                                  List<String> chat, List<String> whisper) {}

    default void sendQuote(String quotedSender, String quotedContent, String messageHash) {}
}
