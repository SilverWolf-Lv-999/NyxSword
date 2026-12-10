package io.github.seraphina.nyx.client.module.visual;

import io.github.seraphina.nyx.client.module.Category;
import io.github.seraphina.nyx.client.module.Module;
import io.github.seraphina.nyx.client.module.ModuleInfo;
import io.github.seraphina.nyx.client.utility.Render3DUtility;
import io.github.seraphina.nyx.client.value.ValueBuild;
import io.github.seraphina.nyx.client.value.impl.BoolValue;
import io.github.seraphina.nyx.client.value.impl.ColorValue;
import io.github.seraphina.nyx.client.value.impl.IntValue;

import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.WanderingTrader;
import net.minecraft.world.entity.player.Player;

import java.awt.Color;
import java.util.function.BiFunction;

@ModuleInfo(name = "nyxclient.module.chams.name", description = "nyxclient.module.chams.description", category = Category.VISUAL)
public class Chams extends Module {
    public static final Chams INSTANCE = new Chams();

    private static final BiFunction<ResourceLocation, Boolean, RenderType> NO_DEPTH_ENTITY_TRANSLUCENT = net.minecraft.Util.memoize((texture, outline) -> RenderType.create("nyx_chams", com.mojang.blaze3d.vertex.DefaultVertexFormat.NEW_ENTITY, com.mojang.blaze3d.vertex.VertexFormat.Mode.QUADS, 256, true, true, RenderType.CompositeState.builder().setShaderState(RenderType.RENDERTYPE_ENTITY_TRANSLUCENT_SHADER).setTextureState(new net.minecraft.client.renderer.RenderStateShard.TextureStateShard(texture, false, false)).setTransparencyState(RenderType.TRANSLUCENT_TRANSPARENCY).setDepthTestState(RenderType.NO_DEPTH_TEST).setCullState(RenderType.NO_CULL).setLightmapState(RenderType.LIGHTMAP).setOverlayState(RenderType.OVERLAY).setWriteMaskState(RenderType.COLOR_WRITE).createCompositeState(outline)));

    public final IntValue renderRange = ValueBuild.intSetting("render range", 128, 8, 512, 8, this);
    public final BoolValue throughWalls = ValueBuild.boolSetting("through walls", true, this);
    public final BoolValue players = ValueBuild.boolSetting("players", true, this);
    public final BoolValue monsters = ValueBuild.boolSetting("monsters", true, this);
    public final BoolValue animals = ValueBuild.boolSetting("animals", false, this);
    public final BoolValue villagers = ValueBuild.boolSetting("villagers", true, this);
    public final BoolValue self = ValueBuild.boolSetting("self", false, this);
    public final ColorValue color = ValueBuild.colorSetting("color", new Color(84, 170, 255, 115), true, this);

    public RenderType getRenderType(LivingEntity state, ResourceLocation texture, RenderType original) {
        if (original == null || texture == null || !shouldRenderChams(state)) {
            return original;
        }

        if (throughWalls.getValue()) {
            return NO_DEPTH_ENTITY_TRANSLUCENT.apply(texture, !state.isInvisibleTo(mc.player));
        }
        return RenderType.entityTranslucent(texture, !state.isInvisibleTo(mc.player));
    }

    public int getModelTint(LivingEntity state, int original) {
        if (!shouldRenderChams(state)) {
            return original;
        }

        Color value = color.getValue();
        int chamsColor = Render3DUtility.rgba(value.getRed(), value.getGreen(), value.getBlue(), value.getAlpha());
        return multiplyColor(original, chamsColor);
    }

    public boolean requiresEntityRender(Entity entity) {
        return throughWalls.getValue()
                && entity instanceof LivingEntity livingEntity
                && shouldRenderChams(livingEntity);
    }

    private boolean shouldRenderChams(LivingEntity entity) {
        if (!isEnabled() || mc.player == null || mc.level == null) {
            return false;
        }

        if (entity == null || entity.isRemoved() || entity.isSpectator()) {
            return false;
        }

        if (entity == mc.player) {
            return self.getValue();
        }

        int range = renderRange.getValue();
        if (mc.player.distanceToSqr(entity) > (double)range * range) {
            return false;
        }

        if (entity instanceof Player) return players.getValue();
        if (entity instanceof Monster) return monsters.getValue();
        if (entity instanceof Villager) return villagers.getValue();
        if (entity instanceof WanderingTrader) return villagers.getValue();
        return entity instanceof Animal && animals.getValue();
    }

    private static int multiplyColor(int base, int tint) {
        int alpha = multiplyChannel(base >>> 24, tint >>> 24);
        int red = multiplyChannel(base >>> 16, tint >>> 16);
        int green = multiplyChannel(base >>> 8, tint >>> 8);
        int blue = multiplyChannel(base, tint);
        return Render3DUtility.rgba(red, green, blue, alpha);
    }

    private static int multiplyChannel(int first, int second) {
        return ((first & 0xFF) * (second & 0xFF)) / 255;
    }
}
