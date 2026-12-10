package io.github.seraphina.nyx.client.events;
import io.github.seraphina.nyx.client.events.bus.EventBus;
import io.github.seraphina.nyx.client.events.impl.Render2DEvent;
import io.github.seraphina.nyx.client.module.visual.ModernGui;
import io.github.seraphina.nyx.client.module.visual.NoRenderer;
import io.github.seraphina.nyx.client.utility.Render2DUtility;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
@Mod.EventBusSubscriber(modid = "nyxclient", value = Dist.CLIENT)
public class ForgeHudEvents {
    @SubscribeEvent
    public static void beforeHud(RenderGuiEvent.Pre event) {
        EventBus.INSTANCE.post(new Render2DEvent.Level(event.getGuiGraphics()));
    }
    @SubscribeEvent
    public static void afterHud(RenderGuiEvent.Post event) {
        EventBus.INSTANCE.post(new Render2DEvent.HUD(event.getGuiGraphics()));
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null && ModernGui.INSTANCE.shouldContinueRenderingClosedTabList()) {
            mc.gui.getTabList().render(event.getGuiGraphics(), event.getWindow().getGuiScaledWidth(), mc.level.getScoreboard(), mc.level.getScoreboard().getDisplayObjective(0));
        }
    }
    @SubscribeEvent
    public static void overlay(RenderGuiOverlayEvent.Pre event) {
        if (!event.getOverlay().id().getNamespace().equals("minecraft")) return;
        String name = event.getOverlay().id().getPath();
        NoRenderer hidden = NoRenderer.INSTANCE;
        boolean cancel = switch (name) {
            case "boss_event_progress" -> hidden.shouldDisableBossBar();
            case "title_text" -> hidden.shouldDisableTitle();
            case "frostbite" -> hidden.shouldDisablePowderedSnowOverlay();
            case "helmet" -> hidden.shouldDisablePumpkinOverlay(new net.minecraft.resources.ResourceLocation("textures/misc/pumpkinblur.png"));
            case "vignette" -> hidden.shouldDisableVignette();
            case "portal" -> hidden.shouldDisablePortalOverlay();
            default -> false;
        };
        if (cancel) { event.setCanceled(true); return; }
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || !(mc.getCameraEntity() instanceof Player player)) return;
        ModernGui modern = ModernGui.INSTANCE;
        ForgeGui gui = (ForgeGui) mc.gui;
        int width = event.getWindow().getGuiScaledWidth();
        int height = event.getWindow().getGuiScaledHeight();
        if (modern.shouldReplaceStatusBars() && mc.gameMode.canHurtPlayer()) {
            int left = width / 2 - 91;
            int right = width / 2 + 91;
            int leftY = height - gui.leftHeight;
            int rightY = height - gui.rightHeight;
            switch (name) {
                case "player_health" -> {
                    Render2DUtility.withGuiGraphics(event.getGuiGraphics(), () -> modern.renderStatusBars(event.getGuiGraphics(), player, left, leftY, 10, (int)Math.ceil(player.getHealth()), (int)Math.ceil(player.getAbsorptionAmount()), false));
                    gui.leftHeight += 10;
                    event.setCanceled(true);
                }
                case "armor_level" -> {
                    if (player.getArmorValue() > 0) {
                        Render2DUtility.withGuiGraphics(event.getGuiGraphics(), () -> modern.renderArmorBar(event.getGuiGraphics(), player, left, leftY));
                        gui.leftHeight += 10;
                    }
                    event.setCanceled(true);
                }
                case "food_level" -> {
                    if (!(player.getVehicle() instanceof net.minecraft.world.entity.LivingEntity)) {
                        Render2DUtility.withGuiGraphics(event.getGuiGraphics(), () -> modern.renderFoodBar(event.getGuiGraphics(), player, right, rightY));
                        gui.rightHeight += 10;
                    }
                    event.setCanceled(true);
                }
                case "air_level" -> {
                    if (modern.shouldRenderAirBar(player)) {
                        Render2DUtility.withGuiGraphics(event.getGuiGraphics(), () -> modern.renderAirBar(event.getGuiGraphics(), player, right, rightY));
                        gui.rightHeight += 10;
                    }
                    event.setCanceled(true);
                }
            }
        }
        if (name.equals("experience_bar") && modern.shouldRenderModernContextualBar()) {
            Render2DUtility.withGuiGraphics(event.getGuiGraphics(), () -> {
                modern.renderContextualBarBackground(event.getGuiGraphics(), mc.getFrameTime());
                modern.renderExperienceLevel(event.getGuiGraphics());
            });
            event.setCanceled(true);
        }
    }
    @SubscribeEvent
    public static void fog(net.minecraftforge.client.event.ViewportEvent.RenderFog event) {
        if (io.github.seraphina.nyx.client.module.visual.Ambient.INSTANCE.shouldDisableFog()) {
            event.setNearPlaneDistance(1000000.0F);
            event.setFarPlaneDistance(2000000.0F);
            event.setCanceled(true);
        }
    }
    @SubscribeEvent
    public static void drag(net.minecraftforge.client.event.ScreenEvent.MouseDragged.Pre event) {
        if (event.getScreen() instanceof net.minecraft.client.gui.screens.ChatScreen && io.github.seraphina.nyx.client.manager.HUDManager.drag(event.getMouseX(), event.getMouseY())) event.setCanceled(true);
    }
    @SubscribeEvent
    public static void release(net.minecraftforge.client.event.ScreenEvent.MouseButtonReleased.Pre event) {
        if (event.getScreen() instanceof net.minecraft.client.gui.screens.ChatScreen && io.github.seraphina.nyx.client.manager.HUDManager.stopDragging()) event.setCanceled(true);
    }
    @SubscribeEvent
    public static void press(net.minecraftforge.client.event.ScreenEvent.MouseButtonPressed.Pre event) {
        if (event.getScreen() instanceof net.minecraft.client.gui.screens.ChatScreen && io.github.seraphina.nyx.client.manager.HUDManager.startDragging(event.getMouseX(), event.getMouseY(), event.getButton())) event.setCanceled(true);
    }
    @SubscribeEvent
    public static void scroll(net.minecraftforge.client.event.ScreenEvent.MouseScrolled.Pre event) {
        if (event.getScreen() instanceof net.minecraft.client.gui.screens.ChatScreen && io.github.seraphina.nyx.client.manager.HUDManager.scaleHovered(event.getMouseX(), event.getMouseY(), event.getScrollDelta())) event.setCanceled(true);
    }
    @SubscribeEvent
    public static void editor(net.minecraftforge.client.event.ScreenEvent.Render.Post event) {
        if (event.getScreen() instanceof net.minecraft.client.gui.screens.ChatScreen) io.github.seraphina.nyx.client.manager.HUDManager.renderEditor(event.getGuiGraphics(), event.getMouseX(), event.getMouseY(), event.getPartialTick());
    }
}
