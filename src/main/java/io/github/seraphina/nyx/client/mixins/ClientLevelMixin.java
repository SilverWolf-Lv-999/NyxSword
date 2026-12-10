package io.github.seraphina.nyx.client.mixins;
import io.github.seraphina.nyx.client.events.bus.EventBus;
import io.github.seraphina.nyx.client.events.impl.BlockBreakingProgressEvent;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(ClientLevel.class)
public abstract class ClientLevelMixin {
    @Inject(method = "destroyBlockProgress", at = @At("HEAD"))
    private void nyx$onDestroyBlockProgress(int breakerId, BlockPos pos, int progress, CallbackInfo info) {
        EventBus.INSTANCE.post(new BlockBreakingProgressEvent(breakerId, pos, progress));
    }

}
