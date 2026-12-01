package com.niuqu.chatbubble.ui;

import com.niuqu.chatbubble.render.ChatBubbleTheme;
import com.niuqu.chatbubble.render.GuiTextApi;
import com.niuqu.chatbubble.texture.ColoredTextureRenderer;
import com.niuqu.chatbubble.texture.UiElement;
import com.niuqu.chatbubble.texture.UiTextureManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

import java.util.List;

// 聊天搜索面板
public class ChatSearchPanel {
    static final int PANEL_W = 180;
    static final int PANEL_H = 22;
    static final int INPUT_H = 14;
    public static final int HIGHLIGHT = 0xFFFFFF55;

    public boolean visible;

    // 限制面板横坐标
    static int clampX(int px, int pw, int panelX, int panelW) {
        int screenW = Minecraft.getInstance().getWindow().getGuiScaledWidth();
        int max = Math.min(panelX + panelW - pw - 2, screenW - pw - 2);
        return Mth.clamp(px, Math.min(panelX + 2, max), max);
    }

    // 计算面板宽度
    private static int fitW(int panelWidth) {
        return Math.max(100, Math.min(PANEL_W, panelWidth - 4));
    }

    // 绘制搜索面板
    public void render(Object g, int mouseX, int mouseY, Font font, ChatBubbleTheme.Colors c,
                       int panelX, int panelW, int barTop, EditBox searchInput,
                       List<Integer> searchMatches, int searchMatchIdx, float alpha) {
        if (!visible) return;
        int a255 = (int) (255 * alpha);
        int w = fitW(panelW);
        int px = clampX(panelX + panelW / 2 - w / 2, w, panelX, panelW);
        int py = barTop - PANEL_H - 4;
        ColoredTextureRenderer.drawWithAlpha(g, UiTextureManager.id(UiElement.CONTENT_BG), px, py, w, PANEL_H, alpha);
        GuiTextApi.border(g, px, py, w, PANEL_H, ChatBubbleTheme.alphaBlend(c.divider(), a255));
        int inputX = px + 4;
        int inputY = py + 4;
        int inputW = w - 8;
        String counter = "";
        int counterW = 0;
        if (!searchInput.getValue().isEmpty()) {
            if (searchMatches.isEmpty()) counter = Component.translatable("e33chat.search.no_match").getString();
            else counter = (searchMatchIdx + 1) + "/" + searchMatches.size();
            counterW = font.width(counter) + 6;
        }
        ColoredTextureRenderer.drawWithAlpha(g, UiTextureManager.id(UiElement.INPUT_BG),
            inputX, inputY, inputW, INPUT_H, alpha);
        boolean hoverInput = mouseX >= inputX && mouseX <= inputX + inputW
            && mouseY >= inputY && mouseY <= inputY + INPUT_H;
        if (hoverInput || searchInput.isFocused())
            GuiTextApi.border(g, inputX, inputY, inputW, INPUT_H, ChatBubbleTheme.alphaBlend(c.textMuted(), a255));
        if (!counter.isEmpty()) {
            int cc = searchMatches.isEmpty() ? c.textMuted() : c.textSecondary();
            GuiTextApi.drawString(g, font, counter, inputX + inputW - counterW, inputY + 3,
                ChatBubbleTheme.alphaBlend(cc, a255), false);
        }
        int editW = inputW - 4 - counterW;
        searchInput.setX(inputX + 2);
        searchInput.setWidth(editW - 4);
        searchInput.setY(inputY + 3);
        searchInput.setVisible(true);
        if (searchInput.getValue().isEmpty()) {
            String ph = Component.translatable("e33chat.search.placeholder").getString();
            GuiTextApi.drawString(g, font, ph, inputX + 2, inputY + 3,
                ChatBubbleTheme.alphaBlend(c.textMuted(), a255), false);
        }
    }

    // 判断点击面板
    public boolean isClickOnPanel(int mx, int my, int panelX, int panelW, int barTop) {
        if (!visible) return false;
        int w = fitW(panelW);
        int sx = clampX(panelX + panelW / 2 - w / 2, w, panelX, panelW);
        int sy = barTop - PANEL_H - 4;
        return mx >= sx && mx <= sx + w && my >= sy && my <= sy + PANEL_H;
    }
}
