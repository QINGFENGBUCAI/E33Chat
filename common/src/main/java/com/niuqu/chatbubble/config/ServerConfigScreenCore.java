package com.niuqu.chatbubble.config;

import com.niuqu.chatbubble.chat.TemplateMatcher;
import com.niuqu.chatbubble.compat.GuiCompat;
import com.niuqu.chatbubble.compat.ScreenCore;
import com.niuqu.chatbubble.compat.ScreenHost;
import com.niuqu.chatbubble.render.Animation;
import com.niuqu.chatbubble.render.ChatBubbleTheme;
import com.niuqu.chatbubble.render.GuiApi;
import com.niuqu.chatbubble.render.GuiTextApi;
import com.niuqu.chatbubble.render.HudVisibility;
import com.niuqu.chatbubble.render.SmoothScrollPane;
import com.niuqu.chatbubble.service.ClientActions;
import com.niuqu.chatbubble.store.ChatMessageStore;
import com.niuqu.chatbubble.texture.ColoredTextureRenderer;
import com.niuqu.chatbubble.texture.UiElement;
import com.niuqu.chatbubble.texture.UiTextureManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;

// 服务端配置界面核心
public class ServerConfigScreenCore implements ScreenCore {
    private final ScreenHost host;
    private final Screen parent;
    private final Component title = Component.translatable("e33chat.server.title");

    private boolean hudHidden;

    private static final int ROW_H = 32;
    private static final int START_Y = 40;
    private static final int CAT_X = 24;
    private static final int CAT_W = 96;
    private static final int CAT_ROW_H = 22;
    private static final int INPUT_W = 170;

    private static final int TEMPLATE_INPUT_W = 170;

    private static final int BUTTON_W = 90;
    private static final int SCROLLBAR_W = 6;

    private static final String[] CHAT_PRESETS = {
        "{display_name}{sep}{content}",
        "<{display_name}> {content}",
        "[{display_name}]: {content}",
        "{prefix}{display_name}{sep}{content}",
        "&7[{group}]&r {display_name}&7:&r {content}",
        "[Guest] {display_name} > {content}",
        "{display_name} >> {content}",
        "-{display_name}- {content}",
        "【{display_name}】{content}",
        "[{prefix}] <{external}> {content}",
        "<{external}> {content}",
    };
    private static final String[] WHISPER_PRESETS = {
        "{sender}悄悄地对你说{sep}{content}",
        "{sender} whispered to you{sep}{content}",
        "[/msg from {sender}] {content}",
        "{sender} -> {target}{sep}{content}",
        "[私聊] {sender}{sep}{content}",
        "{sender}私聊 {target}{sep}{content}",
    };

    private static final String[] CAT_KEYS = {
        "e33chat.server.cat.general",
        "e33chat.server.cat.chat",
        "e33chat.server.cat.whisper",
        "e33chat.server.cat.debug",
        "e33chat.server.cat.tutorial",
    };

    private final boolean initUseTpa, initHistory, initDebug, initMedia, initAutoClean, initEasyBot, initGroups;
    private boolean useTpaV, historyV, debugV, mediaV, autoCleanV, easyBotV, groupsV;
    private final List<String> initChat, initWhisper;
    private final List<String> chatV = new ArrayList<>();
    private final List<String> whisperV = new ArrayList<>();
    private boolean genVisible;
    private String genText = "";
    private String error;

    private String genError;
    private Row genInputRow;
    private String previewChatResult = "", previewWhisperResult = "";

    private final java.util.Map<EditBox, String> boxErrors = new java.util.LinkedHashMap<>();

    private String pendingPreviewText;

    private int selectedCat;
    private final SmoothScrollPane rightPane = new SmoothScrollPane();
    private final SmoothScrollPane treePane = new SmoothScrollPane();

    // 界面行定义
    private record Row(Component label, List<GuiEventListener> widgets,
                       String extraText, int height, String tooltipKey, boolean title) {}
    private final List<Row> rows = new ArrayList<>();
    private Button doneBtn, exitBtn, saveBtn;

