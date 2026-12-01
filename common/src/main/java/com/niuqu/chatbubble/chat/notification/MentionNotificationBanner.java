package com.niuqu.chatbubble.chat.notification;

import com.niuqu.chatbubble.render.Animation;
import com.niuqu.chatbubble.render.AnimationStyle;
import com.niuqu.chatbubble.render.Appearance;
import com.niuqu.chatbubble.render.ChatBubbleTheme;
import com.niuqu.chatbubble.render.GuiTextApi;
import com.niuqu.chatbubble.render.MatrixApi;
import com.niuqu.chatbubble.render.RoundRectRenderer;
import com.niuqu.chatbubble.render.SkinResolver;
import com.niuqu.chatbubble.render.UiTokens;
import com.niuqu.chatbubble.service.Services;
import com.niuqu.chatbubble.store.ChatMessageStore;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

// 提及通知横幅
public class MentionNotificationBanner {
    public static final MentionNotificationBanner INSTANCE = new MentionNotificationBanner();

    public enum NotificationType { MENTION, QUOTE, WHISPER, SYSTEM }

    private static final long VISIBLE_MS_PERIOD = 1000;
    private static final long SLIDE_IN_MS = 250;
    private static final long PUSH_MS = 200;
    private static final long EXIT_MS = 150;
    private static final int AVATAR = 24;
    private static final int AVATAR_HAT = 26;
    private static final int AVATAR_X = 8;
    private static final int TEXT_X = AVATAR_X + AVATAR + 6;
    private static final int TEXT_X_PLAIN = 8;
    private static final int MAX_TEXT_W = 170;
    private static final int BANNER_H = 36;
    private static final int MAX_MSG_LINES = 2;
    private static final int SHADOW_OFF = UiTokens.SHADOW_OFFSET_PANEL;
    private static final float COMPACT_SCALE = 0.75f;
    private static final float STACK_OVERLAP = 0.5f;

    private final List<ActiveBanner> banners = new ArrayList<>();
    private final List<ExitingBanner> exiting = new ArrayList<>();

    // 私有构造
    private MentionNotificationBanner() {}

    // 加入横幅队列
    public void enqueue(UUID senderUUID, Component senderName, Component content,
                        int messageIndex, NotificationType type) {
        Minecraft mc = Minecraft.getInstance();
        Font font = mc.font;
        String prefix = switch (type) {
            case MENTION -> Component.translatable("e33chat.banner.mention").getString();
            case QUOTE -> Component.translatable("e33chat.banner.quote").getString();
            case WHISPER -> Component.translatable("e33chat.banner.whisper").getString();
            case SYSTEM -> Component.translatable("e33chat.banner.system").getString();
        };
        Component labeledName = Component.literal(prefix).append(senderName);
        boolean hasAvatar = type != NotificationType.SYSTEM;
        int textOriginX = hasAvatar ? TEXT_X : TEXT_X_PLAIN;
        int maxTextW = Math.min(MAX_TEXT_W, mc.getWindow().getGuiScaledWidth() - textOriginX - 12);
        int dotsW = font.width("...");
        int contentMaxW = hasAvatar ? maxTextW : Math.max(40, maxTextW - font.width(prefix));
        List<FormattedCharSequence> nameLines = font.split(labeledName, maxTextW);
        FormattedCharSequence nameSeq;
        if (nameLines.isEmpty()) {
            nameSeq = FormattedCharSequence.EMPTY;
        } else if (nameLines.size() > 1) {
            String plainName = font.plainSubstrByWidth(labeledName.getString(), maxTextW - dotsW) + "...";
            nameSeq = font.split(Component.literal(plainName), maxTextW).get(0);
        } else {
            nameSeq = nameLines.get(0);
        }
        List<FormattedCharSequence> msgLines = font.split(content, contentMaxW);
        if (msgLines.size() > MAX_MSG_LINES) {
            msgLines = font.split(truncateStyled(content, contentMaxW * 2 - dotsW, font, "..."), contentMaxW);
            if (msgLines.size() > MAX_MSG_LINES)
                msgLines = msgLines.subList(0, MAX_MSG_LINES);
        }
        int textW = font.width(nameSeq);
        for (FormattedCharSequence line : msgLines) textW = Math.max(textW, font.width(line));
        if (!hasAvatar && !msgLines.isEmpty()) {
            textW = Math.max(textW, font.width(nameSeq) + font.width(msgLines.get(0)));
        }
        int bannerW = textOriginX + textW + 12;
        int bannerH = hasAvatar ? BANNER_H
            : font.lineHeight * msgLines.size() + 10;
        PendingBanner pb = new PendingBanner(senderUUID, senderName, content, messageIndex,
            type, hasAvatar, nameSeq, msgLines, textW, bannerW, bannerH);
        addBanner(pb);
    }

