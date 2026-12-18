package com.niuqu.chatbubble.ui;

import com.niuqu.chatbubble.compat.InputCompat;
import com.niuqu.chatbubble.render.Animation;
import com.niuqu.chatbubble.render.ChatBubbleTheme;
import com.niuqu.chatbubble.render.GuiTextApi;
import com.niuqu.chatbubble.service.Services;
import com.niuqu.chatbubble.texture.ColoredTextureRenderer;
import com.niuqu.chatbubble.texture.UiElement;
import com.niuqu.chatbubble.texture.UiTextureManager;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;

// 快捷聊天面板
public class ChatQuickChatPanel {
    private static final int W = 140;
    private static final int ROW_H = 14;
    private static final int MAX_VISIBLE = 8;

    public boolean visible;
    public int scrollOffset;
    public Runnable closeRequest;

    // 请求关闭面板
    private void requestClose() {
        if (closeRequest != null) closeRequest.run();
        else visible = false;
    }

    // 绘制快捷聊天面板
    public void render(Object g, int mouseX, int mouseY, Font font, ChatBubbleTheme.Colors c,
                       int panelX, int panelW, int barTop, EditBox input, float alpha) {
        if (!visible) return;
        int a255 = (int) (255 * alpha);
        var phrases = Services.config().quickChatPhrases();
        int visiblePhrases = Math.min(phrases.size(), MAX_VISIBLE);
        int listH = visiblePhrases * ROW_H;
        int separatorH = visiblePhrases > 0 ? 4 : 0;
        int panelH = 8 + listH + separatorH + 20;
        int px = Animation.clamp(panelX + panelW / 2 - W / 2, panelX + 2, panelX + panelW - W - 2);
        int py = barTop - panelH - 4;
        ColoredTextureRenderer.drawWithAlpha(g, UiTextureManager.id(UiElement.CONTENT_BG),
            px, py, W, panelH, alpha);
        GuiTextApi.border(g, px, py, W, panelH, ChatBubbleTheme.alphaBlend(c.divider(), a255));
        int totalPhrases = phrases.size();
        int phraseAreaRight = px + W - 4;
        boolean hasScrollbar = totalPhrases > MAX_VISIBLE;
        int textMaxW = (hasScrollbar ? W - 20 : W - 16) - 14;
        int hoverRight = hasScrollbar ? px + W - 8 : px + W - 4;
        if (hasScrollbar) {
            int trackX = phraseAreaRight;
            int trackTop = py + 4;
            int trackBottom = py + 4 + listH;
            int trackRgb = c.scrollbar() & 0x00FFFFFF;
            ColoredTextureRenderer.drawTinted(g, UiTextureManager.id(UiElement.QUICK_SCROLLBAR_TRACK),
                trackX, trackTop, 3, trackBottom - trackTop, (0x30 << 24) | trackRgb);
            int thumbH = Math.max(6, listH * MAX_VISIBLE / totalPhrases);
            int maxScrollOff = totalPhrases - MAX_VISIBLE;
            int travelRange = listH - thumbH;
            int thumbY = trackTop + (maxScrollOff > 0 ? scrollOffset * travelRange / maxScrollOff : 0);
            int thumbRgb = c.scrollbarHover() & 0x00FFFFFF;
            ColoredTextureRenderer.drawTinted(g, UiTextureManager.id(UiElement.QUICK_SCROLLBAR_THUMB),
                trackX, thumbY, 3, thumbH, (0x70 << 24) | thumbRgb);
        }
        int listY = py + 4;
        int startIdx = scrollOffset;
        int endIdx = Math.min(startIdx + MAX_VISIBLE, phrases.size());
        for (int i = startIdx; i < endIdx; i++) {
            String phrase = phrases.get(i);
            int rowY = listY + (i - startIdx) * ROW_H;
            String display = font.plainSubstrByWidth(phrase, textMaxW);
            boolean hover = mouseX >= px + 4 && mouseX <= hoverRight
                && mouseY >= rowY && mouseY <= rowY + ROW_H;
            if (hover) ColoredTextureRenderer.drawWithAlpha(g, UiTextureManager.id(UiElement.HOVER_BG),
                px + 4, rowY, hoverRight - (px + 4), ROW_H, alpha);
            GuiTextApi.drawString(g, font, display, px + 6, rowY + 2,
                ChatBubbleTheme.alphaBlend(c.textPrimary(), a255), false);
            int delX = hoverRight - 13;
            int delY = rowY + 1;
            boolean hoverDel = mouseX >= delX && mouseX <= delX + 12 && mouseY >= delY && mouseY <= delY + 12;
            ColoredTextureRenderer.drawWithAlpha(g,
                UiTextureManager.id(hoverDel ? UiElement.CLOSE_HOVER : UiElement.CLOSE_BG),
                delX, delY, 12, 12, alpha);
            GuiTextApi.drawString(g, font, "✕", delX + 6 - font.width("✕") / 2, delY + 2,
                ChatBubbleTheme.alphaBlend(c.closeText(), a255), false);
        }
        int inputY = py + 4 + listH + separatorH + 4;
        int inputX = px + 4;
        int inputW = W - 10;
        int inputH = 14;
        ColoredTextureRenderer.drawWithAlpha(g, UiTextureManager.id(UiElement.INPUT_BG),
            inputX, inputY, inputW, inputH, alpha);
        boolean hoverInput = mouseX >= inputX && mouseX <= inputX + inputW
            && mouseY >= inputY && mouseY <= inputY + inputH;
        if (hoverInput || input.isFocused())
            GuiTextApi.border(g, inputX, inputY, inputW, inputH,
                ChatBubbleTheme.alphaBlend(c.textMuted(), a255));
        if (input.getValue().isEmpty() && !input.isFocused())
            GuiTextApi.drawString(g, font, Component.translatable("e33chat.quick_chat.placeholder").getString(),
                inputX + 2, inputY + 3, ChatBubbleTheme.alphaBlend(c.textMuted(), a255), false);
        input.setX(inputX + 2);
        input.setWidth(inputW - 4);
        input.setY(inputY + 3);
        input.setVisible(true);
    }

