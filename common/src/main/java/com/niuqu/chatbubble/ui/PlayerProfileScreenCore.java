package com.niuqu.chatbubble.ui;

import com.niuqu.chatbubble.compat.InputCompat;
import com.niuqu.chatbubble.compat.ScreenCore;
import com.niuqu.chatbubble.compat.ScreenHost;
import com.niuqu.chatbubble.render.Appearance;
import com.niuqu.chatbubble.render.ChatBubbleTheme;
import com.niuqu.chatbubble.render.GuiTextApi;
import com.niuqu.chatbubble.render.RoundRectRenderer;
import com.niuqu.chatbubble.render.SkinResolver;
import com.niuqu.chatbubble.service.ClientActions;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.UUID;

// 玩家资料界面核心
public class PlayerProfileScreenCore implements ScreenCore {
    private static final int PANEL_W = 220;
    private static final int PANEL_H = 196;
    private static final int BTN_H = 16;

    private final ScreenHost host;
    private final Screen parent;
    private final String playerName;

    private int panelX, panelY;
    private int btnWhisperX, btnCopyX, btnY, btnW;

    // 构造资料界面核心
    public PlayerProfileScreenCore(ScreenHost host, Screen parent, String playerName) {
        this.host = host;
        this.parent = parent;
        this.playerName = playerName;
    }

    // 初始化界面控件
    public void init() {
        int width = host.width();
        int height = host.height();
        panelX = (width - PANEL_W) / 2;
        panelY = (height - PANEL_H) / 2;
        btnW = (PANEL_W - 24 - 8) / 2;
        btnWhisperX = panelX + 12;
        btnCopyX = btnWhisperX + btnW + 8;
        btnY = panelY + PANEL_H - 12 - BTN_H;
    }

    // 绘制资料界面
    public void render(Object g, int mouseX, int mouseY, float partialTick) {
        Font font = host.font();
        ChatBubbleTheme.Colors c = Appearance.snapshot();
        RoundRectRenderer.fill(g, panelX + 2, panelY + 3, panelX + PANEL_W + 2, panelY + PANEL_H + 3,
            8, 0x55000000);
        RoundRectRenderer.fill(g, panelX, panelY, panelX + PANEL_W, panelY + PANEL_H,
            8, 0xF21A1C20);
        Object info = info();
        boolean online = info != null;
        Minecraft mc = Minecraft.getInstance();
        boolean isSelf = mc.player != null
            && mc.player.getName().getString().equalsIgnoreCase(playerName);
        Object profile = online ? call(info, "getProfile") : null;
        UUID uuid = profile != null ? asUuid(call(profile, "getId")) : null;
        int headS = 40;
        int headX = panelX + (PANEL_W - headS) / 2;
        int headY = panelY + 14;
        SkinResolver.drawAvatar(g, uuid, playerName, headX, headY, headS, headS + 6, 1f, !isSelf && !online);
        int nameW = font.width(playerName);
        String badge = Component.translatable(isSelf ? "e33chat.profile.self"
            : online ? "e33chat.profile.online" : "e33chat.profile.offline").getString();
        int badgeColor = isSelf ? 0xFF55FFFF : online ? 0xFF55FF55 : 0xFF888888;
        int totalW = nameW + 6 + font.width(badge);
        int nameX = panelX + (PANEL_W - totalW) / 2;
        int nameY = headY + headS + 8;
        GuiTextApi.draw(g, font, playerName, nameX, nameY, c.textPrimary(), false);
        GuiTextApi.draw(g, font, badge, nameX + nameW + 6, nameY, badgeColor, false);
        int fieldX = panelX + 16;
        int fieldY = nameY + 18;
        int lineH = font.lineHeight + 4;
        fieldY = drawField(g, font, Component.translatable("e33chat.profile.uuid").getString(),
            uuid != null ? uuid.toString() : "—", fieldX, fieldY, lineH, c);
        Object latency = online ? call(info, "getLatency") : null;
        fieldY = drawField(g, font, Component.translatable("e33chat.profile.latency").getString(),
            latency != null ? latency + " ms" : "—", fieldX, fieldY, lineH, c);
        drawField(g, font, Component.translatable("e33chat.profile.gamemode").getString(),
            modeName(online ? call(info, "getGameMode") : null), fieldX, fieldY, lineH, c);
        boolean hoverW = over(mouseX, mouseY, btnWhisperX, btnY, btnW, BTN_H);
        boolean hoverC = over(mouseX, mouseY, btnCopyX, btnY, btnW, BTN_H);
        RoundRectRenderer.fill(g, btnWhisperX, btnY, btnWhisperX + btnW, btnY + BTN_H, 4,
            hoverW ? 0xFF3A5FCD : 0xFF2C4A9E);
        RoundRectRenderer.fill(g, btnCopyX, btnY, btnCopyX + btnW, btnY + BTN_H, 4,
            hoverC ? 0xFF4A4A52 : 0xFF36363E);
        String whisperLabel = Component.translatable("e33chat.context.whisper").getString();
        String copyLabel = Component.translatable("e33chat.profile.copy_uuid").getString();
        GuiTextApi.draw(g, font, whisperLabel,
            btnWhisperX + (btnW - font.width(whisperLabel)) / 2, btnY + 4, 0xFFFFFFFF, false);
        GuiTextApi.draw(g, font, copyLabel,
            btnCopyX + (btnW - font.width(copyLabel)) / 2, btnY + 4, 0xFFFFFFFF, false);
    }

