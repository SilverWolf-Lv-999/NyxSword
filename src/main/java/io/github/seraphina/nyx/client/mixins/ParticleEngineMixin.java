package io.github.seraphina.nyx.client.mixins;

import io.github.seraphina.nyx.client.module.visual.NoRenderer;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.TrackingEmitter;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Queue;

@Mixin(ParticleEngine.class)
public abstract class ParticleEngineMixin {
    @Shadow
    private Map<ParticleRenderType, Queue<Particle>> particles;

    @Shadow
    private Queue<TrackingEmitter> trackingEmitters;

    @Shadow
    private Queue<Particle> particlesToAdd;

    

    

    

    

    @Unique
    private final ThreadLocal<Boolean> nyx$createdFromAllowedOptions = ThreadLocal.withInitial(() -> false);

    @Inject(method = "createParticle", at = @At("HEAD"), cancellable = true)
    private void nyx$createParticle(ParticleOptions particleOptions, double x, double y, double z, double xSpeed, double ySpeed, double zSpeed, CallbackInfoReturnable<Particle> info) {
        NoRenderer noRenderer = NoRenderer.INSTANCE;
        nyx$createdFromAllowedOptions.set(false);
        if (noRenderer.shouldDisableParticle(particleOptions)) {
            nyx$createdFromAllowedOptions.set(false);
            info.setReturnValue(null);
            return;
        }

        if (noRenderer.shouldTrackAllowedParticleAdds()) {
            nyx$createdFromAllowedOptions.set(true);
        }


    }

    @Inject(method = "createParticle", at = @At("RETURN"))
    private void nyx$createParticleReturn(ParticleOptions particleOptions, double x, double y, double z, double xSpeed, double ySpeed, double zSpeed, CallbackInfoReturnable<Particle> info) {
        nyx$createdFromAllowedOptions.set(false);
    }

    @Inject(method = "add", at = @At("HEAD"), cancellable = true)
    private void nyx$add(Particle particle, CallbackInfo info) {
        if (NoRenderer.INSTANCE.shouldDisableParticleAdd(nyx$createdFromAllowedOptions.get())) {
            info.cancel();
            return;
        }


    }

    @Inject(method = "createTrackingEmitter(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/core/particles/ParticleOptions;)V", at = @At("HEAD"), cancellable = true)
    private void nyx$createTrackingEmitter(Entity entity, ParticleOptions particleOptions, CallbackInfo info) {
        if (NoRenderer.INSTANCE.shouldDisableParticle(particleOptions)) info.cancel();
    }

    @Inject(method = "createTrackingEmitter(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/core/particles/ParticleOptions;I)V", at = @At("HEAD"), cancellable = true)
    private void nyx$createTrackingEmitter(Entity entity, ParticleOptions particleOptions, int lifetime, CallbackInfo info) {
        if (NoRenderer.INSTANCE.shouldDisableParticle(particleOptions)) info.cancel();
    }

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void nyx$tick(CallbackInfo info) {
        if (NoRenderer.INSTANCE.shouldClearParticleEngine()) {
            particles.clear();
            trackingEmitters.clear();
            particlesToAdd.clear();
            info.cancel();
            return;
        }


    }

    

    

    

    
}