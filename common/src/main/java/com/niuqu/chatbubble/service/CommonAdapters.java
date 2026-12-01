package com.niuqu.chatbubble.service;

import com.niuqu.chatbubble.compat.ConfigProviderImpl;
import com.niuqu.chatbubble.compat.SkinPrewarmerImpl;
import com.niuqu.chatbubble.compat.TextCodecImpl;
import com.niuqu.chatbubble.compat.TextureRegistrarImpl;

import java.util.List;

// 通用适配器注册（与加载器无关的实现）
public final class CommonAdapters {
    // 禁止实例化
    private CommonAdapters() {}

    // 安装双端可用适配器
    public static void installCommon() {
        Services.setTextCodec(TextCodecImpl.INSTANCE);
        // 引用元数据复用聊天元数据通道下发
        Services.setQuoteNetwork((player, meta) -> Services.chatNetwork().sendChatMeta(player,
            new ChatNetwork.ChatMeta(meta.senderId(), meta.senderName(), meta.messageHash(),
                meta.quotedSenderName(), meta.quotedContent(), List.of())));
    }

    // 安装仅客户端可用的适配器
    public static void installClient() {
        Services.setConfigProvider(ConfigProviderImpl.INSTANCE);
        Services.setTextureRegistrar(TextureRegistrarImpl.INSTANCE);
        Services.setSkinPrewarmer(SkinPrewarmerImpl.INSTANCE);
    }
}
