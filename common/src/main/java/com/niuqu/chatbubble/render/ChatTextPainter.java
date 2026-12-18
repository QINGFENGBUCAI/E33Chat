package com.niuqu.chatbubble.render;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;

import java.util.ArrayList;
import java.util.List;

// 聊天文本绘制器
public final class ChatTextPainter {
    private final Font font;
    private final List<TextSpan> textSpans;
    private final List<ClickableSpan> clickableSpans;

    public ChatTextPainter(Font font, List<TextSpan> textSpans, List<ClickableSpan> clickableSpans) {
        this.font = font;
        this.textSpans = textSpans;
        this.clickableSpans = clickableSpans;
    }

    // 绘制可点击文本带选区
    public void draw(Object g, FormattedCharSequence line, int x, int y, int color,
                     Style fallback, int messageIndex, int lineIndex,
                     int kind, float scale, int backgroundRgb,
                     ChatTextSelection selection) {
        draw(g, line, x, y, color, fallback, messageIndex, lineIndex,
            kind, scale, backgroundRgb, selection, true);
    }

    // 绘制可点击文本完整版
    public void draw(Object g, FormattedCharSequence line, int x, int y, int color,
                     Style fallback, int messageIndex, int lineIndex,
                     int kind, float scale, int backgroundRgb,
                     ChatTextSelection selection, boolean clickable) {
        final List<Style> styles = new ArrayList<>();
        StringBuilder textBuilder = new StringBuilder();
        line.accept((i, st, cp) -> {
            styles.add(st);
            textBuilder.appendCodePoint(cp);
            return true;
        });
        String text = textBuilder.toString();
        int[] range = null;
        int selBg = 0;
        int selFg = 0;
        if (messageIndex >= 0) {
            int w = font.width(line);
            selBg = ChatTextSelection.selectionBg();
            selFg = ChatTextSelection.selectionFg();
            textSpans.add(new TextSpan(messageIndex, lineIndex, kind,
                x, y, w, font.lineHeight, text, scale, line));
            if (selection != null) {
                range = selection.rangeFor(textSpans.get(textSpans.size() - 1));
                if (range != null) {
                    int hx = x + prefixWidth(line, range[0]);
                    int hw = Math.max(1, prefixWidth(line, range[1]) - prefixWidth(line, range[0]));
                    GuiApi.fill(g, hx, y, hx + hw, y + font.lineHeight, selBg);
                }
            }
        }
        if (!clickable) {
            if (range == null) {
                GuiTextApi.drawOrdered(g, font, line, x, y, color, false);
                return;
            }
            int[] idxPlain = {0};
            int[] plainRange = range;
            final int plainFg = selFg;
            FormattedCharSequence recolored = sink -> line.accept((i, st, cp) -> {
                int pos = idxPlain[0]++;
                Style out = pos >= plainRange[0] && pos < plainRange[1]
                    ? st.withColor(plainFg) : st;
                return sink.accept(i, out, cp);
            });
            GuiTextApi.drawOrdered(g, font, recolored, x, y, color, false);
            return;
        }
        final int beforeCount = clickableSpans.size();
        int runStart = -1;
        Style runStyle = null;
        List<int[]> clickableCharRanges = new ArrayList<>();
        for (int idx = 0; idx <= styles.size(); idx++) {
            Style st = idx < styles.size() ? styles.get(idx) : null;
            boolean runClickable = st != null && (st.getClickEvent() != null || st.getHoverEvent() != null);
            if (runStyle == null) {
                if (runClickable) { runStart = idx; runStyle = st; }
            } else if (!runClickable || !st.equals(runStyle)) {
                int x0 = prefixWidth(line, runStart);
                int x1 = prefixWidth(line, idx);
                clickableSpans.add(new ClickableSpan(x + x0, y, x1 - x0, font.lineHeight, runStyle));
                clickableCharRanges.add(new int[]{runStart, idx});
                runStart = runClickable ? idx : -1;
                runStyle = runClickable ? st : null;
            }
        }
        if (fallback != null && fallback.getClickEvent() != null) {
            if (clickableSpans.size() == beforeCount) {
                clickableSpans.add(new ClickableSpan(x, y, font.width(line), font.lineHeight,
                    fallback.applyFormat(ChatFormatting.UNDERLINE)));
                clickableCharRanges.add(new int[]{0, styles.size()});
            } else {
                for (int i = beforeCount; i < clickableSpans.size(); i++) {
                    ClickableSpan s = clickableSpans.get(i);
                    if (s.style.getClickEvent() == null) {
                        clickableSpans.set(i, new ClickableSpan(s.x, s.y, s.w, s.h,
                            s.style.withClickEvent(fallback.getClickEvent())));
                    }
                }
            }
        }
        int styleLen = styles.size();
        boolean[] hasClickEvent = new boolean[styleLen];
        for (int ri = 0; ri < clickableCharRanges.size(); ri++) {
            int spanIdx = beforeCount + ri;
            if (spanIdx < clickableSpans.size()
                && clickableSpans.get(spanIdx).style.getClickEvent() != null) {
                int[] r = clickableCharRanges.get(ri);
                for (int i = r[0]; i < r[1]; i++) hasClickEvent[i] = true;
            }
        }
        int[] idx = {0};
        int[] selectionRange = range;
        int selectionFg = selFg;
        FormattedCharSequence decorated = sink -> line.accept((i, st, cp) -> {
            int pos = Math.min(idx[0]++, styleLen);
            boolean underline = pos < styleLen ? hasClickEvent[pos] : st.getClickEvent() != null;
            Style out = underline && !st.isUnderlined() ? st.applyFormat(ChatFormatting.UNDERLINE) : st;
            if (selectionRange != null && pos >= selectionRange[0] && pos < selectionRange[1]) {
                out = out.withColor(selectionFg);
            }
            return sink.accept(i, out, cp);
        });
        GuiTextApi.drawOrdered(g, font, decorated, x, y, color, false);
    }