    // 判断点击输入框
    public static boolean isInsideInput(int mx, int my, int panelX, int panelW, int barTop, int totalPhrases) {
        int visiblePhrases = Math.min(totalPhrases, MAX_VISIBLE);
        int listH = visiblePhrases * ROW_H;
        int separatorH = visiblePhrases > 0 ? 4 : 0;
        int panelH = 8 + listH + separatorH + 20;
        int px = Animation.clamp(panelX + panelW / 2 - W / 2, panelX + 2, panelX + panelW - W - 2);
        int py = barTop - panelH - 4;
        int inputX = px + 4;
        int inputY = py + 4 + listH + separatorH + 4;
        return mx >= inputX && mx <= inputX + W - 10 && my >= inputY && my <= inputY + 14;
    }

    // 处理点击事件
    public int handleClick(int mx, int my, Font font, ChatBubbleTheme.Colors c,
                           int panelX, int panelW, int barTop, EditBox input) {
        if (!visible) return -1;
        var phrases = Services.config().quickChatPhrases();
        int visiblePhrases = Math.min(phrases.size(), MAX_VISIBLE);
        int listH = visiblePhrases * ROW_H;
        int separatorH = visiblePhrases > 0 ? 4 : 0;
        int panelH = 8 + listH + separatorH + 20;
        int px = Animation.clamp(panelX + panelW / 2 - W / 2, panelX + 2, panelX + panelW - W - 2);
        int py = barTop - panelH - 4;
        if (mx < px || mx > px + W || my < py || my > py + panelH) {
            requestClose();
            return -1;
        }
        int hoverRight = phrases.size() > MAX_VISIBLE ? px + W - 8 : px + W - 4;
        int listY = py + 4;
        int startIdx = scrollOffset;
        int endIdx = Math.min(startIdx + MAX_VISIBLE, phrases.size());
        for (int i = startIdx; i < endIdx; i++) {
            int rowY = listY + (i - startIdx) * ROW_H;
            int delX = hoverRight - 13;
            int delY = rowY + 1;
            if (mx >= delX && mx <= delX + 12 && my >= delY && my <= delY + 12) {
                var list = new ArrayList<>(phrases);
                list.remove(i);
                Services.saveConfig(Services.config().withQuickChatPhrases(list));
                scrollOffset = Math.min(scrollOffset, Math.max(0, list.size() - MAX_VISIBLE));
                return -1;
            }
            if (mx >= px + 4 && mx <= hoverRight && my >= rowY && my <= rowY + ROW_H) {
                requestClose();
                return i;
            }
        }
        if (InputCompat.mouseClicked(input, mx, my, 0)) return -2;
        return -1;
    }

    // 处理滚动事件
    public void handleScroll(double scrollY) {
        var phrases = Services.config().quickChatPhrases();
        int maxScroll = Math.max(0, phrases.size() - MAX_VISIBLE);
        scrollOffset = Animation.clamp(scrollOffset - (int) scrollY, 0, maxScroll);
    }
}