    // 待显示横幅数量
    public int pendingCount() { return banners.size() + exiting.size(); }

    // 更新横幅状态
    public void tick() {
        if (banners.isEmpty() && exiting.isEmpty()) return;
        long now = System.currentTimeMillis();
        List<ActiveBanner> expired = new ArrayList<>();
        for (ActiveBanner b : banners) {
            if (now >= b.totalVisibleMs) expired.add(b);
        }
        if (!expired.isEmpty()) {
            for (ActiveBanner b : banners) {
                b.fromY = currentY(b, now);
                b.fromScale = currentScale(b, now);
            }
            for (ActiveBanner b : expired) {
                float y = b.fromY;
                float scale = b.fromScale;
                banners.remove(b);
                exiting.add(new ExitingBanner(b.data, now, y, scale));
            }
            for (ActiveBanner b : banners) {
                b.enterStartMs = -1;
                b.pushStartMs = now;
            }
        }
        exiting.removeIf(e -> now - e.startMs >= EXIT_MS);
        if (!banners.isEmpty() || !exiting.isEmpty()) {
            ChatMessageStore.debugLog(() -> "[e33chat] Banner stack | visible=" + banners.size()
                + " | exiting=" + exiting.size());
        }
    }

    // 渲染全部横幅
    public void render(Object g, int screenW, int screenH) {
        if (!Services.config().mentionBannerEnabled()) return;
        if (banners.isEmpty() && exiting.isEmpty()) return;
        long now = System.currentTimeMillis();
        AnimationStyle exitStyle = AnimationStyle.parse(Services.config().bannerAnimStyle());
        for (ExitingBanner e : exiting) {
            float t = Math.min(1f, (float) (now - e.startMs) / EXIT_MS);
            float y = e.y;
            float scale = e.scale;
            float alpha;
            if (exitStyle == AnimationStyle.NONE) {
                alpha = 0f;
            } else if (exitStyle == AnimationStyle.SLIDE) {
                float ease = t * t;
                y = e.y - (e.data.bannerH * e.scale) * ease;
                alpha = exitFade(1f - t);
            } else if (exitStyle == AnimationStyle.FADE) {
                alpha = exitFade(1f - t);
            } else {
                alpha = exitFade(1f - t);
                scale = e.scale * (1f - 0.5f * t);
            }
            renderBanner(g, e.data, screenW, y, scale, alpha);
        }
        for (int i = banners.size() - 1; i >= 0; i--) {
            ActiveBanner b = banners.get(i);
            float y = currentY(b, now);
            float scale = currentScale(b, now);
            float alpha = currentAlpha(b, now);
            renderBanner(g, b.data, screenW, y, scale, alpha);
        }
    }

    // 添加横幅
    private void addBanner(PendingBanner pb) {
        long now = System.currentTimeMillis();
        int maxStack = maxStack();
        exiting.clear();
        for (ActiveBanner b : banners) {
            b.fromY = currentY(b, now);
            b.fromScale = currentScale(b, now);
        }
        if (banners.size() >= maxStack && !banners.isEmpty()) {
            ActiveBanner oldest = banners.get(banners.size() - 1);
            exiting.add(new ExitingBanner(oldest.data, now, oldest.fromY, oldest.fromScale));
            banners.remove(banners.size() - 1);
        }
        ActiveBanner nb = new ActiveBanner(pb, now, now + visibleDurationMs(), now);
        banners.add(0, nb);
        for (ActiveBanner b : banners) {
            if (b != nb) {
                b.enterStartMs = -1;
                b.pushStartMs = now;
            }
        }
    }

    // 可见持续时长
    private long visibleDurationMs() {
        return (long) Services.config().mentionBannerDuration() * VISIBLE_MS_PERIOD;
    }

    // 最大堆叠数量
    private int maxStack() {
        Integer v = Services.config().bannerMaxStack();
        int value = v != null ? v : 3;
        return Math.max(1, Math.min(5, value));
    }

    // 目标纵向位置
    private float targetY(int index, ActiveBanner b) {
        float y = Services.config().bannerOffsetY();
        for (int i = 0; i < index; i++) {
            ActiveBanner prev = banners.get(i);
            float prevScale = i == 0 ? 1f : COMPACT_SCALE;
            y += prev.data.bannerH * prevScale * STACK_OVERLAP;
        }
        return y;
    }

    // 目标缩放比例
    private float targetScale(int index) {
        return index == 0 ? 1f : COMPACT_SCALE;
    }