    // 构造服务端配置界面
    public ServerConfigScreenCore(ScreenHost host, Screen parent, boolean useTpa, boolean history, boolean debug,
                                  boolean mediaEnabled, boolean mediaAutoClean, boolean easyBotCompat,
                                  boolean groupsEnabled,
                                  List<String> chat, List<String> whisper) {
        this.host = host;
        this.parent = parent;
        initUseTpa = useTpa;
        initHistory = history;
        initDebug = debug;
        initMedia = mediaEnabled;
        initAutoClean = mediaAutoClean;
        initEasyBot = easyBotCompat;
        initGroups = groupsEnabled;
        initChat = new ArrayList<>(chat);
        initWhisper = new ArrayList<>(whisper);
        useTpaV = useTpa;
        historyV = history;
        debugV = debug;
        mediaV = mediaEnabled;
        autoCleanV = mediaAutoClean;
        easyBotV = easyBotCompat;
        groupsV = groupsEnabled;
        chatV.addAll(chat);
        whisperV.addAll(whisper);
    }

    // 获取主题配色
    private ChatBubbleTheme.Colors c() { return ChatBubbleTheme.DARK.colors(); }

    // 字体
    private Font font() { return host.font(); }
    // 界面宽度
    private int width() { return host.screen().width; }
    // 界面高度
    private int height() { return host.screen().height; }

    // 分隔线X坐标
    private int dividerX() { return CAT_X + CAT_W + 12; }
    // 选项标签X坐标
    private int optLabelX() { return dividerX() + 14; }
    // 预览区X坐标
    private int previewX() { return width() - 26; }
    // 输入框X坐标
    private int inputX() { return previewX() - 8 - INPUT_W; }
    // 选项区域宽度
    private int optAreaW() { return previewX() - optLabelX() - 4; }

    // 右侧区域宽度
    private int rightAreaW() { return previewX() - 8 - optLabelX(); }

    // 右按钮X坐标
    private int btnRight() { return previewX() - 8 - BUTTON_W; }
    // 左按钮X坐标
    private int btnLeft() { return btnRight() - 4 - BUTTON_W; }
    // 滚动区域顶部
    private int viewTop() { return START_Y; }
    // 滚动区域底部
    private int viewBottom() { return height() - 40; }

    // 行列表总高度
    private int totalRowsH() {
        int total = 0;
        for (Row r : rows) total += r.height();
        return total;
    }

    // 最大滚动距离
    private int calcMaxScroll() {
        return Math.max(0, viewTop() + totalRowsH() - viewBottom());
    }

    // 树形最大滚动距离
    private int calcTreeMaxScroll() {
        return Math.max(0, START_Y + CAT_ROW_H * CAT_KEYS.length - viewBottom());
    }

    // 注册控件
    private <T extends AbstractWidget> T reg(T w) {
        return GuiCompat.addDrawableChild(host.screen(), w);
    }

    // 创建行
    private Row row(Component label, List<GuiEventListener> widgets, String extraText, String tooltipKey) {
        for (GuiEventListener w : widgets) {
            if (w instanceof AbstractWidget cw) GuiCompat.addDrawableChild(host.screen(), cw);
        }
        return new Row(label, widgets, extraText, ROW_H, tooltipKey, false);
    }

    // 创建文本行
    private Row textRow(Component label, int height) {
        return new Row(label, List.of(), null, height, null, false);
    }

    // 创建标题行
    private Row titleRow(Component label) {
        return new Row(label, List.of(), null, ROW_H, null, true);
    }

