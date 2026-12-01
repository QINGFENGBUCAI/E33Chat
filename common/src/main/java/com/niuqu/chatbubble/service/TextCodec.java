package com.niuqu.chatbubble.service;
import net.minecraft.network.chat.Component;

// 文本组件JSON序列化（1.21+ 适配层提供真实实现，低版本回退为纯文本）
public interface TextCodec {
    // 低版本占位实现：不做JSON序列化
    TextCodec NONE = new TextCodec() {
        @Override
        public String toJson(Component text) { return null; }

        @Override
        public Component fromJson(String json) { return null; }
    };

    // 序列化文本组件
    String toJson(Component text);

    // 反序列化文本组件
    Component fromJson(String json);
}
