package com.niuqu.chatbubble.compat;

import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.niuqu.chatbubble.service.TextCodec;
import net.minecraft.network.chat.Component;
import java.lang.reflect.Method;

// 文本组件 JSON 序列化适配实现（按版本选择编码器，反射避免版本耦合）
public final class TextCodecImpl implements TextCodec {
    // 单例
    public static final TextCodecImpl INSTANCE = new TextCodecImpl();

    // 1.20.2+ 的组件编解码器
    private static final Codec<Component> CODEC = findCodec();
    // 1.20.1 的旧序列化入口
    private static final Method SERIALIZER_TO_JSON = findMethod("net.minecraft.network.chat.Component$Serializer", "toJson", Component.class);
    private static final Method SERIALIZER_FROM_JSON = findMethod("net.minecraft.network.chat.Component$Serializer", "fromJson", String.class);

    // 禁止外部实例化
    private TextCodecImpl() {}

    @SuppressWarnings("unchecked")
    private static Codec<Component> findCodec() {
        try {
            Class<?> type = Class.forName("net.minecraft.network.chat.ComponentSerialization");
            return (Codec<Component>) type.getField("CODEC").get(null);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static Method findMethod(String owner, String name, Class<?>... params) {
        try {
            return Class.forName(owner).getMethod(name, params);
        } catch (Throwable ignored) {
            return null;
        }
    }

    @Override
    public String toJson(Component text) {
        if (text == null) return null;
        try {
            if (CODEC != null) {
                var encoded = CODEC.encodeStart(JsonOps.INSTANCE, text).result().orElse(null);
                return encoded == null ? null : encoded.toString();
            }
            if (SERIALIZER_TO_JSON != null) {
                return (String) SERIALIZER_TO_JSON.invoke(null, text);
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    @Override
    public Component fromJson(String json) {
        if (json == null) return null;
        try {
            if (CODEC != null) {
                return CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json)).result().orElse(null);
            }
            if (SERIALIZER_FROM_JSON != null) {
                return (Component) SERIALIZER_FROM_JSON.invoke(null, json);
            }
        } catch (Throwable ignored) {
        }
        return null;
    }
}
