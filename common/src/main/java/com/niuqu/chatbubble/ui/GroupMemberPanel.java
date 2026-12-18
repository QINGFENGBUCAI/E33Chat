package com.niuqu.chatbubble.ui;

import com.niuqu.chatbubble.chat.GroupChannelState;
import com.niuqu.chatbubble.render.ChatBubbleTheme;
import com.niuqu.chatbubble.render.GuiApi;
import com.niuqu.chatbubble.render.GuiTextApi;
import com.niuqu.chatbubble.texture.ColoredTextureRenderer;
import com.niuqu.chatbubble.texture.UiElement;
import com.niuqu.chatbubble.texture.UiTextureManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

// 群组成员管理面板
public class GroupMemberPanel {
    public static final int ACT_NONE = 0;
    public static final int ACT_COMMAND = 201;
    public static final int ACT_INVITE = 202;
    public static final int ACT_INPUT = 203;

    static final int PANEL_W = 230;
    static final int ROW_H = 16;
    static final int INPUT_H = 14;
    static final int TITLE_H = 16;
    static final int MAX_ROWS = 8;

    public boolean visible;
    public String group;
    public String pendingCommand;

    private int px, py, w, h;
    private final List<String> rowNames = new ArrayList<>();
    private final List<String> rowRoles = new ArrayList<>();
    private final List<int[]> kickRects = new ArrayList<>();
    private final List<int[]> adminRects = new ArrayList<>();
    private int[] inputRect;
    private int[] inviteRect;

    // 打开面板
    public void open(String group) {
        this.group = group;
        this.visible = true;
        this.pendingCommand = null;
    }

    // 关闭面板
    public void close() {
        visible = false;
        group = null;
        pendingCommand = null;
    }