    // 构建配置行
    private void buildRows() {
        rows.clear();
        switch (selectedCat) {
            case 0 -> {
                rows.add(row(Component.translatable("e33chat.server.use_tpa"),
                    List.of(mkToggle(() -> useTpaV, nv -> useTpaV = nv)), null, "e33chat.server.use_tpa"));
                rows.add(row(Component.translatable("e33chat.server.history"),
                    List.of(mkToggle(() -> historyV, nv -> historyV = nv)), null, "e33chat.server.history"));
                rows.add(row(Component.translatable("e33chat.server.media_enabled"),
                    List.of(mkToggle(() -> mediaV, nv -> mediaV = nv)), null, "e33chat.server.media_enabled"));
                rows.add(row(Component.translatable("e33chat.server.media_auto_clean"),
                    List.of(mkToggle(() -> autoCleanV, nv -> autoCleanV = nv)), null, "e33chat.server.media_auto_clean"));
                rows.add(row(Component.translatable("e33chat.server.easybot_compat"),
                    List.of(mkToggle(() -> easyBotV, nv -> easyBotV = nv)), null, "e33chat.server.easybot_compat"));
                rows.add(row(Component.translatable("e33chat.server.groups_enabled"),
                    List.of(mkToggle(() -> groupsV, nv -> groupsV = nv)), null, "e33chat.server.groups_enabled"));
            }
            case 1 -> buildTemplateRows(chatV, true);
            case 2 -> buildTemplateRows(whisperV, false);
            case 3 -> rows.add(row(Component.translatable("e33chat.server.template_debug"),
                List.of(mkToggle(() -> debugV, nv -> debugV = nv)), null, "e33chat.server.template_debug"));
            case 4 -> buildTutorialRows();
            default -> {
            }
        }
    }

    // 构建模板行
    private void buildTemplateRows(List<String> list, boolean chat) {
        for (int i = 0; i < list.size(); i++) {
            int idx = i;
            Component label = Component.translatable("e33chat.server.template_n", i + 1);
            EditBox box = mkBox(previewX() - 8 - TEMPLATE_INPUT_W - 24, TEMPLATE_INPUT_W);
            box.setValue(list.get(idx));
            box.setResponder(s -> {
                if (idx < list.size()) list.set(idx, s);
                var r = TemplateMatcher.compile(s);
                if (r.template() == null) boxErrors.put(box, r.error());
                else boxErrors.remove(box);
            });
            Button rm = GuiCompat.button(Component.literal("✕"), b -> { list.remove(idx); rebuild(); },
                previewX() - 8 - 20, 0, 20, 20);
            rows.add(new Row(label, List.of(reg(rm), reg(box)), null, ROW_H,
                "e33chat.server.template_n", false));
        }
        Button add = GuiCompat.button(Component.translatable("e33chat.server.add"),
            b -> { list.add(""); rebuild(); }, btnLeft(), 0, BUTTON_W, 20);
        if (chat) {
            Button genOpen = GuiCompat.button(Component.translatable("e33chat.server.gen_open"),
                b -> { genVisible = true; rebuild(); }, btnRight(), 0, BUTTON_W, 20);
            rows.add(row(Component.translatable("e33chat.server.actions"), List.of(add, genOpen), null, "e33chat.server.actions"));
            if (genVisible) {
                EditBox genBox = mkBox(inputX(), INPUT_W);
                genBox.setValue(genText);
                genBox.setResponder(s -> { genText = s; genError = null; });
                rows.add(genInputRow = row(Component.translatable("e33chat.server.gen"), List.of(genBox), null, "e33chat.server.gen"));
                Button genOk = GuiCompat.button(Component.translatable("e33chat.server.gen_confirm"),
                    b -> generateFromMessage(), btnLeft(), 0, BUTTON_W, 20);
                Button genCancel = GuiCompat.button(Component.translatable("e33chat.server.gen_cancel"),
                    b -> { genVisible = false; genError = null; rebuild(); }, btnRight(), 0, BUTTON_W, 20);
                rows.add(row(Component.translatable("e33chat.server.gen"), List.of(genOk, genCancel), null, null));
            }
        } else {
            rows.add(row(Component.translatable("e33chat.server.actions"), List.of(add), null, "e33chat.server.actions"));
        }
        String[] presets = chat ? CHAT_PRESETS : WHISPER_PRESETS;
        rows.add(titleRow(Component.translatable("e33chat.server.preset_section")));
        for (String p : presets) {
            Button pb = GuiCompat.button(Component.literal("+"),
                b -> { if (!list.contains(p)) { list.add(p); rebuild(); } },
                inputX() + INPUT_W - 20, 0, 20, 20);
            Component label = Component.literal(truncate(p, inputX() - optLabelX() - 8));
            rows.add(new Row(label, List.of(reg(pb)), null, ROW_H, null, false));
        }
        EditBox preview = mkBox(inputX(), INPUT_W);
        preview.setResponder(s -> {
            if (chat) previewChatResult = runPreview(s, chatV, false);
            else previewWhisperResult = runPreview(s, whisperV, true);
        });
        if (pendingPreviewText != null) {
            preview.setValue(pendingPreviewText);
            pendingPreviewText = null;
        }
        rows.add(row(Component.translatable("e33chat.server.preview"), List.of(preview),
            chat ? previewChatResult : previewWhisperResult, "e33chat.server.preview"));
    }