    // 绘制信息字段
    private int drawField(Object g, Font font, String label, String value, int x, int y, int lineH,
                          ChatBubbleTheme.Colors c) {
        GuiTextApi.draw(g, font, label, x, y, c.textSecondary(), false);
        String v = value;
        int maxW = PANEL_W - 32 - 60;
        if (font.width(v) > maxW) v = font.plainSubstrByWidth(v, maxW - font.width("…")) + "…";
        GuiTextApi.draw(g, font, v, x + 60, y, c.textPrimary(), false);
        return y + lineH;
    }

    // 获取玩家列表信息
    private Object info() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return null;
        Object handler = call(mc, "getConnection");
        if (handler == null) return null;
        Object exact = call(handler, "getPlayerInfo", playerName);
        if (exact != null) return exact;
        Object players = call(handler, "getOnlinePlayers");
        if (players instanceof Iterable<?> iterable) {
            for (Object entry : iterable) {
                Object profile = call(entry, "getProfile");
                Object name = profile == null ? null : call(profile, "getName");
                if (name instanceof String s && s.equalsIgnoreCase(playerName)) return entry;
            }
        }
        return null;
    }

    // 取游戏模式名称
    private static String modeName(Object mode) {
        if (mode == null) return "—";
        for (String name : new String[]{"getTranslatableName", "getLongDisplayName", "getDisplayName", "getName"}) {
            Object value = call(mode, name);
            if (value instanceof Component component) return component.getString();
            if (value != null) return value.toString();
        }
        return mode.toString();
    }

    // 处理鼠标点击
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        button = InputCompat.glfwButton(button);
        if (button == 0) {
            if (over(mouseX, mouseY, btnWhisperX, btnY, btnW, BTN_H)) {
                close();
                ClientActions.sendCommand("msg " + playerName + " ");
                return true;
            }
            if (over(mouseX, mouseY, btnCopyX, btnY, btnW, BTN_H)) {
                Object profile = info() != null ? call(info(), "getProfile") : null;
                Object id = profile != null ? call(profile, "getId") : null;
                setClipboard(id != null ? id.toString() : playerName);
                return true;
            }
            if (!over(mouseX, mouseY, panelX, panelY, PANEL_W, PANEL_H)) {
                close();
                return true;
            }
        }
        return false;
    }

    // 关闭资料界面
    public void close() {
        host.openScreen(parent);
    }

    // 是否暂停游戏
    public boolean shouldPause() {
        return false;
    }

    // 判断点在矩形内
    private static boolean over(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx <= x + w && my >= y && my <= y + h;
    }

    // 转玩家标识
    private static UUID asUuid(Object value) {
        return value instanceof UUID uuid ? uuid : null;
    }

    // 写入剪贴板
    private static void setClipboard(String text) {
        Object mc = Minecraft.getInstance();
        Object keyboard = field(mc, "keyboardHandler");
        if (keyboard == null) keyboard = field(mc, "keyboard");
        call(keyboard, "setClipboard", text);
    }

    // 反射调用方法
    private static Object call(Object target, String name, Object... args) {
        if (target == null) return null;
        for (Method m : target.getClass().getMethods()) {
            if (!m.getName().equals(name) || m.getParameterCount() != args.length) continue;
            if (!compatible(m.getParameterTypes(), args)) continue;
            try {
                m.setAccessible(true);
                return m.invoke(target, args);
            } catch (Throwable ignored) {
            }
        }
        return null;
    }

    // 参数类型兼容判断
    private static boolean compatible(Class<?>[] types, Object[] args) {
        for (int i = 0; i < types.length; i++) {
            Object arg = args[i];
            if (arg == null) {
                if (types[i].isPrimitive()) return false;
            } else if (!boxed(types[i]).isInstance(arg)) {
                return false;
            }
        }
        return true;
    }

    // 装箱类型
    private static Class<?> boxed(Class<?> type) {
        if (!type.isPrimitive()) return type;
        if (type == int.class) return Integer.class;
        if (type == long.class) return Long.class;
        if (type == float.class) return Float.class;
        if (type == double.class) return Double.class;
        if (type == boolean.class) return Boolean.class;
        if (type == short.class) return Short.class;
        if (type == byte.class) return Byte.class;
        if (type == char.class) return Character.class;
        return type;
    }

    // 反射读取字段
    private static Object field(Object target, String name) {
        if (target == null) return null;
        Class<?> cur = target.getClass();
        while (cur != null) {
            try {
                Field f = cur.getDeclaredField(name);
                f.setAccessible(true);
                return f.get(target);
            } catch (Throwable ignored) {
                cur = cur.getSuperclass();
            }
        }
        return null;
    }
}