    // 绘制面板
    public void render(Object g, int mouseX, int mouseY, Font font, ChatBubbleTheme.Colors c,
                       int panelX, int panelW, int barTop, EditBox inviteInput, float alpha) {
        if (!visible) return;
        int a255 = (int) (255 * alpha);
        List<GroupChannelState.MemberView> members = GroupChannelState.membersOf(group);
        int rows = Math.min(members.size(), MAX_ROWS);
        int extra = members.size() > MAX_ROWS ? 1 : 0;
        String mineRole = GroupChannelState.role(group);
        boolean owner = "owner".equals(mineRole);
        boolean manager = owner || "admin".equals(mineRole);
        int footer = manager ? 4 + INPUT_H + 6 : 6;
        w = Math.max(140, Math.min(PANEL_W, panelW - 4));
        h = TITLE_H + 4 + Math.max(rows, 1) * (ROW_H + 2) + extra * (ROW_H + 2) + footer;
        px = ChatSearchPanel.clampX(panelX + panelW / 2 - w / 2, w, panelX, panelW);
        py = barTop - h - 4;
        ColoredTextureRenderer.drawWithAlpha(g, UiTextureManager.id(UiElement.CONTENT_BG),
            px, py, w, h, alpha);
        GuiTextApi.border(g, px, py, w, h, ChatBubbleTheme.alphaBlend(c.divider(), a255));
        int y = py + 3;
        String title = Component.translatable("e33chat.group.members_title",
            members.size(), GroupChannelState.memberTotal()).getString();
        String header = (group != null ? group + " · " : "") + title;
        GuiTextApi.drawString(g, font, header, px + 6, y,
            ChatBubbleTheme.alphaBlend(c.textPrimary(), a255), false);
        y += TITLE_H;
        rowNames.clear();
        rowRoles.clear();
        kickRects.clear();
        adminRects.clear();
        String selfName = selfName();
        if (members.isEmpty()) {
            GuiTextApi.drawString(g, font,
                Component.translatable("e33chat.group.members_empty").getString(),
                px + 6, y + 4, ChatBubbleTheme.alphaBlend(c.textMuted(), a255), false);
            y += ROW_H + 2;
        }
        for (int i = 0; i < rows; i++) {
            GroupChannelState.MemberView m = members.get(i);
            rowNames.add(m.name());
            rowRoles.add(m.role());
            int rowY = y;
            boolean hover = mouseX >= px + 3 && mouseX <= px + w - 3
                && mouseY >= rowY && mouseY <= rowY + ROW_H;
            if (hover) {
                GuiApi.fill(g, px + 3, rowY, px + w - 3, rowY + ROW_H,
                    ChatBubbleTheme.alphaBlend(c.sidebarItemHover(), a255));
            }
            int textY = rowY + (ROW_H - font.lineHeight) / 2 + 1;
            GuiTextApi.drawString(g, font, m.name(), px + 6, textY,
                ChatBubbleTheme.alphaBlend(c.textPrimary(), a255), false);
            String roleText = Component.translatable(roleKey(m.role())).getString();
            GuiTextApi.drawString(g, font, roleText, px + 6 + font.width(m.name()) + 4, textY,
                ChatBubbleTheme.alphaBlend(c.textMuted(), a255), false);
            boolean self = m.name().equalsIgnoreCase(selfName);
            int bx = px + w - 6;
            int by = rowY + 1;
            int bh = ROW_H - 2;
            boolean canKick = manager && !self && !"owner".equals(m.role())
                && (owner || "member".equals(m.role()));
            int[] adminRect = null;
            if (owner && !self && !"owner".equals(m.role())) {
                String label = Component.translatable("admin".equals(m.role())
                    ? "e33chat.group.unadmin_btn" : "e33chat.group.admin_btn").getString();
                int bw = font.width(label) + 8;
                int ax = bx - bw;
                boolean hov = mouseX >= ax && mouseX <= ax + bw && mouseY >= by && mouseY <= by + bh;
                drawButton(g, font, label, ax, by, bw, bh, hov, c, a255);
                adminRect = new int[]{ax, by, ax + bw, by + bh};
                bx = ax - 3;
            }
            int[] kickRect = null;
            if (canKick) {
                String label = Component.translatable("e33chat.group.kick_btn").getString();
                int bw = font.width(label) + 8;
                int kx = bx - bw;
                boolean hov = mouseX >= kx && mouseX <= kx + bw && mouseY >= by && mouseY <= by + bh;
                drawButton(g, font, label, kx, by, bw, bh, hov, c, a255);
                kickRect = new int[]{kx, by, kx + bw, by + bh};
            }
            kickRects.add(kickRect);
            adminRects.add(adminRect);
            y += ROW_H + 2;
        }
        if (members.size() > MAX_ROWS) {
            GuiTextApi.drawString(g, font,
                Component.translatable("e33chat.group.members_more", members.size() - MAX_ROWS).getString(),
                px + 6, y + 1, ChatBubbleTheme.alphaBlend(c.textMuted(), a255), false);
            y += ROW_H + 2;
        }
        y += 4;
        if (!manager) {
            inviteInput.setVisible(false);
            inputRect = null;
            inviteRect = null;
            return;
        }
        int inputW = w - 8 - 52;
        ColoredTextureRenderer.drawWithAlpha(g, UiTextureManager.id(UiElement.INPUT_BG),
            px + 4, y, inputW, INPUT_H, alpha);
        boolean inputHover = mouseX >= px + 4 && mouseX <= px + 4 + inputW
            && mouseY >= y && mouseY <= y + INPUT_H;
        if (inputHover || inviteInput.isFocused())
            GuiTextApi.border(g, px + 4, y, inputW, INPUT_H,
                ChatBubbleTheme.alphaBlend(c.textMuted(), a255));
        inviteInput.setX(px + 6);
        inviteInput.setY(y + 3);
        inviteInput.setWidth(inputW - 4);
        inviteInput.setVisible(true);
        if (inviteInput.getValue().isEmpty()) {
            GuiTextApi.drawString(g, font,
                Component.translatable("e33chat.group.invite_placeholder").getString(),
                px + 6, y + 3, ChatBubbleTheme.alphaBlend(c.textMuted(), a255), false);
        }
        String invite = Component.translatable("e33chat.group.invite_btn").getString();
        int bw = font.width(invite) + 8;
        int bx = px + w - bw - 4;
        boolean btnHover = mouseX >= bx && mouseX <= bx + bw && mouseY >= y && mouseY <= y + INPUT_H;
        GuiApi.fill(g, bx, y, bx + bw, y + INPUT_H,
            ChatBubbleTheme.alphaBlend(btnHover ? c.contextHover() : c.popupBg(), a255));
        GuiTextApi.border(g, bx, y, bw, INPUT_H, ChatBubbleTheme.alphaBlend(c.divider(), a255));
        GuiTextApi.drawString(g, font, invite, bx + 4, y + (INPUT_H - font.lineHeight) / 2 + 1,
            ChatBubbleTheme.alphaBlend(c.textPrimary(), a255), false);
        inputRect = new int[]{px + 4, y, px + 4 + inputW, y + INPUT_H};
        inviteRect = new int[]{bx, y, bx + bw, y + INPUT_H};
    }

