package com.niuqu.chatbubble.ui;

import com.niuqu.chatbubble.chat.GroupChannelState;
import com.niuqu.chatbubble.render.ChatBubbleTheme;
import com.niuqu.chatbubble.render.GuiApi;
import com.niuqu.chatbubble.render.GuiTextApi;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

// 聊天标签栏
public final class ChatTabStrip {
    public static final int TAB_H = 16;

    private List<Object[]> cache;
    private int cacheFontHeight = -1;
    private int cacheGroupStamp = -1;

    // 判断标签栏可见
    public boolean visible(boolean whisperMode) {
        String active = GroupChannelState.active();
        boolean groupMode = active != null && !GroupChannelState.isPseudoTab(active)
            && !GroupChannelState.TAB_ALL.equals(active);
        return !groupMode && !whisperMode
            && (GroupChannelState.supported()
                || Minecraft.getInstance().getCurrentServer() == null);
    }

    // 生成群组标签戳
    private static int groupStamp() {
        int s = GroupChannelState.myGroups.size();
        for (String g : GroupChannelState.myGroups) s = s * 31 + g.hashCode();
        return s;
    }

    // 计算标签布局
    private List<Object[]> layout(Font font) {
        int stamp = groupStamp();
        if (cache != null
                && cacheFontHeight == font.lineHeight
                && stamp == cacheGroupStamp) {
            return cache;
        }
        List<Object[]> tabs = new ArrayList<>();
        java.util.function.BiConsumer<String, String> add = (label, tab) -> {
            int w = font.width(label) + 12;
            tabs.add(new Object[]{w, tab, label});
        };
        add.accept(Component.translatable("e33chat.group.tab_all").getString(), GroupChannelState.TAB_ALL);
        add.accept(Component.translatable("e33chat.group.tab_world").getString(), GroupChannelState.TAB_WORLD);
        add.accept(Component.translatable("e33chat.group.tab_system").getString(), GroupChannelState.TAB_SYSTEM);
        tabs.add(new Object[]{TAB_H - 2, "+", "+"});
        cache = tabs;
        cacheFontHeight = font.lineHeight;
        cacheGroupStamp = stamp;
        return tabs;
    }

    // 绘制标签栏
    public void render(Object g, Font font, ChatBubbleTheme.Colors c, boolean groupBrowserVisible,
                       int panelX, int tabY, int mouseX, int mouseY, float alpha) {
        String active = GroupChannelState.active();
        int cx = panelX + 4;
        for (Object[] t : layout(font)) {
            int tw = (Integer) t[0];
            String tab = (String) t[1], label = (String) t[2];
            int tx = cx;
            cx += tw + 4;
            boolean sel = label.equals("+") ? groupBrowserVisible : tab.equals(active);
            boolean hov = mouseX >= tx && mouseX <= tx + tw && mouseY >= tabY && mouseY <= tabY + TAB_H;
            int bg = sel ? c.sidebarItemSelected()
                : hov ? c.sidebarItemHover() : c.popupBg();
            GuiApi.fill(g, tx, tabY, tx + tw, tabY + TAB_H,
                ChatBubbleTheme.alphaBlend(bg, (int) (255 * alpha)));
            int textY = tabY + (TAB_H - font.lineHeight) / 2 + 1;
            int color = ChatBubbleTheme.alphaBlend(
                sel ? c.textPrimary() : c.textSecondary(), (int) (255 * alpha));
            if (label.equals("+")) {
                int cx2 = tx + tw / 2 - font.width("+") / 2;
                GuiTextApi.drawString(g, font, "+", cx2, textY, color, false);
            } else {
                GuiTextApi.drawString(g, font, label, tx + 6, textY, color, false);
                if (GroupChannelState.unread(tab) > 0) {
                    int dot = 4;
                    int dx = tx + tw - dot - 3;
                    int dy = tabY + (TAB_H - dot) / 2;
                    GuiApi.fill(g, dx, dy, dx + dot, dy + dot, 0xFFFF5555);
                }
            }
        }
    }

    // 检测标签栏点击
    public String hitTest(Font font, boolean whisperMode, int panelX, int msgTop,
                          double mouseX, double mouseY) {
        if (!visible(whisperMode)) return null;
        int tabY = msgTop;
        if (mouseY < tabY || mouseY > tabY + TAB_H) return null;
        int cx = panelX + 4;
        for (Object[] t : layout(font)) {
            int tw = (Integer) t[0];
            if (mouseX >= cx && mouseX <= cx + tw) return (String) t[1];
            cx += tw + 4;
        }
        return null;
    }
}
