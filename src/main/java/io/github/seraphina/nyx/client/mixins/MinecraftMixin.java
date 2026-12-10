package io.github.seraphina.nyx.client.mixins;
import io.github.seraphina.nyx.client.NyxClient;
import io.github.seraphina.nyx.client.events.api.EventManager;
import io.github.seraphina.nyx.client.events.impl.*;
import io.github.seraphina.nyx.client.utility.Render2DUtility;
import io.github.seraphina.nyx.client.utility.render.Shaders;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(Minecraft.class)
public abstract class MinecraftMixin {
    @Inject(method = "<init>", at = @At("RETURN"))
    private void nyx$initialize(CallbackInfo info) { NyxClient.INSTANCE.init(); }
    @Inject(method = "tick", at = @At("HEAD"))
    private void nyx$preTick(CallbackInfo info) {
        EventManager.post(new TickEvent.Pre());
        if (Minecraft.getInstance().player != null) EventManager.post(new PlayerTickEvent());
    }
    @Inject(method = "tick", at = @At("RETURN"))
    private void nyx$postTick(CallbackInfo info) { EventManager.post(new TickEvent.Post()); }
    @ModifyVariable(method = "setScreen", at = @At("HEAD"), argsOnly = true)
    private Screen nyx$screen(Screen screen) { return EventManager.post(new SetScreenEvent(screen)).getScreen(); }
    @Inject(method = "close", at = @At("HEAD"))
    private void nyx$close(CallbackInfo info) { Render2DUtility.close(); Shaders.close(); }
    @Inject(method = "shouldEntityAppearGlowing", at = @At("RETURN"), cancellable = true)
    private void nyx$glow(net.minecraft.world.entity.Entity entity, org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<Boolean> info) {
        if (io.github.seraphina.nyx.client.module.visual.ESP.INSTANCE.shouldGlow(entity)) info.setReturnValue(true);
    }
    @Inject(method = "createTitle", at = @At("RETURN"), cancellable = true)
    private void nyx$title(org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<String> info) {
        if (io.github.seraphina.nyx.client.module.client.Client.INSTANCE.changeTitle.getValue()) info.setReturnValue("Nyx Client | Minecraft 1.20.1 Forge");
    }
}
