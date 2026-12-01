package com.niuqu.chatbubble;

import com.niuqu.chatbubble.client.E33Screen;
import com.niuqu.chatbubble.compat.ScreenCore;
import com.niuqu.chatbubble.compat.ScreenHosts;
import net.minecraft.network.chat.Component;

// 聊天界面
public class ChatBubbleScreen extends E33Screen {
    private final ChatBubbleScreenCore core;

    public ChatBubbleScreen() {
        this("");
    }

    public ChatBubbleScreen(String initialText) {
        super(Component.empty());
        this.core = new ChatBubbleScreenCore(ScreenHosts.of(this), initialText);
    }

    @Override
    protected ScreenCore core() {
        return core;
    }
}