    // 构建教程行
    private void buildTutorialRows() {
        for (String key : List.of("quick", "concept", "fields", "faq", "why")) {
            rows.add(titleRow(Component.translatable("e33chat.tutorial." + key + ".title")));
            for (String para : Component.translatable("e33chat.tutorial." + key).getString().split("\n")) {
                if (para.isBlank()) {
                    rows.add(textRow(Component.literal(""), 6));
                    continue;
                }
                for (String line : wrapText(para)) {
                    rows.add(textRow(Component.literal(line), 14));
                }
            }
            rows.add(textRow(Component.literal(""), 10));
        }
    }

    // 按宽度换行
    private List<String> wrapText(String raw) {
        List<String> out = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        int maxW = optAreaW();
        int lastSpace = -1;
        for (int i = 0; i < raw.length(); i++) {
            char ch = raw.charAt(i);
            if (ch == ' ') lastSpace = cur.length();
            cur.append(ch);
            if (font().width(cur.toString()) > maxW) {
                int cut = lastSpace > 0 ? lastSpace : cur.length() - 1;
                if (cut <= 0) cut = cur.length() - 1;
                String line = cur.substring(0, cut).trim();
                if (!line.isEmpty()) out.add(line);
                cur.delete(0, cut);
                lastSpace = -1;
            }
        }
        if (cur.length() > 0) {
            String line = cur.toString().trim();
            if (!line.isEmpty()) out.add(line);
        }
        return out;
    }

    // 截断过长文本
    private String truncate(String s, int maxWidth) {
        if (font().width(s) <= maxWidth) return s;
        String cut = font().plainSubstrByWidth(s, maxWidth - 6);
        return cut + "…";
    }

    // 从消息生成模板
    private void generateFromMessage() {
        String inferred = TemplateMatcher.inferFromMessage(genText, knownNames()).orElse(null);
        if (inferred == null) {
            genError = Component.translatable("e33chat.server.gen_failed").getString()
                + "  " + Component.translatable("e33chat.server.gen_howto").getString();
            return;
        }
        chatV.add(inferred);
        genVisible = false;
        genError = null;
        pendingPreviewText = genText;
        genText = "";
        rebuild();
    }

    // 收集已知玩家名
    private List<String> knownNames() {
        LinkedHashSet<String> names = new LinkedHashSet<>();
        var player = Minecraft.getInstance().player;
        if (player != null && player.connection != null) {
            for (var info : player.connection.getOnlinePlayers()) {
                names.add(GuiCompat.profileName(info.getProfile()));
            }
        }
        names.addAll(ChatMessageStore.knownNameVariants());
        return new ArrayList<>(names);
    }

    // 运行模板预览
    private String runPreview(String text, List<String> raws, boolean whisper) {
        if (text == null || text.isBlank()) return "";
        List<TemplateMatcher.CompiledTemplate> tpls = new ArrayList<>();
        for (String raw : raws) {
            var r = TemplateMatcher.compile(raw);
            if (r.template() != null) tpls.add(r.template());
        }
        var m = TemplateMatcher.match(text, whisper ? List.<TemplateMatcher.CompiledTemplate>of() : tpls,
            whisper ? tpls : List.<TemplateMatcher.CompiledTemplate>of(),
            ChatMessageStore::isKnownPlayerName);
        if (m.isEmpty()) return Component.translatable("e33chat.server.preview_miss").getString();
        var t = m.orElseThrow();
        String name = whisper && t.sender() != null ? t.sender() : t.displayName();
        return Component.translatable("e33chat.server.preview_hit", name, t.content()).getString();
    }

