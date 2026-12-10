package io.github.seraphina.nyx.client.mixins;
import io.github.seraphina.nyx.client.module.visual.Animations;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Mixin(LivingEntity.class)
public class LivingEntityMixin {
    @Inject(method = "getCurrentSwingDuration", at = @At("RETURN"), cancellable = true)
    private void nyx$swing(CallbackInfoReturnable<Integer> info) {
        if ((Object)this == Minecraft.getInstance().player) info.setReturnValue(Animations.INSTANCE.swingDuration(info.getReturnValue()));
    }
}
