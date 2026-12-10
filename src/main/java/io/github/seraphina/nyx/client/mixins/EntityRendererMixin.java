package io.github.seraphina.nyx.client.mixins;
import io.github.seraphina.nyx.client.module.visual.NoRenderer;
import net.minecraft.client.renderer.entity.EntityRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(EntityRenderer.class)
public class EntityRendererMixin {
    @Inject(method = "renderNameTag", at = @At("HEAD"), cancellable = true)
    private void nyx$hide(CallbackInfo info) {
        if (NoRenderer.INSTANCE.shouldDisableNameTags()) info.cancel();
    }
}
