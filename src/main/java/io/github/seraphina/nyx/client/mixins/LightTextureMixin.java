package io.github.seraphina.nyx.client.mixins;

import io.github.seraphina.nyx.client.module.visual.FullBright;
import net.minecraft.client.renderer.LightTexture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(LightTexture.class)
public class LightTextureMixin {
    @Redirect(
            method = "updateLightTexture",
            at = @At(value = "INVOKE", target = "Ljava/lang/Double;floatValue()F", ordinal = 1)
    )
    public float nyx$updateLightTexture(Double instance) {
        return FullBright.INSTANCE.isEnabled() ? 15.0F : instance.floatValue();
    }
}
