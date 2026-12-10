package io.github.seraphina.nyx.client.mixins;

import io.github.seraphina.nyx.client.module.visual.Cape;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractClientPlayer.class)
public abstract class AbstractClientPlayerMixin {
    @Inject(method = "getCloakTextureLocation", at = @At("HEAD"), cancellable = true)
    private void nyx$cape(CallbackInfoReturnable<ResourceLocation> info) {
        if (Cape.INSTANCE.shouldForceCape((AbstractClientPlayer)(Object)this)) info.setReturnValue(Cape.INSTANCE.texture());
    }
    @Inject(method = "isCapeLoaded", at = @At("HEAD"), cancellable = true)
    private void nyx$capeLoaded(CallbackInfoReturnable<Boolean> info) {
        if (Cape.INSTANCE.shouldForceCape((AbstractClientPlayer)(Object)this)) info.setReturnValue(true);
    }
}
