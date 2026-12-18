package com.niuqu.chatbubble.ui;

import com.niuqu.chatbubble.compat.InputCompat;
import com.niuqu.chatbubble.compat.ScreenCore;
import com.niuqu.chatbubble.compat.ScreenHost;
import com.niuqu.chatbubble.render.Animation;
import com.niuqu.chatbubble.render.Appearance;
import com.niuqu.chatbubble.render.ChatBubbleTheme;
import com.niuqu.chatbubble.render.GuiApi;
import com.niuqu.chatbubble.render.GuiTextApi;
import com.niuqu.chatbubble.render.PanelBackground;
import com.niuqu.chatbubble.render.RoundRectRenderer;
import com.niuqu.chatbubble.service.Services;
import com.niuqu.chatbubble.texture.ColoredTextureRenderer;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

// 面板背景裁剪界面核心
public class PanelCropScreenCore implements ScreenCore {
    private static final int PAD = 16;
    private static final int BTN_H = 20;
    private static final int BTN_W = 90;
    private static final float MIN_ZOOM = 1f;
    private static final float MAX_ZOOM = 8f;

    private final ScreenHost host;
    private final Screen parent;

    private float centerX, centerY, zoom;

    private int imgX, imgY, dispW, dispH;
    private int btnCancelX, btnConfirmX, btnY;
    private boolean dragging;
    private int lastKnownSize = -1;

    // 构造裁剪界面核心
    public PanelCropScreenCore(ScreenHost host, Screen parent) {
        this.host = host;
        this.parent = parent;
        PanelBackground.Crop c = PanelBackground.parseCrop(Services.config().panelBgCrop());
        this.centerX = c.centerX();
        this.centerY = c.centerY();
        this.zoom = c.zoom();
    }

    // 初始化裁剪界面
    public void init() {
        PanelBackground.ensureLoaded();
        lastKnownSize = PanelBackground.imageWidth() * 10000 + PanelBackground.imageHeight();
        layout();
    }

    // 检测背景尺寸变化
    public void tick() {
        if (PanelBackground.available()) {
            int now = PanelBackground.imageWidth() * 10000 + PanelBackground.imageHeight();
            if (now != lastKnownSize) {
                lastKnownSize = now;
                init();
            }
        }
    }

    // 计算界面布局
    private void layout() {
        int texW = PanelBackground.imageWidth();
        int texH = PanelBackground.imageHeight();
        int width = host.width();
        int height = host.height();
        int availH = height - PAD * 2 - BTN_H - 24;
        int availW = width - PAD * 2;
        if (texW <= 0 || texH <= 0) {
            dispW = dispH = 0;
            imgX = imgY = 0;
        } else {
            float scale = Math.min((float) availW / texW, (float) availH / texH);
            scale = Math.min(scale, 1f);
            dispW = Math.max(1, Math.round(texW * scale));
            dispH = Math.max(1, Math.round(texH * scale));
            imgX = (width - dispW) / 2;
            imgY = PAD + (availH - dispH) / 2;
        }
        btnY = height - PAD - BTN_H;
        btnConfirmX = width - PAD - BTN_W;
        btnCancelX = btnConfirmX - BTN_W - 8;
    }

    // 计算裁剪框位置
    private int[] selectionScreenRect() {
        int texW = PanelBackground.imageWidth();
        int texH = PanelBackground.imageHeight();
        if (texW <= 0 || texH <= 0 || dispW <= 0) return null;
        float aspect = PanelBackground.lastTargetAspect();
        int targetW = Math.max(1, Math.round(aspect * 10000f));
        int targetH = 10000;
        int[] src = PanelBackground.sourceRect(texW, texH, targetW, targetH,
            new PanelBackground.Crop(centerX, centerY, zoom));
        float scale = (float) dispW / texW;
        int sx = imgX + Math.round(src[0] * scale);
        int sy = imgY + Math.round(src[1] * scale);
        int sw = Math.max(1, Math.round(src[2] * scale));
        int sh = Math.max(1, Math.round(src[3] * scale));
        return new int[]{sx, sy, sw, sh};
    }

