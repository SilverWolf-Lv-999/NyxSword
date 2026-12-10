package io.github.seraphina.nyx.client.mixins;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.seraphina.nyx.client.events.bus.EventBus;
import io.github.seraphina.nyx.client.events.impl.Render2DEvent;
import io.github.seraphina.nyx.client.module.visual.ModernGui;
import io.github.seraphina.nyx.client.module.visual.NoRenderer;
import io.github.seraphina.nyx.client.utility.Render2DUtility;
import net.minecraft.client.AttackIndicatorStatus;
import net.minecraft.client.Minecraft;

import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlayerTabOverlay;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.Scoreboard;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Gui.class)
public abstract class GuiMixin {




    @Shadow
    @Final
    private Minecraft minecraft;

    @Shadow
    @Final
    private PlayerTabOverlay tabList;

    

    

    

    

    

    

    @Inject(method = "renderCrosshair", at = @At("HEAD"), cancellable = true)
    private void onRenderCrosshair(GuiGraphics guiGraphics, CallbackInfo info) {
        if (NoRenderer.INSTANCE.shouldDisableCrosshair()) {
            info.cancel();
        }
    }

    @Inject(method = "renderSelectedItemName(Lnet/minecraft/client/gui/GuiGraphics;)V", at = @At("HEAD"), cancellable = true)
    private void onRenderSelectedItemName(GuiGraphics guiGraphics, CallbackInfo info) {
        if (NoRenderer.INSTANCE.shouldDisableHeldItemName()) {
            info.cancel();
        }
    }

    @Inject(method = "renderSpyglassOverlay", at = @At("HEAD"), cancellable = true)
    private void onRenderSpyglassOverlay(GuiGraphics guiGraphics, float scale, CallbackInfo info) {
        if (NoRenderer.INSTANCE.shouldDisableSpyglassOverlay()) {
            info.cancel();
        }
    }

    @Inject(method = "renderVignette", at = @At("HEAD"), cancellable = true)
    private void onRenderVignette(GuiGraphics guiGraphics, net.minecraft.world.entity.Entity entity, CallbackInfo info) {
        if (NoRenderer.INSTANCE.shouldDisableVignette()) {
            info.cancel();
        }
    }

    @Inject(method = "renderPortalOverlay", at = @At("HEAD"), cancellable = true)
    private void onRenderPortalOverlay(GuiGraphics guiGraphics, float alpha, CallbackInfo info) {
        if (NoRenderer.INSTANCE.shouldDisablePortalOverlay()) {
            info.cancel();
        }
    }

    

    @Inject(method = "renderHearts", at = @At("HEAD"), cancellable = true)
    private void onRenderHearts(
        GuiGraphics guiGraphics,
        Player player,
        int x,
        int y,
        int rowSpacing,
        int regenHeart,
        float maxHealthDisplay,
        int health,
        int displayHealth,
        int absorption,
        boolean flashing,
        CallbackInfo info
    ) {
        if (!ModernGui.INSTANCE.shouldReplaceStatusHearts()) {
            return;
        }

        Render2DUtility.withGuiGraphics(guiGraphics, () ->
            ModernGui.INSTANCE.renderStatusBars(guiGraphics, player, x, y, rowSpacing, displayHealth, absorption, flashing)
        );
        info.cancel();
    }

    

    

    

    @Inject(method = "renderHotbar", at = @At("HEAD"), cancellable = true)
    private void onRenderItemHotbar(float partialTick, GuiGraphics guiGraphics, CallbackInfo info) {
        if (!ModernGui.INSTANCE.shouldReplaceHotbar()) {
            return;
        }

        Player player = nyx$getCameraPlayer();
        if (player == null) {
            info.cancel();
            return;
        }

        ItemStack offhandStack = player.getOffhandItem();
        HumanoidArm offhandArm = player.getMainArm().getOpposite();
        boolean offhandLeft = offhandArm == HumanoidArm.LEFT;
        int centerX = guiGraphics.guiWidth() / 2;
        int screenHeight = guiGraphics.guiHeight();

        Render2DUtility.withGuiGraphics(guiGraphics, () ->
            ModernGui.INSTANCE.renderHotbarBase(
                centerX,
                screenHeight,
                player.getInventory().selected,
                offhandLeft,
                !offhandStack.isEmpty()
            )
        );

        Gui gui = (Gui)(Object)this;
        int seed = 1;
        int slotY = screenHeight - 19;
        for (int slot = 0; slot < 9; slot++) {
            int slotX = centerX - 90 + slot * 20 + 2;
            gui.renderSlot(guiGraphics, slotX, slotY, partialTick, player, player.getInventory().getItem(slot), seed++);
        }

        if (!offhandStack.isEmpty()) {
            int offhandX = offhandLeft ? centerX - 91 - 26 : centerX + 91 + 10;
            gui.renderSlot(guiGraphics, offhandX, slotY, partialTick, player, offhandStack, seed);
        }

        if (Minecraft.getInstance().options.attackIndicator().get() == AttackIndicatorStatus.HOTBAR) {
            float progress = player.getAttackStrengthScale(0.0F);
            Render2DUtility.withGuiGraphics(guiGraphics, () ->
                ModernGui.INSTANCE.renderAttackIndicator(centerX, screenHeight, offhandArm == HumanoidArm.RIGHT, progress)
            );
        }

        info.cancel();
    }

    @Inject(method = "renderExperienceBar", at = @At("HEAD"), cancellable = true)
    private void onRenderContextualInfoBarBackground(GuiGraphics guiGraphics, int x, CallbackInfo info) {
        if (!ModernGui.INSTANCE.shouldRenderModernContextualBar()) {
            return;
        }

        Render2DUtility.withGuiGraphics(guiGraphics, () ->
            ModernGui.INSTANCE.renderContextualBarBackground(guiGraphics, minecraft.getFrameTime())
        );
        info.cancel();
    }

    

    @Inject(method = "renderEffects", at = @At("HEAD"), cancellable = true)
    private void onRenderEffects(GuiGraphics guiGraphics, CallbackInfo info) {
        if (NoRenderer.INSTANCE.shouldDisablePotionIcons()) {
            info.cancel();
            return;
        }

        if (!ModernGui.INSTANCE.shouldReplacePotionEffects()) {
            return;
        }

        Render2DUtility.withGuiGraphics(guiGraphics, () ->
            ModernGui.INSTANCE.renderPotionEffects(guiGraphics)
        );
        info.cancel();
    }

    

    @Inject(method = "displayScoreboardSidebar", at = @At("HEAD"), cancellable = true)
    private void onDisplayScoreboardSidebar(GuiGraphics guiGraphics, Objective objective, CallbackInfo info) {
        if (NoRenderer.INSTANCE.shouldDisableScoreboard()) {
            info.cancel();
            return;
        }

        if (!ModernGui.INSTANCE.shouldReplaceScoreboard()) {
            return;
        }

        Render2DUtility.withGuiGraphics(guiGraphics, () ->
            ModernGui.INSTANCE.renderScoreboardSidebar(guiGraphics, objective)
        );
        info.cancel();
    }

    

    private Player nyx$getCameraPlayer() {
        return Minecraft.getInstance().getCameraEntity() instanceof Player player ? player : null;
    }

    private boolean nyx$hasVehicleHealth(Player player) {
        if (player.getVehicle() instanceof LivingEntity livingEntity && livingEntity.showVehicleHealth()) {
            return (int)(livingEntity.getMaxHealth() + 0.5F) / 2 > 0;
        }

        return false;
    }
}
