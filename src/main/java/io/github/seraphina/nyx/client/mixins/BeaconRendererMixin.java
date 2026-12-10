package io.github.seraphina.nyx.client.mixins;
import io.github.seraphina.nyx.client.module.visual.NoRenderer;
import net.minecraft.client.renderer.blockentity.BeaconRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(BeaconRenderer.class)
public class BeaconRendererMixin {
    @Inject(method = "render(Lnet/minecraft/world/level/block/entity/BeaconBlockEntity;FLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;II)V", at = @At("HEAD"), cancellable = true)
    private void nyx$hide(CallbackInfo info) {
        if (NoRenderer.INSTANCE.shouldDisableBeaconBeams()) info.cancel();
    }
}