    // 创建开关按钮
    private Button mkToggle(java.util.function.BooleanSupplier current,
                            java.util.function.Consumer<Boolean> apply) {
        return GuiCompat.button(current.getAsBoolean() ? CommonComponents.OPTION_ON : CommonComponents.OPTION_OFF,
            b -> {
                boolean nv = !current.getAsBoolean();
                apply.accept(nv);
                b.setMessage(nv ? CommonComponents.OPTION_ON : CommonComponents.OPTION_OFF);
            }, btnRight(), 0, BUTTON_W, 20);
    }

    // 创建输入框
    private EditBox mkBox(int x, int w) {
        EditBox box = new EditBox(font(), x, 0, w, 20, Component.literal(""));
        box.setMaxLength(200);
        return box;
    }

    // 是否存在改动
    private boolean changed() {
        return useTpaV != initUseTpa || historyV != initHistory || debugV != initDebug
            || mediaV != initMedia || autoCleanV != initAutoClean || easyBotV != initEasyBot
            || groupsV != initGroups
            || !Objects.equals(chatV, initChat) || !Objects.equals(whisperV, initWhisper);
    }

    // 保存并发送配置
    private void save() {
        String err = validate("chat", chatV);
        if (err == null) err = validate("whisper", whisperV);
        if (err != null) {
            error = err;
            return;
        }
        ClientActions.saveServerConfig(useTpaV, historyV, debugV, mediaV, autoCleanV, easyBotV, groupsV,
            new ArrayList<>(chatV), new ArrayList<>(whisperV));
        doClose();
    }

    // 校验模板列表
    private static String validate(String kind, List<String> templates) {
        for (int i = 0; i < templates.size(); i++) {
            TemplateMatcher.CompileResult result = TemplateMatcher.compile(templates.get(i));
            if (result.template() == null) {
                return Component.translatable("e33chat.server.invalid",
                    Component.translatable("e33chat.server." + kind), i + 1, result.error()).getString();
            }
        }
        return null;
    }

    // 关闭界面
    private void doClose() {
        host.openScreen(parent);
    }

    // 界面移除处理
    public void removed() {
        if (hudHidden) {
            HudVisibility.pop();
            hudHidden = false;
        }
    }

    // 关闭界面（确认对话框降级为直接关闭）
    public void onClose() {
        doClose();
    }

    // 统计改动数量
    private int changeCount() {
        int n = 0;
        if (useTpaV != initUseTpa) n++;
        if (historyV != initHistory) n++;
        if (debugV != initDebug) n++;
        if (mediaV != initMedia) n++;
        if (autoCleanV != initAutoClean) n++;
        if (easyBotV != initEasyBot) n++;
        if (groupsV != initGroups) n++;
        if (!Objects.equals(chatV, initChat)) n++;
        if (!Objects.equals(whisperV, initWhisper)) n++;
        return n;
    }

    // 初始化界面
    public void init() {
        if (!hudHidden) {
            HudVisibility.push();
            hudHidden = true;
        }
        buildRows();
        rightPane.setOffset(Animation.clamp(rightPane.offset(), 0, calcMaxScroll()));
        treePane.setOffset(Animation.clamp(treePane.offset(), 0, calcTreeMaxScroll()));
        doneBtn = GuiCompat.addDrawableChild(host.screen(), GuiCompat.button(CommonComponents.GUI_DONE,
            b -> doClose(), width() / 2 - 100, height() - 32, 200, 20));
        exitBtn = GuiCompat.addDrawableChild(host.screen(), GuiCompat.button(
            Component.translatable("e33chat.config.exit"), b -> doClose(),
            width() / 2 - 104, height() - 32, 100, 20));
        saveBtn = GuiCompat.addDrawableChild(host.screen(), GuiCompat.button(
            Component.translatable("e33chat.server.save"), b -> save(),
            width() / 2 + 4, height() - 32, 100, 20));
        relayoutWidgets();
    }