    // 当前纵向位置
    private float currentY(ActiveBanner b, long now) {
        int i = banners.indexOf(b);
        if (i < 0) return Services.config().bannerOffsetY();
        float target = targetY(i, b);
        if (b.pushStartMs >= 0) {
            float t = Math.min(1f, (float) (now - b.pushStartMs) / PUSH_MS);
            float e = Animation.easeOutCubic(t);
            return b.fromY + (target - b.fromY) * e;
        }
        if (i == 0 && b.enterStartMs >= 0) {
            long elapsed = now - b.enterStartMs;
            if (elapsed < SLIDE_IN_MS) {
                float raw = Math.min(1f, (float) elapsed / SLIDE_IN_MS);
                AnimationStyle bstyle = AnimationStyle.parse(Services.config().bannerAnimStyle());
                if (bstyle == AnimationStyle.SLIDE) {
                    float c = 1.70158f;
                    float slide = 1f + c * (float) Math.pow(raw - 1, 3) + c * (float) Math.pow(raw - 1, 2);
                    return (-b.data.bannerH) + slide * b.data.bannerH + Services.config().bannerOffsetY();
                }
            }
        }
        return target;
    }

    // 当前缩放比例
    private float currentScale(ActiveBanner b, long now) {
        int i = banners.indexOf(b);
        if (i < 0) return 1f;
        float target = targetScale(i);
        if (b.pushStartMs >= 0) {
            float t = Math.min(1f, (float) (now - b.pushStartMs) / PUSH_MS);
            float e = Animation.easeOutCubic(t);
            return b.fromScale + (target - b.fromScale) * e;
        }
        if (i == 0 && b.enterStartMs >= 0) {
            long elapsed = now - b.enterStartMs;
            if (elapsed < SLIDE_IN_MS) {
                float raw = Math.min(1f, (float) elapsed / SLIDE_IN_MS);
                AnimationStyle bstyle = AnimationStyle.parse(Services.config().bannerAnimStyle());
                if (bstyle == AnimationStyle.ZOOM) {
                    return 0.8f + 0.2f * Animation.easeOutBack(raw);
                }
            }
        }
        return target;
    }

    // 当前透明度
    private float currentAlpha(ActiveBanner b, long now) {
        if (b.pushStartMs >= 0) return 1f;
        int i = banners.indexOf(b);
        if (i == 0 && b.enterStartMs >= 0) {
            long elapsed = now - b.enterStartMs;
            if (elapsed < SLIDE_IN_MS) {
                float raw = Math.min(1f, (float) elapsed / SLIDE_IN_MS);
                AnimationStyle bstyle = AnimationStyle.parse(Services.config().bannerAnimStyle());
                if (bstyle == AnimationStyle.NONE) return 1f;
                if (bstyle == AnimationStyle.SLIDE) return Math.min(1f, raw / 0.6f);
                return Animation.easeOutQuad(raw);
            }
        }
        return 1f;
    }

