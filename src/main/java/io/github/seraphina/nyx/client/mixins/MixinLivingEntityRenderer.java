package io.github.seraphina.nyx.client.mixins;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.seraphina.nyx.client.module.visual.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

@Mixin(LivingEntityRenderer.class)
public abstract class MixinLivingEntityRenderer {
    @Unique private LivingEntity nyx$entity;

    @Inject(method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V", at = @At("HEAD"), cancellable = true)
    private void nyx$begin(LivingEntity entity, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, CallbackInfo info) {
        nyx$entity = entity;
        if (NoRenderer.INSTANCE.shouldHideDeathEntity(entity.deathTime)) info.cancel();
    }

    @Inject(method = "getRenderType", at = @At("RETURN"), cancellable = true)
    private void nyx$chams(LivingEntity entity, boolean body, boolean translucent, boolean outline, CallbackInfoReturnable<RenderType> info) {
        LivingEntityRenderer renderer = (LivingEntityRenderer)(Object)this;
        info.setReturnValue(Chams.INSTANCE.getRenderType(entity, renderer.getTextureLocation(entity), info.getReturnValue()));
    }

    @Inject(method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/entity/LivingEntityRenderer;getRenderType(Lnet/minecraft/world/entity/LivingEntity;ZZZ)Lnet/minecraft/client/renderer/RenderType;"))
    private void nyx$bones(LivingEntity entity, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, CallbackInfo info) {
        ESP.INSTANCE.captureModelBones(entity, ((LivingEntityRenderer)(Object)this).getModel(), pose, Minecraft.getInstance().gameRenderer.getMainCamera().getPosition());
    }

    @ModifyArgs(method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/model/EntityModel;renderToBuffer(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;IIFFFF)V"))
    private void nyx$tint(Args args) {
        int tint = Shader.INSTANCE.getModelTint(nyx$entity, Chams.INSTANCE.getModelTint(nyx$entity, -1));
        args.set(4, (float)args.get(4) * ((tint >> 16) & 255) / 255F);
        args.set(5, (float)args.get(5) * ((tint >> 8) & 255) / 255F);
        args.set(6, (float)args.get(6) * (tint & 255) / 255F);
        args.set(7, (float)args.get(7) * ((tint >>> 24) & 255) / 255F);
    }
}
