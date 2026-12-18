package com.niuqu.chatbubble.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.platform.NativeImage;
import com.niuqu.chatbubble.render.HeadTextureHelper;
import net.minecraft.client.renderer.texture.SkinTextureDownloader;
import net.minecraft.core.ClientAsset;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

import java.util.function.Supplier;

// 皮肤纹理下载器挂钩
@Mixin(SkinTextureDownloader.class)
public abstract class SkinTextureDownloaderMixin {
    // 注册混合头像纹理
    @ModifyArg(
        method = "registerTextureInManager",
        at = @At(
            value = "INVOKE",
            target = "Ljava/util/concurrent/CompletableFuture;supplyAsync(Ljava/util/function/Supplier;Ljava/util/concurrent/Executor;)Ljava/util/concurrent/CompletableFuture;"
        )
    )
    private static Supplier<?> e33chat$registerBlendedHeadTexture(
            Supplier<?> supplier,
            @Local(argsOnly = true) ClientAsset.Texture texture,
            @Local(argsOnly = true) NativeImage image
    ) {
        return () -> {
            Identifier textureLocation = texture.texturePath();
            HeadTextureHelper.registerBlendedHead(textureLocation.toString(), image);
            return supplier.get();
        };
    }
}
