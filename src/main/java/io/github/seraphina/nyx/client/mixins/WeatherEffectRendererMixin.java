package io.github.seraphina.nyx.client.mixins;
import io.github.seraphina.nyx.client.module.visual.NoRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(LevelRenderer.class)
public class WeatherEffectRendererMixin {
    @Inject(method = {"renderSnowAndRain", "tickRain"}, at = @At("HEAD"), cancellable = true)
    private void nyx$hide(CallbackInfo info) {
        if (NoRenderer.INSTANCE.shouldDisableWeather()) info.cancel();
    }
}