    // 重建界面
    private void rebuild() {
        rightPane.setOffset(0);
        host.screen().setFocused(null);
        GuiCompat.clearChildren(host.screen());
        boxErrors.clear();
        init();
    }

    // 切换分类
    private void switchCategory(int idx) {
        if (idx == selectedCat) return;
        selectedCat = idx;
        rebuild();
    }

    // 重新布局控件
    private void relayoutWidgets() {
        int y = viewTop() - rightPane.offset();
        for (Row row : rows) {
            for (GuiEventListener w : row.widgets()) {
                if (w instanceof AbstractWidget cw) {
                    cw.setY(y);
                    GuiCompat.setVisible(cw, y >= viewTop() && y + row.height() <= viewBottom());
                }
            }
            y += row.height();
        }
    }

    // 计算滚动条滑块高
    private static int sbThumbH(int trackH, int totalH) {
        return Math.max(8, (int) ((long) trackH * trackH / totalH));
    }
    // 计算滑块纵向位置
    private static int sbThumbY(int top, int trackH, int th, int offset, int maxScroll) {
        if (maxScroll <= 0 || trackH <= th) return top;
        return top + (int) ((long) (trackH - th) * offset / maxScroll);
    }
    // 判断是否悬停滑块
    private static boolean sbHovering(int mx, int my, int tx, int ty, int th) {
        return mx >= tx && mx < tx + SCROLLBAR_W && my >= ty && my < ty + th;
    }

    // 右侧滚动条X坐标
    private int rTrackX() { return width() - SCROLLBAR_W; }
    // 右侧滚动条轨道高
    private int rTrackH() { return viewBottom() - viewTop(); }
    // 右侧滚动内容总高
    private int rTotalH() { return calcMaxScroll() + rTrackH(); }
    // 树形滚动条X坐标
    private int tTrackX() { return dividerX() - SCROLLBAR_W - 2; }
    // 树形滚动条轨道高
    private int tTrackH() { return viewBottom() - START_Y; }
    // 树形滚动内容总高
    private int tTotalH() { return calcTreeMaxScroll() + tTrackH(); }

    // 触发右侧滚动动画
    private void startR(float target, int dur) {
        rightPane.animateTo(target, calcMaxScroll(), dur);
    }

    // 触发树形滚动动画
    private void startT(float target, int dur) {
        treePane.animateTo(target, calcTreeMaxScroll(), dur);
    }

    // 推进滚动动画
    private void tickAnims() {
        rightPane.tick(calcMaxScroll());
        treePane.tick(calcTreeMaxScroll());
        relayoutWidgets();
    }

    // 绘制滚动条
    private void drawBar(Object g, int trackX, int top, int bot,
                         int totalH, int offset, int maxScroll,
                         double mx, double my, boolean dragging) {
        if (maxScroll <= 0) return;
        int trackH = bot - top;
        int th = sbThumbH(trackH, totalH);
        int ty = sbThumbY(top, trackH, th, offset, maxScroll);
        ColoredTextureRenderer.drawWithAlpha(g,
            UiTextureManager.id(UiElement.SCROLLBAR_TRACK, ChatBubbleTheme.DARK),
            trackX, top, SCROLLBAR_W, bot - top, 0x40 / 255f);
        int base = dragging ? 0xCC
            : sbHovering((int) mx, (int) my, trackX, ty, th) ? 0xAA : 0x88;
        ColoredTextureRenderer.drawWithAlpha(g,
            UiTextureManager.id(UiElement.SCROLLBAR_THUMB, ChatBubbleTheme.DARK),
            trackX, ty, SCROLLBAR_W, th, base / 255f);
    }

