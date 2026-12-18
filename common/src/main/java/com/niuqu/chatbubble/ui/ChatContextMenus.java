package com.niuqu.chatbubble.ui;

import com.niuqu.chatbubble.render.ChatBubbleTheme;
import com.niuqu.chatbubble.render.GuiApi;
import com.niuqu.chatbubble.render.GuiTextApi;
import com.niuqu.chatbubble.service.Services;
import com.niuqu.chatbubble.store.BlockList;
import com.niuqu.chatbubble.store.ChatMessageStore;
import com.niuqu.chatbubble.texture.ColoredTextureRenderer;
import com.niuqu.chatbubble.texture.UiElement;
import com.niuqu.chatbubble.texture.UiTextureManager;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;

// 聊天右键菜单
public final class ChatContextMenus {
    public static final int CTX_W = 80;
    public static final int CTX_ITEM_H = 18;

    private int msgIndex = -1;
    private int msgX, msgY;
    private int avatarIndex = -1;
    private int avatarX, avatarY;

    // 菜单所需宿主
    public interface Host {
        Font font();
        int panelX();
        int panelW();
        int msgTop();
        ChatBubbleTheme.Colors colors();
        float animProgress();
        void copyMessage(int index);
        void replyTo(int index);
        void sendTp(String name);
        void whisperTo(String name);
        void toggleBlocked(int index);
        void openProfile(String name);
    }

    // 打开消息菜单
    public void openMessage(int index, int x, int y) {
        msgIndex = index;
        msgX = x;
        msgY = y;
    }

    // 打开头像菜单
    public void openAvatar(int index, int x, int y) {
        avatarIndex = index;
        avatarX = x;
        avatarY = y;
    }

    // 消息菜单是否打开
    public boolean messageOpen() {
        return msgIndex >= 0;
    }

    // 头像菜单是否打开
    public boolean avatarOpen() {
        return avatarIndex >= 0;
    }

    // 关闭全部菜单
    public void closeAll() {
        msgIndex = -1;
        avatarIndex = -1;
    }

    // 处理消息菜单点击
    public void clickMessage(int mx, int my, Host host) {
        int menuH = CTX_ITEM_H * 2 + 2;
        int panelX = host.panelX();
        int menuX = Math.min(msgX, panelX + host.panelW() - CTX_W - 2);
        int menuY = msgY - menuH;
        if (menuY < host.msgTop()) menuY = msgY + 4;
        if (mx >= menuX && mx <= menuX + CTX_W) {
            if (my >= menuY && my <= menuY + CTX_ITEM_H) {
                host.copyMessage(msgIndex);
            } else if (my >= menuY + CTX_ITEM_H + 1 && my <= menuY + CTX_ITEM_H * 2 + 1) {
                host.replyTo(msgIndex);
            }
        }
        msgIndex = -1;
    }

    // 处理头像菜单点击
    public void clickAvatar(int mx, int my, Host host) {
        int menuH = CTX_ITEM_H * 4 + 6;
        int panelX = host.panelX();
        int menuX = Math.min(avatarX, panelX + host.panelW() - CTX_W - 2);
        int menuY = avatarY - menuH;
        if (menuY < host.msgTop()) menuY = avatarY + 4;
        if (mx >= menuX && mx <= menuX + CTX_W) {
            ChatMessageStore.ChatMessage msg = ChatMessageStore.getMessageAt(avatarIndex);
            String name = msg != null ? msg.rawPlayerName() : null;
            if (name == null || name.isEmpty()) { avatarIndex = -1; return; }
            if (my >= menuY && my <= menuY + CTX_ITEM_H) {
                host.sendTp(name);
            } else if (my >= menuY + CTX_ITEM_H + 2 && my <= menuY + CTX_ITEM_H * 2 + 2) {
                host.whisperTo(name);
            } else if (my >= menuY + CTX_ITEM_H * 2 + 4 && my <= menuY + CTX_ITEM_H * 3 + 4) {
                host.toggleBlocked(avatarIndex);
            } else if (my >= menuY + CTX_ITEM_H * 3 + 6 && my <= menuY + menuH) {
                host.openProfile(name);
            }
        }
        avatarIndex = -1;
    }

