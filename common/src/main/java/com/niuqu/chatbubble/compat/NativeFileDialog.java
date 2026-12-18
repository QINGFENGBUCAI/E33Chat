package com.niuqu.chatbubble.compat;

import com.niuqu.chatbubble.E33Log;
import net.minecraft.client.Minecraft;

import javax.swing.SwingUtilities;
import java.awt.FileDialog;
import java.awt.Frame;
import java.io.File;
import java.util.concurrent.atomic.AtomicReference;

// 原生文件选择封装
public final class NativeFileDialog {
    private static boolean open;

    private NativeFileDialog() {}

    // 选择图片文件
    public static void pickImage(java.util.function.Consumer<File> callback) {
        if (open) return;
        open = true;
        Minecraft mc = Minecraft.getInstance();
        Thread t = new Thread(() -> {
            AtomicReference<File> picked = new AtomicReference<>();
            try {
                SwingUtilities.invokeAndWait(() -> {
                    FileDialog fd = new FileDialog((Frame) null, "Select emote image", FileDialog.LOAD);
                    fd.setMultipleMode(false);
                    fd.setFilenameFilter((dir, name) -> {
                        String n = name.toLowerCase();
                        return n.endsWith(".png") || n.endsWith(".jpg") || n.endsWith(".jpeg")
                            || n.endsWith(".gif") || n.endsWith(".bmp") || n.endsWith(".webp");
                    });
                    fd.setVisible(true);
                    File[] files = fd.getFiles();
                    if (files != null && files.length > 0) picked.set(files[0]);
                    fd.dispose();
                });
            } catch (Exception e) {
                E33Log.warn("[e33chat] File dialog failed", e);
            } finally {
                open = false;
            }
            File result = picked.get();
            mc.execute(() -> callback.accept(result));
        }, "e33chat-file-dialog");
        t.setDaemon(true);
        t.start();
    }
}
