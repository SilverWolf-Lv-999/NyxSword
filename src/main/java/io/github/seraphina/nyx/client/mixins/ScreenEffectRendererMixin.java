package io.github.seraphina.nyx.client.mixins;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.seraphina.nyx.client.module.visual.NoRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.ScreenEffectRenderer;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ScreenEffectRenderer.class)
public class ScreenEffectRendererMixin {
    @Inject(method = "renderTex", at = @At("HEAD"), cancellable = true)
    private static void nyx$hideInWallOverlay(CallbackInfo info) {
        if (NoRenderer.INSTANCE.shouldDisableInWallOverlay()) {
            info.cancel();
        }
    }

    @Inject(method = "renderWater", at = @At("HEAD"), cancellable = true)
    private static void nyx$hideWaterOverlay(CallbackInfo info) {
        if (NoRenderer.INSTANCE.shouldDisableLiquidOverlay()) {
            info.cancel();
        }
    }

    

    @Inject(method = "renderFire", at = @At("HEAD"), cancellable = true)
    private static void nyx$hideFireOverlay(CallbackInfo info) {
        if (NoRenderer.INSTANCE.shouldDisableFireOverlay()) {
            info.cancel();
        }
    }
}
