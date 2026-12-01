package com.niuqu.chatbubble.service;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;

// 悬停事件读取（HoverEvent 在 1.21.5+ 变为记录结构）
public interface HoverReader {
    // 默认反射实现
    HoverReader REFLECTIVE = new ReflectiveHoverReader();

    // 取show_text内容
    Component showText(HoverEvent hover);

    // 取悬停原始值
    Object value(HoverEvent hover);

    // 取悬停行为名
    String actionName(HoverEvent hover);
}