    // 绘制消息菜单
    public void renderMessage(Object g, int mouseX, int mouseY, Host host) {
        if (msgIndex < 0) return;
        Font font = host.font();
        ChatBubbleTheme.Colors c = host.colors();
        float alpha = host.animProgress();
        int panelX = host.panelX();
        int menuH = CTX_ITEM_H * 2 + 2;
        int menuX = Math.min(msgX, panelX + host.panelW() - CTX_W - 2);
        int menuY = msgY - menuH;
        if (menuY < host.msgTop()) menuY = msgY + 4;
        ColoredTextureRenderer.drawWithAlpha(g, UiTextureManager.id(UiElement.CONTEXT_MENU_BG), menuX, menuY, CTX_W, menuH, alpha);
        ColoredTextureRenderer.drawWithAlpha(g, UiTextureManager.id(UiElement.DIVIDER), menuX, menuY, CTX_W, 1, alpha);
        ColoredTextureRenderer.drawWithAlpha(g, UiTextureManager.id(UiElement.DIVIDER), menuX, menuY + menuH - 1, CTX_W, 1, alpha);
        ColoredTextureRenderer.drawWithAlpha(g, UiTextureManager.id(UiElement.DIVIDER), menuX, menuY, 1, menuH, alpha);
        ColoredTextureRenderer.drawWithAlpha(g, UiTextureManager.id(UiElement.DIVIDER), menuX + CTX_W - 1, menuY, 1, menuH, alpha);
        boolean hoverCopy = mouseX >= menuX && mouseX <= menuX + CTX_W
            && mouseY >= menuY && mouseY <= menuY + CTX_ITEM_H;
        ColoredTextureRenderer.drawWithAlpha(g, UiTextureManager.id(hoverCopy ? UiElement.CONTEXT_HOVER : UiElement.SIDEBAR_SELECTED),
            menuX + 1, menuY + 1, CTX_W - 2, CTX_ITEM_H - 1, alpha);
        ChatUiShared.drawTextureIconAlpha(g, ChatUiShared.iconTex("copy"), menuX + 5, menuY + 3, 12, alpha);
        GuiTextApi.drawString(g, font, Component.translatable("e33chat.context.copy").getString(), menuX + 22, menuY + 4, c.textPrimary(), false);
        GuiApi.fill(g, menuX + 4, menuY + CTX_ITEM_H, menuX + CTX_W - 4, menuY + CTX_ITEM_H + 1, c.closeHoverBg());
        boolean hoverQuote = mouseX >= menuX && mouseX <= menuX + CTX_W
            && mouseY >= menuY + CTX_ITEM_H + 1 && mouseY <= menuY + menuH;
        ColoredTextureRenderer.drawWithAlpha(g, UiTextureManager.id(hoverQuote ? UiElement.CONTEXT_HOVER : UiElement.SIDEBAR_SELECTED),
            menuX + 1, menuY + CTX_ITEM_H + 1, CTX_W - 2, CTX_ITEM_H, alpha);
        ChatUiShared.drawTextureIconAlpha(g, ChatUiShared.iconTex("quote"), menuX + 5, menuY + CTX_ITEM_H + 3, 12, alpha);
        GuiTextApi.drawString(g, font, Component.translatable("e33chat.context.quote").getString(), menuX + 22, menuY + CTX_ITEM_H + 5, c.textPrimary(), false);
    }