    // 计算前缀宽度
    private int prefixWidth(FormattedCharSequence line, int count) {
        if (count <= 0) return 0;
        return font.width((FormattedCharSequence) sink -> {
            int[] left = {count};
            line.accept((i, st, cp) -> left[0]-- > 0 && sink.accept(i, st, cp));
            return true;
        });
    }

    // 获取根点击样式
    public static Style rootClickStyle(Component c) {
        Style s = c.getStyle();
        return s != null && s.getClickEvent() != null ? s : null;
    }

    // 获取悬停样式
    public Style hoveredStyle(double mouseX, double mouseY) {
        for (ClickableSpan s : clickableSpans) {
            if (mouseX >= s.x && mouseX <= s.x + s.w
                && mouseY >= s.y && mouseY <= s.y + s.h)
                return s.style;
        }
        return null;
    }

    // 查找命中文本片段
    public TextSpan spanAt(double mouseX, double mouseY) {
        for (int i = textSpans.size() - 1; i >= 0; i--) {
            TextSpan s = textSpans.get(i);
            if (mouseX >= s.x() && mouseX <= s.x() + s.w()
                && mouseY >= s.y() && mouseY <= s.y() + s.h()) {
                return s;
            }
        }
        return null;
    }

    // 查找最近文本片段
    public TextSpan nearestSpan(double mouseX, double mouseY) {
        TextSpan best = null;
        double bestDist = Double.MAX_VALUE;
        for (TextSpan s : textSpans) {
            double cx = Math.max(s.x(), Math.min(mouseX, s.x() + s.w()));
            double cy = Math.max(s.y(), Math.min(mouseY, s.y() + s.h()));
            double dx = mouseX - cx;
            double dy = mouseY - cy;
            double dist = dx * dx + dy * dy;
            if (dist < bestDist) {
                bestDist = dist;
                best = s;
            }
        }
        return best;
    }

    // 计算字符位置
    public int charAt(TextSpan span, double mouseX) {
        String text = span.text();
        if (text.isEmpty()) return 0;
        double localX = (mouseX - span.x()) / span.scale();
        int lo = 0;
        int hi = text.codePointCount(0, text.length());
        Object visual = span.visualLine();
        while (lo < hi) {
            int mid = (lo + hi + 1) >>> 1;
            double w;
            if (visual instanceof FormattedCharSequence ot) {
                w = prefixWidth(ot, mid);
            } else {
                w = font.width(text.substring(0, text.offsetByCodePoints(0, mid)));
            }
            if (w <= localX) {
                lo = mid;
            } else {
                hi = mid - 1;
            }
        }
        return lo;
    }
}