    // 渲染单个横幅
    private void renderBanner(Object g, PendingBanner b, int screenW,
                              float y, float scale, float alpha) {
        if (alpha <= 0.003f) return;
        Minecraft mc = Minecraft.getInstance();
        Font font = mc.font;
        float bgAlphaMul = alpha * (Services.config().bannerOpacity() / 100f);
        ChatBubbleTheme.Colors theme = Appearance.snapshot();
        int bg = theme.bannerBg();
        int cornerRadius = Services.config().bannerCornerRadius();
        int bannerW = b.bannerW;
        int bannerH = b.bannerH;
        int x = (screenW - bannerW) / 2 + Services.config().bannerOffsetX();
        int iy = (int) y;
        if (scale != 1f) {
            MatrixApi.push(g);
            MatrixApi.translate(g, x + bannerW / 2f, y + bannerH / 2f, 0);
            MatrixApi.scale(g, scale, scale, 1f);
            MatrixApi.translate(g, -(x + bannerW / 2f), -(y + bannerH / 2f), 0);
        }
        int shadowAlpha = (int) (UiTokens.SHADOW_ALPHA_PANEL * bgAlphaMul);
        int shadowColor = (shadowAlpha << 24);
        RoundRectRenderer.fill(g, x + SHADOW_OFF, iy + SHADOW_OFF,
            x + bannerW + SHADOW_OFF, iy + bannerH + SHADOW_OFF, cornerRadius, shadowColor);
        int bgAlpha = (int) ((bg >>> 24) * bgAlphaMul);
        RoundRectRenderer.fill(g, x, iy, x + bannerW, iy + bannerH, cornerRadius,
            (bgAlpha << 24) | (bg & 0x00FFFFFF));
        int textX = x + (b.hasAvatar ? TEXT_X : TEXT_X_PLAIN);
        List<FormattedCharSequence> drawLines = scale < 1f && b.msgLines.size() > 1
            ? b.msgLines.subList(0, 1) : b.msgLines;
        int nameColor, msgColor;
        if (b.hasAvatar) {
            int avatarY = iy + (bannerH - AVATAR_HAT) / 2;
            String senderName = b.senderName.getString();
            SkinResolver.drawAvatar(g, b.senderUUID, senderName, x + AVATAR_X, avatarY,
                AVATAR, AVATAR_HAT, alpha, SkinResolver.isOffline(b.senderUUID, senderName));
            int nameY = iy + 6;
            int nameAlpha = (int) ((theme.textPrimary() >>> 24) * alpha);
            nameColor = (nameAlpha << 24) | (theme.textPrimary() & 0x00FFFFFF);
            GuiTextApi.drawOrdered(g, font, b.nameSeq, textX, nameY, nameColor, false);
            int msgAlpha = (int) ((theme.textSecondary() >>> 24) * alpha);
            msgColor = (msgAlpha << 24) | (theme.textSecondary() & 0x00FFFFFF);
            int msgY = nameY + font.lineHeight + 2;
            for (int i = 0; i < drawLines.size(); i++)
                GuiTextApi.drawOrdered(g, font, drawLines.get(i), textX,
                    msgY + i * font.lineHeight, msgColor, false);
        } else {
            int nameAlpha = (int) ((theme.textPrimary() >>> 24) * alpha);
            nameColor = (nameAlpha << 24) | (theme.textPrimary() & 0x00FFFFFF);
            int msgAlpha = (int) ((theme.textSecondary() >>> 24) * alpha);
            msgColor = (msgAlpha << 24) | (theme.textSecondary() & 0x00FFFFFF);
            int lineH = font.lineHeight;
            int totalH = lineH * drawLines.size();
            int textY = iy + (bannerH - totalH) / 2;
            GuiTextApi.drawOrdered(g, font, b.nameSeq, textX, textY, nameColor, false);
            int contentX = textX + font.width(b.nameSeq);
            GuiTextApi.drawOrdered(g, font, drawLines.get(0), contentX, textY, msgColor, false);
            for (int i = 1; i < drawLines.size(); i++)
                GuiTextApi.drawOrdered(g, font, drawLines.get(i), textX,
                    textY + i * lineH, msgColor, false);
        }
        if (scale != 1f) MatrixApi.pop(g);
    }

    // 退出淡出曲线
    private static float exitFade(float raw) {
        return raw * (2f - raw);
    }

    // 按宽度截断富文本
    private static Component truncateStyled(Component src, int maxWidth,
                                            Font font, String suffix) {
        int budget = maxWidth - font.width(suffix);
        MutableComponent out = Component.empty();
        int[] used = {0};
        src.visit((style, text) -> {
            if (used[0] >= budget) return java.util.Optional.<Object>empty();
            int w = font.width(text);
            if (used[0] + w <= budget) {
                out.append(Component.literal(text).withStyle(style));
                used[0] += w;
            } else {
                String sub = font.plainSubstrByWidth(text, budget - used[0]);
                out.append(Component.literal(sub).withStyle(style));
                used[0] = budget;
            }
            return java.util.Optional.<Object>empty();
        }, Style.EMPTY);
        return out.append(Component.literal(suffix));
    }

    private static final class ActiveBanner {
        final PendingBanner data;
        final long bornMs;
        final long totalVisibleMs;
        long enterStartMs;
        long pushStartMs = -1;
        float fromY;
        float fromScale;

        // 构造活动横幅
        ActiveBanner(PendingBanner data, long bornMs, long totalVisibleMs, long enterStartMs) {
            this.data = data;
            this.bornMs = bornMs;
            this.totalVisibleMs = totalVisibleMs;
            this.enterStartMs = enterStartMs;
        }
    }

    private static final class ExitingBanner {
        final PendingBanner data;
        final long startMs;
        final float y;
        final float scale;

        // 构造退出横幅
        ExitingBanner(PendingBanner data, long startMs, float y, float scale) {
            this.data = data;
            this.startMs = startMs;
            this.y = y;
            this.scale = scale;
        }
    }

    private record PendingBanner(UUID senderUUID, Component senderName, Component content,
                                 int messageIndex, NotificationType type, boolean hasAvatar,
                                 FormattedCharSequence nameSeq, List<FormattedCharSequence> msgLines,
                                 int textW, int bannerW, int bannerH) {}
}