    // 处理点击事件
    public int handleClick(double mx, double my, Font font, EditBox inviteInput) {
        if (!visible) return ACT_NONE;
        if (mx < px || mx > px + w || my < py || my > py + h) return -1;
        if (inputRect != null && over(mx, my, inputRect)) return ACT_INPUT;
        if (inviteRect != null && over(mx, my, inviteRect)) {
            String target = inviteInput.getValue().trim();
            if (target.isEmpty()) return ACT_NONE;
            pendingCommand = "e33chat group invite " + group + " " + target;
            return ACT_INVITE;
        }
        for (int i = 0; i < kickRects.size(); i++) {
            int[] r = kickRects.get(i);
            if (r != null && over(mx, my, r)) {
                pendingCommand = "e33chat group kick " + group + " " + rowNames.get(i);
                return ACT_COMMAND;
            }
        }
        for (int i = 0; i < adminRects.size(); i++) {
            int[] r = adminRects.get(i);
            if (r != null && over(mx, my, r)) {
                boolean isAdmin = "admin".equals(rowRoles.get(i));
                pendingCommand = "e33chat group " + (isAdmin ? "unadmin" : "admin") + " "
                    + group + " " + rowNames.get(i);
                return ACT_COMMAND;
            }
        }
        return -1;
    }

    // 判断点击面板
    public boolean isClickOnPanel(double mx, double my) {
        return visible && mx >= px && mx <= px + w && my >= py && my <= py + h;
    }

    // 绘制按钮
    private static void drawButton(Object g, Font font, String label, int x, int y, int w, int h,
                                   boolean hover, ChatBubbleTheme.Colors c, int a255) {
        GuiApi.fill(g, x, y, x + w, y + h,
            ChatBubbleTheme.alphaBlend(hover ? c.contextHover() : c.popupBg(), a255));
        GuiTextApi.drawString(g, font, label, x + 4, y + (h - font.lineHeight) / 2 + 1,
            ChatBubbleTheme.alphaBlend(c.textSecondary(), a255), false);
    }

    // 身份语言键
    private static String roleKey(String role) {
        if ("owner".equals(role)) return "e33chat.group.member_owner";
        if ("admin".equals(role)) return "e33chat.group.member_admin";
        return "e33chat.group.member_normal";
    }

    // 当前玩家名
    private static String selfName() {
        var player = Minecraft.getInstance().player;
        return player != null ? player.getName().getString() : "";
    }

    // 判断点在矩形内
    private static boolean over(double mx, double my, int[] r) {
        return mx >= r[0] && mx <= r[2] && my >= r[1] && my <= r[3];
    }
}
