package io.github.seraphina.nyx.sys.agent.registry;

import io.github.seraphina.nyx.sys.agent.asm.AgentTransformer;
import io.github.seraphina.nyx.sys.agent.asm.ann.AutoRegister;
import io.github.seraphina.nyx.sys.agent.bootstrap.utility.ClassLoaderUtility;
import io.github.seraphina.nyx.sys.agent.bootstrap.utility.ModuleUtility;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.ClassNode;

import java.io.InputStream;
import java.lang.instrument.ClassFileTransformer;
import java.lang.instrument.Instrumentation;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.jar.JarFile;

public final class AutoRegisterRegistry {
    private static boolean registered;

    public static synchronized void register(Instrumentation instrumentation) throws Throwable {
        if (registered) {
            return;
        }
        ModuleUtility.initialize(instrumentation);
        ClassLoader loader = AutoRegisterRegistry.class.getClassLoader();
        ClassLoaderUtility.enter(loader, "nyx.agent.initialization");
        ClassLoaderUtility.exit(loader, "nyx.agent.initialization");
        Map<String, byte[]> bytecode = new LinkedHashMap<>();
        Path source = Path.of(AutoRegisterRegistry.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        if (Files.isDirectory(source)) {
            Path root = source.resolve("io/github/seraphina/nyx/sys/agent");
            try (var paths = Files.walk(root)) {
                for (Path path : paths.filter(path -> path.toString().endsWith(".class")).sorted().toList()) {
                    byte[] bytes = Files.readAllBytes(path);
                    bytecode.put(new ClassReader(bytes).getClassName(), bytes);
                }
            }
        } else {
            try (JarFile jar = new JarFile(source.toFile())) {
                for (var entry : jar.stream().filter(entry -> entry.getName().endsWith(".class")).toList()) {
                    String name = entry.getName();
                    if (name.startsWith("org/objectweb/asm/")) {
                        Class.forName(name.substring(0, name.length() - 6).replace('/', '.'), true, loader);
                    } else if (name.startsWith("io/github/seraphina/nyx/sys/agent/")) {
                        try (InputStream input = jar.getInputStream(entry)) {
                            bytecode.put(name.substring(0, name.length() - 6), input.readAllBytes());
                        }
                    }
                }
            }
        }
        List<Class<? extends ClassFileTransformer>> types = new ArrayList<>();
        for (var entry : bytecode.entrySet()) {
            ClassNode node = new ClassNode();
            new ClassReader(entry.getValue()).accept(node, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
            if (node.visibleAnnotations != null && node.visibleAnnotations.stream().anyMatch(annotation ->
                    annotation.desc.equals("Lio/github/seraphina/nyx/sys/agent/asm/ann/AutoRegister;"))) {
                types.add(Class.forName(entry.getKey().replace('/', '.'), true, loader).asSubclass(ClassFileTransformer.class));
            }
        }
        if (types.isEmpty()) {
            throw new IllegalStateException("No @AutoRegister transformers in " + source);
        }
        types.sort(Comparator.<Class<? extends ClassFileTransformer>>comparingInt(type -> type.getAnnotation(AutoRegister.class).order())
                .thenComparing(Class::getName));
        Map<ClassFileTransformer, TransformerRegistration> transformers = new LinkedHashMap<>();
        for (Class<? extends ClassFileTransformer> type : types) {
            AutoRegister annotation = type.getAnnotation(AutoRegister.class);
            if ((annotation.canRetrans() && !instrumentation.isRetransformClassesSupported())
                    || (annotation.canRedfine() && !instrumentation.isRedefineClassesSupported())) {
                throw new IllegalStateException("Required instrumentation capability unavailable for " + type.getName());
            }
            ClassFileTransformer transformer = (ClassFileTransformer) MethodHandles.publicLookup()
                    .findConstructor(type, MethodType.methodType(void.class)).invoke();
            transformers.put(transformer, new TransformerRegistration(transformer));
        }
        Class<?>[] loaded = instrumentation.getAllLoadedClasses();
        for (Class<?> type : loaded) {
            ModuleUtility.openLayer(type.getModule().getLayer());
            ModuleUtility.open(type.getModule());
            ClassLoaderUtility.register(type.getClassLoader(), type.getPackageName());
        }
        for (var entry : transformers.entrySet()) {
            instrumentation.addTransformer(entry.getValue(), entry.getKey().getClass().getAnnotation(AutoRegister.class).canRetrans());
        }
        for (Class<?> type : loaded) {
            if (instrumentation.isModifiableClass(type) && transformers.keySet().stream().anyMatch(transformer ->
                    transformer.getClass().getAnnotation(AutoRegister.class).canRetrans()
                            && transformer instanceof AgentTransformer targeted && targeted.targets(type))) {
                instrumentation.retransformClasses(type);
            }
        }
        for (TransformerRegistration registration : transformers.values()) {
            if (registration.failure() != null) {
                throw new IllegalStateException("Agent transformation failed", registration.failure());
            }
        }
        registered = true;
        System.out.println("[Nyx] Registered " + transformers.size() + " transformers");
    }
}
