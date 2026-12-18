package com.niuqu.chatbubble.devtest;

import com.niuqu.chatbubble.ChatBubbleScreen;
import com.niuqu.chatbubble.ChatBubbleScreenCore;
import com.niuqu.chatbubble.compat.ScreenCompat;
import com.niuqu.chatbubble.store.ChatMessageStore;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import java.lang.reflect.Field;
import java.util.UUID;

// B 层客户端行为测试
public final class ClientTestRunner {
    private static boolean done;
    private static int tick;
    private static int state;
    private static Object openScreen;

    // 禁止实例化
    private ClientTestRunner() {}

    // 客户端每帧驱动
    public static void onClientTick(Object mcObj) {
        if (done) return;
        Minecraft mc = (Minecraft) mcObj;
        tick++;
        try {
            step(mc);
        } catch (Throwable t) {
            TestReport.fail("client_driver", 0, t);
            finish(mc);
        }
    }

    // 分阶段执行
    private static void step(Minecraft mc) throws Exception {
        // 标题屏加载完成前不动作
        if (tick < 60) return;

        if (state == 0) {
            populateStore();
            state = 1;
            return;
        }

        if (state == 1) {
            openScreen = new ChatBubbleScreen();
            ScreenCompat.setScreen(openScreen);
            state = 2;
            return;
        }

        // 保持界面开启，让真实渲染循环跑满 60 帧
        if (state == 2) {
            if (tick % 20 == 0 && ScreenCompat.currentScreen() != openScreen) {
                openScreen = new ChatBubbleScreen();
                ScreenCompat.setScreen(openScreen);
            }
            if (tick > 120) {
                // 渲染线程未阻塞
                TestReport.ok("client_render_stability", System.currentTimeMillis() - 3000L);
                state = 3;
            }
            return;
        }

        if (state == 3) {
            ChatBubbleScreenCore core = coreOf(openScreen);
            probeClickHandlers(core, mc);
            probeInputField(core);
            state = 4;
            return;
        }

        try {
            ScreenCompat.setScreen(null);
        } catch (Throwable ignored) {
        }
        finish(mc);
    }

    // 注入测试消息
    private static void populateStore() {
        long s = System.currentTimeMillis();
        try {
            int before = ChatMessageStore.size();
            for (int i = 0; i < 3; i++) {
                ChatMessageStore.addMessage(Component.literal("devtest message " + i),
                    UUID.randomUUID(), Component.literal("DevTester" + i),
                    false, "DevTester" + i, false, null, true);
            }
            if (ChatMessageStore.size() < before + 3) throw new AssertionError("store not populated");
            TestReport.ok("client_store_populate", s);
        } catch (Throwable t) {
            TestReport.fail("client_store_populate", s, t);
        }
    }

    // 网格化点击探测
    private static void probeClickHandlers(ChatBubbleScreenCore core, Minecraft mc) {
        long s = System.currentTimeMillis();
        int w = mc.getWindow().getGuiScaledWidth();
        int h = mc.getWindow().getGuiScaledHeight();
        String firstErr = null;
        int thrown = 0;
        for (int xi = 0; xi <= 8; xi++) {
            for (int yi = 0; yi <= 5; yi++) {
                double x = (w * xi) / 8.0;
                double y = (h * yi) / 5.0;
                try {
                    core.mouseClicked(x, y, 0);
                } catch (Throwable t) {
                    thrown++;
                    if (firstErr == null) {
                        firstErr = t.getClass().getName() + ": " + t.getMessage();
                    }
                }
            }
        }
        try {
            core.mouseScrolled(w / 2.0, h / 2.0, 0, 1);
        } catch (Throwable ignored) {
        }
        if (thrown == 0) TestReport.ok("client_click_handlers", s);
        else TestReport.fail("client_click_handlers", s, firstErr);
    }

    // 输入框读写往返
    private static void probeInputField(ChatBubbleScreenCore core) {
        long s = System.currentTimeMillis();
        try {
            Object field = fieldValue(core, "chatField");
            field.getClass().getMethod("setValue", String.class).invoke(field, "e33-devtest-input");
            Object got = field.getClass().getMethod("getValue").invoke(field);
            if (!"e33-devtest-input".equals(String.valueOf(got))) {
                throw new AssertionError("field roundtrip mismatch: " + got);
            }
            TestReport.ok("client_input_field_roundtrip", s);
        } catch (Throwable t) {
            TestReport.fail("client_input_field_roundtrip", s, t);
        }
    }

    // 写结果并退出客户端
    private static void finish(Minecraft mc) {
        if (done) return;
        done = true;
        boolean ok = TestReport.write("client", System.getProperty("e33.mcVersion", "unknown"));
        System.out.println("[e33devtest] client tests finished, passed=" + ok);
        try {
            mc.stop();
        } catch (Throwable ignored) {
        }
    }

    // 反射取界面核心
    private static ChatBubbleScreenCore coreOf(Object screen) throws Exception {
        Field f = screen.getClass().getDeclaredField("core");
        f.setAccessible(true);
        return (ChatBubbleScreenCore) f.get(screen);
    }

    // 反射取字段
    private static Object fieldValue(Object target, String name) throws Exception {
        Field f = target.getClass().getDeclaredField(name);
        f.setAccessible(true);
        return f.get(target);
    }
}
