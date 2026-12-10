package io.github.seraphina.nyx.client.mixins;


import io.github.seraphina.nyx.client.module.visual.ModernGui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GuiGraphics.class)
public abstract class GuiGraphicsMixin {
    @Inject(
        method = "blit(Lnet/minecraft/resources/ResourceLocation;IIFFIIII)V",
        at = @At("HEAD"),
        cancellable = true
    )
    private void onModernGuiSkipBaseTexture(
        ResourceLocation texture,
        int x,
        int y,
        float u,
        float v,
        int width,
        int height,
        int textureWidth,
        int textureHeight,
        CallbackInfo info
    ) {
        if (ModernGui.INSTANCE.shouldSkipModernizedTexture(texture)) {
            info.cancel();
        }
    }
}