    // 处理鼠标点击
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int rMax = calcMaxScroll();
        if (rMax > 0 && mouseX >= rTrackX() && mouseX < rTrackX() + SCROLLBAR_W
                && mouseY >= viewTop() && mouseY < viewBottom()) {
            int th = sbThumbH(rTrackH(), rTotalH());
            int ty = sbThumbY(viewTop(), rTrackH(), th, rightPane.offset(), rMax);
            if (mouseY < ty) startR(rightPane.offset() - rTrackH(), 120);
            else if (mouseY > ty + th) startR(rightPane.offset() + rTrackH(), 120);
            else rightPane.dragStart((int) mouseY, rightPane.offset());
            return true;
        }
        int tMax = calcTreeMaxScroll();
        if (tMax > 0 && mouseX >= tTrackX() && mouseX < tTrackX() + SCROLLBAR_W
                && mouseY >= START_Y && mouseY < viewBottom()) {
            int th = sbThumbH(tTrackH(), tTotalH());
            int ty = sbThumbY(START_Y, tTrackH(), th, treePane.offset(), tMax);
            if (mouseY < ty) startT(treePane.offset() - tTrackH(), 120);
            else if (mouseY > ty + th) startT(treePane.offset() + tTrackH(), 120);
            else treePane.dragStart((int) mouseY, treePane.offset());
            return true;
        }
        if (button == 0) {
            int ly = START_Y - treePane.offset();
            for (int i = 0; i < CAT_KEYS.length; i++) {
                if (mouseY >= ly && mouseY < ly + CAT_ROW_H && mouseX >= CAT_X && mouseX <= CAT_X + CAT_W) {
                    switchCategory(i);
                    return true;
                }
                ly += CAT_ROW_H;
            }
        }
        return false;
    }

    // 处理滚轮滚动
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (mouseX < dividerX()) {
            if (calcTreeMaxScroll() <= 0) return false;
            treePane.wheel(scrollY, calcTreeMaxScroll(), 120);
            return true;
        }
        if (calcMaxScroll() <= 0) return false;
        rightPane.wheel(scrollY, calcMaxScroll(), 120);
        return true;
    }

    // 处理鼠标拖拽
    public boolean mouseDragged(double mouseX, double mouseY, int button, double deltaX, double deltaY) {
        if (rightPane.dragging()) {
            rightPane.dragTo((int) mouseY, rTrackH(), rTotalH(), calcMaxScroll(), 80);
            return true;
        }
        if (treePane.dragging()) {
            treePane.dragTo((int) mouseY, tTrackH(), tTotalH(), calcTreeMaxScroll(), 80);
            return true;
        }
        return false;
    }

    // 处理鼠标释放
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        rightPane.dragEnd();
        treePane.dragEnd();
        return false;
    }

    // 处理返回键
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == 256) {
            onClose();
            return true;
        }
        return false;
    }

    // 渲染界面
    public void render(Object g, int mouseX, int mouseY, float partialTick) {
        GuiApi.blit(g, UiTextureManager.id(UiElement.CONFIG_BG, ChatBubbleTheme.DARK),
            0, 0, width(), height(), 0f, 0f, 16, 16, 16, 16, 0xFFFFFFFF);
        tickAnims();
        GuiTextApi.drawText(g, title, width() / 2 - font().width(title) / 2, 14, c().configTitle(), false);
        String tooltipKey = null;
        GuiTextApi.scissorOn(g, CAT_X, START_Y, dividerX(), viewBottom());
        int ly = START_Y - treePane.offset();
        for (int i = 0; i < CAT_KEYS.length; i++) {
            boolean sel = i == selectedCat;
            boolean hover = mouseX >= CAT_X && mouseX <= CAT_X + CAT_W && mouseY >= ly && mouseY < ly + CAT_ROW_H;
            if (sel || hover)
                ColoredTextureRenderer.drawWithAlpha(g, UiTextureManager.id(UiElement.HOVER_BG, ChatBubbleTheme.DARK),
                    CAT_X, ly, CAT_W, CAT_ROW_H, 1f);
            if (sel)
                GuiApi.fill(g, CAT_X, ly, CAT_X + 2, ly + CAT_ROW_H, c().configTitle());
            GuiTextApi.drawText(g, Component.translatable(CAT_KEYS[i]), CAT_X + 18, ly + (CAT_ROW_H - 8) / 2,
                sel ? c().configTitle() : c().configLabel(), false);
            ly += CAT_ROW_H;
        }
        GuiTextApi.scissorOff(g);
        drawBar(g, tTrackX(), START_Y, viewBottom(), tTotalH(), treePane.offset(), calcTreeMaxScroll(),
            mouseX, mouseY, treePane.dragging());
        ColoredTextureRenderer.drawWithAlpha(g, UiTextureManager.id(UiElement.DIVIDER, ChatBubbleTheme.DARK),
            dividerX(), START_Y - 6, 1, viewBottom() - (START_Y - 6), 1f);
        GuiTextApi.scissorOn(g, optLabelX() - 4, viewTop(), width(), viewBottom());
        int y = viewTop() - rightPane.offset();
        for (Row row : rows) {
            if (row.title()) {
                Component label = row.label();
                GuiTextApi.drawText(g, label, optLabelX(), y + 11, c().configLabel(), false);
                int lineX = optLabelX() + font().width(label) + 8;
                int lineEnd = optLabelX() + optAreaW() + 4;
                if (lineX < lineEnd)
                    ColoredTextureRenderer.drawWithAlpha(g, UiTextureManager.id(UiElement.DIVIDER, ChatBubbleTheme.DARK),
                        lineX, y + 15, lineEnd - lineX, 1, 1f);
                y += row.height();
                continue;
            }
            if (!row.label().getString().isEmpty()) {
                int labelY = row.height() == ROW_H ? y + 6 : y + 2;
                GuiTextApi.drawText(g, row.label(), optLabelX(), labelY, c().configLabel(), false);
                if (row.tooltipKey() != null && y >= viewTop() && y + 20 <= viewBottom()
                    && mouseX >= optLabelX() - 4 && mouseX <= inputX() - 10 && mouseY >= y && mouseY <= y + 20)
                    tooltipKey = row.tooltipKey();
            }
            if (row.extraText() != null && !row.extraText().isEmpty()) {
                GuiTextApi.drawText(g, Component.literal(truncate(row.extraText(), rightAreaW())),
                    optLabelX(), y + 21, c().textSecondary(), false);
            }
            for (GuiEventListener w : row.widgets()) {
                if (w instanceof EditBox eb && boxErrors.containsKey(eb)) {
                    GuiTextApi.drawText(g, Component.literal(truncate(boxErrors.get(eb), rightAreaW())),
                        optLabelX(), y + 22, 0xFFFF4444, false);
                    break;
                }
            }
            if (genError != null && row == genInputRow) {
                GuiTextApi.drawText(g, Component.literal(truncate(genError, rightAreaW())),
                    optLabelX(), y + 22, 0xFFFF4444, false);
            }
            y += row.height();
        }
        GuiTextApi.scissorOff(g);
        drawBar(g, rTrackX(), viewTop(), viewBottom(), rTotalH(), rightPane.offset(), calcMaxScroll(),
            mouseX, mouseY, rightPane.dragging());
        int changed = changeCount();
        GuiCompat.setVisible(doneBtn, changed == 0);
        GuiCompat.setVisible(exitBtn, changed > 0);
        GuiCompat.setVisible(saveBtn, changed > 0);
        host.renderChildren(g, mouseX, mouseY, partialTick);
        if (changed > 0)
            GuiTextApi.drawText(g, Component.translatable("e33chat.config.changed", changed),
                width() / 2 + 112, height() - 26, c().configLabel(), false);
        if (error != null) {
            GuiTextApi.drawText(g, Component.literal(truncate(error, rightAreaW())),
                optLabelX(), viewBottom() - 12, 0xFFFF4444, false);
        }
        if (tooltipKey != null)
            GuiTextApi.tooltip(g, Component.translatable(tooltipKey + ".desc"), mouseX, mouseY);
    }

    // 关闭时是否暂停
    public boolean shouldPause() { return true; }
}
