package io.github.seraphina.nyx.sys.agent.bootstrap.utility;

import java.lang.instrument.Instrumentation;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

public final class ModuleUtility {
    private static final Map<Module, Boolean> OPENED_MODULES = new WeakHashMap<>();
    private static final Map<ModuleLayer, Boolean> OPENED_LAYERS = new WeakHashMap<>();
    private static MethodHandle addReads;
    private static MethodHandle addReadsAllUnnamed;
    private static MethodHandle addExports;
    private static MethodHandle addOpens;

    public static void initialize(Instrumentation instrumentation) throws ReflectiveOperationException {
        instrumentation.redefineModule(Object.class.getModule(), Set.of(), Map.of(),
                Map.of("java.lang", Set.of(ModuleUtility.class.getModule())), Set.of(), Map.of());
        MethodHandles.Lookup lookup = MethodHandles.privateLookupIn(Module.class, MethodHandles.lookup());
        addReads = lookup.findVirtual(Module.class, "implAddReads", MethodType.methodType(void.class, Module.class));
        addReadsAllUnnamed = lookup.findVirtual(Module.class, "implAddReadsAllUnnamed", MethodType.methodType(void.class));
        addExports = lookup.findVirtual(Module.class, "implAddExports", MethodType.methodType(void.class, String.class));
        addOpens = lookup.findVirtual(Module.class, "implAddOpens", MethodType.methodType(void.class, String.class));
        openLayer(ModuleLayer.boot());
    }

    public static synchronized void openLayer(ModuleLayer layer) {
        if (layer == null || OPENED_LAYERS.putIfAbsent(layer, true) != null) {
            return;
        }
        for (ModuleLayer parent : layer.parents()) {
            openLayer(parent);
        }
        for (Module module : layer.modules()) {
            open(module);
        }
    }

    public static synchronized void open(Module module) {
        if (module == null || !module.isNamed() || OPENED_MODULES.containsKey(module)) {
            return;
        }
        try {
            addReadsAllUnnamed.invokeExact(module);
            for (String name : module.getPackages()) {
                addExports.invokeExact(module, name);
                addOpens.invokeExact(module, name);
                ClassLoaderUtility.register(module.getClassLoader(), name);
            }
            for (Module other : OPENED_MODULES.keySet()) {
                addReads.invokeExact(module, other);
                addReads.invokeExact(other, module);
            }
            OPENED_MODULES.put(module, true);
        } catch (Throwable throwable) {
            throw new IllegalStateException("Failed to open module " + module.getName(), throwable);
        }
    }
}
