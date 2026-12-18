package com.niuqu.chatbubble.ui;

import com.niuqu.chatbubble.render.Animation;
import com.niuqu.chatbubble.render.ChatBubbleTheme;
import com.niuqu.chatbubble.render.GuiApi;
import com.niuqu.chatbubble.render.GuiTextApi;
import com.niuqu.chatbubble.service.Services;
import com.niuqu.chatbubble.texture.ColoredTextureRenderer;
import com.niuqu.chatbubble.texture.UiElement;
import com.niuqu.chatbubble.texture.UiTextureManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.EditBox;

import java.util.ArrayList;
import java.util.List;

// 聊天提及弹窗
public final class ChatMentionPopup {
    private boolean visible;
    private boolean navigated;
    private final List<String> candidates = new ArrayList<>();
    private int index;
    private String filter = "";

    // 更新提及候选
    public void update(String text) {
        visible = false;
        navigated = false;
        int atIdx = text.lastIndexOf('@');
        if (atIdx >= 0 && !text.startsWith("/")
                && Minecraft.getInstance().player != null
                && Minecraft.getInstance().player.connection != null) {
            String after = text.substring(atIdx + 1);
            if (!after.contains(" ")) {
                filter = after.toLowerCase();
                candidates.clear();
                for (var info : Minecraft.getInstance().player.connection.getOnlinePlayers()) {
                    String name = Services.profileName(info.getProfile());
                    if (name.toLowerCase().contains(filter)) candidates.add(name);
                }
                candidates.sort(String::compareToIgnoreCase);
                index = 0;
                visible = !candidates.isEmpty();
            }
        }
    }

    // 关闭提及列表
    public void close() {
        visible = false;
        navigated = false;
    }

    // 重置提及状态
    public void reset() {
        close();
        candidates.clear();
        index = 0;
        filter = "";
    }

    // 是否显示提及
    public boolean visible() {
        return visible;
    }

    // 候选数量
    public int size() {
        return candidates.size();
    }

    // 候选名称
    public String nameAt(int i) {
        return candidates.get(i);
    }

    // 当前选中序号
    public int index() {
        return index;
    }

    // 是否键盘导航
    public boolean navigated() {
        return navigated;
    }

    // 上下移动候选
    public void move(int delta) {
        index = delta < 0
            ? (index > 0 ? index - 1 : candidates.size() - 1)
            : (index < candidates.size() - 1 ? index + 1 : 0);
        navigated = true;
    }

    // 滚轮移动候选
    public void scrollBy(int scrollY) {
        index = Animation.clamp(index - scrollY, 0, candidates.size() - 1);
        navigated = true;
    }

    // 计算弹窗位置
    private int[] geometry(Font font, EditBox chatField, int msgTop) {
        int maxW = 60;
        for (String name : candidates) maxW = Math.max(maxW, font.width(name));
        int visibleRows = Math.min(candidates.size(), 8);
        int popupW = maxW + 12;
        int popupH = visibleRows * font.lineHeight + 4;
        int popupX = chatField.getX();
        int popupY = chatField.getY() - popupH - 2;
        if (popupY < msgTop) popupY = chatField.getY() + chatField.getHeight() + 2;
        return new int[]{popupX, popupY, popupW, popupH};
    }

    // 检测提及点击
    public int hitIndex(Font font, EditBox chatField, int msgTop, double mouseX, double mouseY) {
        if (!visible || candidates.isEmpty()) return -1;
        int[] r = geometry(font, chatField, msgTop);
        int popupX = r[0], popupY = r[1], popupW = r[2], popupH = r[3];
        if (mouseX >= popupX && mouseX <= popupX + popupW
            && mouseY >= popupY && mouseY <= popupY + popupH) {
            int relY = (int) mouseY - popupY - 2;
            int idx = relY / font.lineHeight;
            int startIdx = Math.max(0, index - Math.min(candidates.size(), 8) + 1);
            idx += startIdx;
            if (idx >= 0 && idx < candidates.size()) return idx;
        }
        return -1;
    }

    // 绘制提及弹窗
    public void render(Object g, Font font, ChatBubbleTheme.Colors c, EditBox chatField,
                       int msgTop, float alpha) {
        if (!visible || candidates.isEmpty()) return;
        int[] r = geometry(font, chatField, msgTop);
        int popupX = r[0], popupY = r[1], popupW = r[2], popupH = r[3];
        ColoredTextureRenderer.drawWithAlpha(g, UiTextureManager.id(UiElement.POPUP_BG), popupX, popupY, popupW, popupH, alpha);
        GuiTextApi.border(g, popupX, popupY, popupW, popupH, ChatBubbleTheme.alphaBlend(c.divider(), (int) (255 * alpha)));
        int rows = Math.min(candidates.size(), 8);
        int startIdx = Math.max(0, index - rows + 1);
        int endIdx = Math.min(candidates.size(), startIdx + rows);
        if (endIdx - startIdx < rows) startIdx = Math.max(0, endIdx - rows);
        for (int i = startIdx; i < endIdx; i++) {
            int ly = popupY + 2 + (i - startIdx) * font.lineHeight;
            if (i == index)
                GuiApi.fill(g, popupX + 1, ly, popupX + popupW - 1, ly + font.lineHeight, c.popupHover());
            GuiTextApi.drawString(g, font, candidates.get(i), popupX + 4, ly, c.textPrimary(), false);
        }
    }
}
