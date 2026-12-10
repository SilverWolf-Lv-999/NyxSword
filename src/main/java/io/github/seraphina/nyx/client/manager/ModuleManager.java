package io.github.seraphina.nyx.client.manager;

import io.github.seraphina.nyx.client.module.Category;
import io.github.seraphina.nyx.client.module.Module;
import io.github.seraphina.nyx.client.module.client.*;
import io.github.seraphina.nyx.client.module.visual.*;
import io.github.seraphina.nyx.client.module.visual.Map;
import io.github.seraphina.nyx.client.module.visual.hud.HUD;

import java.util.*;
import java.util.stream.Collectors;

public final class ModuleManager {
    public static final Set<Module> MODULES = new LinkedHashSet<>();
    private static boolean initialized;

    public static void init() {
        if (initialized) {
            return;
        }

        registerModule(
                Ambient.INSTANCE,
                Animations.INSTANCE,
                BlockHighlight.INSTANCE,
                Blur.INSTANCE,
                BreakESP.INSTANCE,
                Cape.INSTANCE,
                Chams.INSTANCE,
                ContainerESP.INSTANCE,
                ESP.INSTANCE,
                Filter.INSTANCE,
                FreeLook.INSTANCE,
                Freecam.INSTANCE,
                FullBright.INSTANCE,
                HurtMaker.INSTANCE,
                KeyStrokes.INSTANCE,
                Map.INSTANCE,
                ModernGui.INSTANCE,
                ModuleList.INSTANCE,
                MotionCamera.INSTANCE,
                NameTag.INSTANCE,
                NoRenderer.INSTANCE,
                PlaceRender.INSTANCE,
                ProjectilePrediction.INSTANCE,
                Shader.INSTANCE,
                Target.INSTANCE,
                Tracers.INSTANCE,
                ViewClip.INSTANCE,
                Watermaker.INSTANCE,
                XRay.INSTANCE,
                HUD.INSTANCE,
                ClickGui.INSTANCE,
                Client.INSTANCE,
                Zoom.INSTANCE,
                Friend.INSTANCE,
                NameProtection.INSTANCE
        );

        initialized = true;
    }

    private static String normalizeName(String name) {
        return name.toLowerCase(Locale.ROOT).replace(" ", "").replace("_", "").replace("-", "");
    }

    public static void registerModule(Module... module) {
        MODULES.addAll(Arrays.asList(module));
    }

    public static Set<Module> getModules() {
        return Collections.unmodifiableSet(MODULES);
    }

    public static List<Module> getModules(Category category) {
        return MODULES.stream()
                .filter(module -> module.getCategory() == category)
                .collect(Collectors.toUnmodifiableList());
    }

    public static Optional<Module> getModule(String name) {
        if (name == null || name.isBlank()) {
            return Optional.empty();
        }

        String normalizedName = normalizeName(name);
        return MODULES.stream()
                .filter(module -> normalizeName(module.getConfigName()).equals(normalizedName)
                        || normalizeName(module.getName()).equals(normalizedName))
                .findFirst();
    }

    public static <T extends Module> Optional<T> getModule(Class<T> moduleClass) {
        if (moduleClass == null) {
            return Optional.empty();
        }

        return MODULES.stream()
                .filter(moduleClass::isInstance)
                .map(moduleClass::cast)
                .findFirst();
    }
}