    // 绘制头像菜单
    public void renderAvatar(Object g, int mouseX, int mouseY, Host host) {
        if (avatarIndex < 0) return;
        Font font = host.font();
        ChatBubbleTheme.Colors c = host.colors();
        float alpha = host.animProgress();
        int panelX = host.panelX();
        int menuH = CTX_ITEM_H * 4 + 6;
        int menuX = Math.min(avatarX, panelX + host.panelW() - CTX_W - 2);
        int menuY = avatarY - menuH;
        if (menuY < host.msgTop()) menuY = avatarY + 4;
        ColoredTextureRenderer.drawWithAlpha(g, UiTextureManager.id(UiElement.CONTEXT_MENU_BG), menuX, menuY, CTX_W, menuH, alpha);
        ColoredTextureRenderer.drawWithAlpha(g, UiTextureManager.id(UiElement.DIVIDER), menuX, menuY, CTX_W, 1, alpha);
        ColoredTextureRenderer.drawWithAlpha(g, UiTextureManager.id(UiElement.DIVIDER), menuX, menuY + menuH - 1, CTX_W, 1, alpha);
        ColoredTextureRenderer.drawWithAlpha(g, UiTextureManager.id(UiElement.DIVIDER), menuX, menuY, 1, menuH, alpha);
        ColoredTextureRenderer.drawWithAlpha(g, UiTextureManager.id(UiElement.DIVIDER), menuX + CTX_W - 1, menuY, 1, menuH, alpha);
        boolean hoverTp = mouseX >= menuX && mouseX <= menuX + CTX_W
            && mouseY >= menuY && mouseY <= menuY + CTX_ITEM_H;
        ColoredTextureRenderer.drawWithAlpha(g, UiTextureManager.id(hoverTp ? UiElement.CONTEXT_HOVER : UiElement.SIDEBAR_SELECTED),
            menuX + 1, menuY + 1, CTX_W - 2, CTX_ITEM_H - 1, alpha);
        ChatUiShared.drawTextureIconAlpha(g, ChatUiShared.iconTex("tp"), menuX + 5, menuY + 3, 12, alpha);
        GuiTextApi.drawString(g, font, Component.translatable(ChatMessageStore.useTpa() ? "e33chat.context.tpa" : "e33chat.context.tp").getString(), menuX + 22, menuY + 4, c.textPrimary(), false);
        GuiApi.fill(g, menuX + 4, menuY + CTX_ITEM_H + 1, menuX + CTX_W - 4, menuY + CTX_ITEM_H + 2, c.closeHoverBg());
        boolean hoverWhisper = mouseX >= menuX && mouseX <= menuX + CTX_W
            && mouseY >= menuY + CTX_ITEM_H + 2 && mouseY <= menuY + CTX_ITEM_H * 2 + 2;
        ColoredTextureRenderer.drawWithAlpha(g, UiTextureManager.id(hoverWhisper ? UiElement.CONTEXT_HOVER : UiElement.SIDEBAR_SELECTED),
            menuX + 1, menuY + CTX_ITEM_H + 2, CTX_W - 2, CTX_ITEM_H, alpha);
        ChatUiShared.drawTextureIconAlpha(g, ChatUiShared.iconTex("whisper"), menuX + 5, menuY + CTX_ITEM_H + 4, 12, alpha);
        GuiTextApi.drawString(g, font, Component.translatable("e33chat.context.whisper").getString(), menuX + 22, menuY + CTX_ITEM_H + 6, c.textPrimary(), false);
        GuiApi.fill(g, menuX + 4, menuY + CTX_ITEM_H * 2 + 3, menuX + CTX_W - 4, menuY + CTX_ITEM_H * 2 + 4, c.closeHoverBg());
        boolean hoverBlock = mouseX >= menuX && mouseX <= menuX + CTX_W
            && mouseY >= menuY + CTX_ITEM_H * 2 + 4 && mouseY <= menuY + CTX_ITEM_H * 3 + 4;
        ColoredTextureRenderer.drawWithAlpha(g, UiTextureManager.id(hoverBlock ? UiElement.CONTEXT_HOVER : UiElement.SIDEBAR_SELECTED),
            menuX + 1, menuY + CTX_ITEM_H * 2 + 4, CTX_W - 2, CTX_ITEM_H, alpha);
        ChatUiShared.drawTextureIconAlpha(g, ChatUiShared.iconTex("block"), menuX + 5, menuY + CTX_ITEM_H * 2 + 6, 12, alpha);
        ChatMessageStore.ChatMessage avaMsg = ChatMessageStore.getMessageAt(avatarIndex);
        boolean isBlocked = avaMsg != null
            && BlockList.isPlayerBlocked(avaMsg.rawPlayerName(), avaMsg.senderName(),
                Services.config().blockedPlayers());
        GuiTextApi.drawString(g, font, Component.translatable(isBlocked ? "e33chat.context.unblock" : "e33chat.context.block").getString(),
            menuX + 22, menuY + CTX_ITEM_H * 2 + 8, c.textPrimary(), false);
        GuiApi.fill(g, menuX + 4, menuY + CTX_ITEM_H * 3 + 5, menuX + CTX_W - 4, menuY + CTX_ITEM_H * 3 + 6, c.closeHoverBg());
        boolean hoverProfile = mouseX >= menuX && mouseX <= menuX + CTX_W
            && mouseY >= menuY + CTX_ITEM_H * 3 + 6 && mouseY <= menuY + menuH;
        ColoredTextureRenderer.drawWithAlpha(g, UiTextureManager.id(hoverProfile ? UiElement.CONTEXT_HOVER : UiElement.SIDEBAR_SELECTED),
            menuX + 1, menuY + CTX_ITEM_H * 3 + 6, CTX_W - 2, CTX_ITEM_H, alpha);
        ChatUiShared.drawTextureIconAlpha(g, ChatUiShared.iconTex("profile"), menuX + 5, menuY + CTX_ITEM_H * 3 + 8, 12, alpha);
        GuiTextApi.drawString(g, font, Component.translatable("e33chat.context.profile").getString(),
            menuX + 22, menuY + CTX_ITEM_H * 3 + 10, c.textPrimary(), false);
    }
}
