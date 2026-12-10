package io.github.seraphina.nyx.client.mixins;

import io.github.seraphina.nyx.client.events.bus.EventBus;
import io.github.seraphina.nyx.client.events.impl.KeyPressEvent;
import net.minecraft.client.KeyboardHandler;
import io.github.seraphina.nyx.client.ui.input.KeyEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyboardHandler.class)
public class KeyboardHandlerMixin {
    @Inject(method = "keyPress", at = @At("HEAD"), cancellable = true)
    private void keyPress(long handle, int key, int scanCode, int action, int modifiers, CallbackInfo info) {
        KeyPressEvent event = EventBus.INSTANCE.post(new KeyPressEvent(new KeyEvent(key, scanCode, modifiers), action));
        if (event.isCancelled()) {
            info.cancel();
        }
    }
}
