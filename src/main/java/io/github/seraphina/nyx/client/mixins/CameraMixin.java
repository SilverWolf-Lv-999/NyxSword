package io.github.seraphina.nyx.client.mixins;

import io.github.seraphina.nyx.client.module.visual.ViewClip;
import io.github.seraphina.nyx.client.module.visual.MotionCamera;
import io.github.seraphina.nyx.client.module.visual.FreeLook;
import io.github.seraphina.nyx.client.module.visual.Freecam;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;


@Mixin(Camera.class)
public abstract class CameraMixin {
    @WrapOperation(
            method = "setup",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/Camera;setPosition(DDD)V"
            )
    )
    private void nyx$setMotionCameraPosition(Camera camera, double x, double y, double z, Operation<Void> original) {
        Freecam freecam = Freecam.INSTANCE;
        if (freecam.shouldApply()) {
            original.call(camera, freecam.getFakeX(), freecam.getFakeY(), freecam.getFakeZ());
            return;
        }

        MotionCamera motionCamera = MotionCamera.INSTANCE;
        if (motionCamera.shouldApply()) {
            original.call(camera, motionCamera.getFakeX(), motionCamera.getFakeY(), motionCamera.getFakeZ());
            return;
        }
        original.call(camera, x, y, z);
    }

    @WrapOperation(
            method = "setup",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/Camera;setRotation(FF)V"
            )
    )
    private void nyx$setFreeCameraRotation(Camera camera, float yaw, float pitch, Operation<Void> original) {
        Freecam freecam = Freecam.INSTANCE;
        if (freecam.shouldApply()) {
            original.call(camera, freecam.getFakeYaw(), freecam.getFakePitch());
            return;
        }

        FreeLook freeLook = FreeLook.INSTANCE;
        if (freeLook.shouldApply()) {
            original.call(camera, freeLook.getFakeYaw(), freeLook.getFakePitch());
            return;
        }
        original.call(camera, yaw, pitch);
    }

    @Inject(method = "getMaxZoom", at = @At("HEAD"), cancellable = true)
    private void getMaxZoom(double startingDistance, CallbackInfoReturnable<Double> info) {
        ViewClip viewClip = ViewClip.INSTANCE;
        if (viewClip.isEnabled()) {
            info.setReturnValue((double)viewClip.getCameraDistance((float)startingDistance));
        }
    }
}
