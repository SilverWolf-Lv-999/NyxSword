package io.github.seraphina.nyx.client.mixins;
import io.github.seraphina.nyx.client.events.bus.EventBus;
import io.github.seraphina.nyx.client.events.impl.MoveInputEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.KeyboardInput;
import net.minecraft.client.player.Input;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(KeyboardInput.class)
public class KeyboardInputMixin extends Input {
    @Inject(method = "tick", at = @At("TAIL"))
    private void nyx$input(boolean slow, float factor, CallbackInfo info) {
        MoveInputEvent event = EventBus.INSTANCE.post(new MoveInputEvent(up, down, left, right, jumping, shiftKeyDown, Minecraft.getInstance().options.keySprint.isDown()));
        forwardImpulse = event.getForward() * (slow ? factor : 1.0F);
        leftImpulse = event.getStrafe() * (slow ? factor : 1.0F);
        jumping = event.isJump();
        shiftKeyDown = event.isSneak();
    }
}