    // 绘制裁剪界面
    public void render(Object g, int mouseX, int mouseY, float partialTick) {
        int width = host.width();
        int height = host.height();
        Font font = host.font();
        ChatBubbleTheme.Colors c = Appearance.snapshot();
        Object tex = PanelBackground.textureId();
        if (tex != null && dispW > 0) {
            ColoredTextureRenderer.drawWithAlpha(g, tex, imgX, imgY, dispW, dispH,
                0f, 0f, PanelBackground.imageWidth(), PanelBackground.imageHeight(),
                PanelBackground.imageWidth(), PanelBackground.imageHeight(), 1f);
        } else {
            String reason = PanelBackground.failed() ? "e33chat.crop.failed"
                : PanelBackground.loading() ? "e33chat.crop.loading" : "e33chat.crop.no_image";
            String msg = Component.translatable(reason).getString();
            GuiTextApi.draw(g, font, msg, (width - font.width(msg)) / 2, height / 2,
                PanelBackground.failed() ? 0xFFFF6666 : c.textSecondary(), false);
        }
        int[] sel = selectionScreenRect();
        if (sel != null) {
            int dim = 0x99000000;
            GuiApi.fill(g, imgX, imgY, imgX + dispW, sel[1], dim);
            GuiApi.fill(g, imgX, sel[1] + sel[3], imgX + dispW, imgY + dispH, dim);
            GuiApi.fill(g, imgX, sel[1], sel[0], sel[1] + sel[3], dim);
            GuiApi.fill(g, sel[0] + sel[2], sel[1], imgX + dispW, sel[1] + sel[3], dim);
            int border = 0xFFFFFFFF;
            GuiApi.fill(g, sel[0], sel[1], sel[0] + sel[2], sel[1] + 1, border);
            GuiApi.fill(g, sel[0], sel[1] + sel[3] - 1, sel[0] + sel[2], sel[1] + sel[3], border);
            GuiApi.fill(g, sel[0], sel[1], sel[0] + 1, sel[1] + sel[3], border);
            GuiApi.fill(g, sel[0] + sel[2] - 1, sel[1], sel[0] + sel[2], sel[1] + sel[3], border);
        }
        String hint = Component.translatable("e33chat.crop.hint").getString();
        GuiTextApi.draw(g, font, hint, PAD, btnY + 6, c.textSecondary(), false);
        boolean hoverCancel = over(mouseX, mouseY, btnCancelX, btnY, BTN_W, BTN_H);
        boolean hoverConfirm = over(mouseX, mouseY, btnConfirmX, btnY, BTN_W, BTN_H);
        RoundRectRenderer.fill(g, btnCancelX, btnY, btnCancelX + BTN_W, btnY + BTN_H, 4,
            hoverCancel ? 0xFF4A4A52 : 0xFF36363E);
        RoundRectRenderer.fill(g, btnConfirmX, btnY, btnConfirmX + BTN_W, btnY + BTN_H, 4,
            hoverConfirm ? 0xFF3A5FCD : 0xFF2C4A9E);
        String cancelLabel = Component.translatable("gui.cancel").getString();
        String confirmLabel = Component.translatable("gui.done").getString();
        GuiTextApi.draw(g, font, cancelLabel,
            btnCancelX + (BTN_W - font.width(cancelLabel)) / 2, btnY + 6, 0xFFFFFFFF, false);
        GuiTextApi.draw(g, font, confirmLabel,
            btnConfirmX + (BTN_W - font.width(confirmLabel)) / 2, btnY + 6, 0xFFFFFFFF, false);
    }

    // 处理鼠标点击
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        button = InputCompat.glfwButton(button);
        if (button != 0) return false;
        if (over(mouseX, mouseY, btnCancelX, btnY, BTN_W, BTN_H)) {
            close();
            return true;
        }
        if (over(mouseX, mouseY, btnConfirmX, btnY, BTN_W, BTN_H)) {
            Services.saveConfig(Services.config().withPanelBgCrop(
                PanelBackground.formatCrop(new PanelBackground.Crop(centerX, centerY, zoom))));
            host.openScreen(parent);
            return true;
        }
        int[] sel = selectionScreenRect();
        if (sel != null && over(mouseX, mouseY, sel[0], sel[1], sel[2], sel[3])) {
            dragging = true;
            return true;
        }
        return false;
    }

    // 处理鼠标拖动
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (dragging && dispW > 0 && dispH > 0) {
            centerX = Animation.clamp(centerX + (float) dragX / dispW, 0f, 1f);
            centerY = Animation.clamp(centerY + (float) dragY / dispH, 0f, 1f);
            return true;
        }
        return false;
    }

    // 处理鼠标释放
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        dragging = false;
        return false;
    }

    // 处理滚轮缩放
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (scrollY != 0) {
            zoom = Animation.clamp(zoom * (1f + 0.12f * (float) scrollY), MIN_ZOOM, MAX_ZOOM);
            return true;
        }
        return false;
    }

    // 关闭裁剪界面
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
}
