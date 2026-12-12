package io.github.seraphina.nyx.sys.agent;

import com.sun.tools.attach.VirtualMachine;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.launch.MixinBootstrap;
import org.spongepowered.asm.launch.platform.container.ContainerHandleVirtual;
import org.spongepowered.asm.logging.LoggerAdapterConsole;
import org.spongepowered.asm.mixin.MixinEnvironment;
import org.spongepowered.asm.mixin.Mixins;
import org.spongepowered.asm.mixin.transformer.IMixinTransformer;
import org.spongepowered.asm.mixin.extensibility.IRemapper;
import org.spongepowered.asm.service.*;
import org.spongepowered.asm.util.ReEntranceLock;

import javax.tools.ToolProvider;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Proxy;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

public final class MixinIntegrationTest extends ClassLoader {
    private final Map<String, byte[]> bytecode = new HashMap<>();
    private IMixinTransformer transformer;

    public static void main(String[] args) throws Throwable {
        MixinIntegrationTest loader = new MixinIntegrationTest();
        Path directory = Files.createTempDirectory(Path.of("build"), "mixin-test-");
        Map<String, String> sources = new LinkedHashMap<>();
        sources.put("fixture/Base.java", "package fixture; public class Base { private int f_001_ = 5; private int secretMethod() { return 3; } public int m_001_() { return 1; } public int untouched() { return 4; } public int replaced() { return 5; } public int redirected() { return Math.abs(-2); } }");
        sources.put("fixture/Child.java", "package fixture; public class Child extends Base { public int m_001_() { return 2; } public int m_001_(int x) { return x; } public int replaced() { return 6; } public int redirected() { return Math.abs(-3); } }");
        sources.put("fixture/Grandchild.java", "package fixture; public class Grandchild extends Child { public int m_001_() { return 3; } }");
        sources.put("fixture/Inherited.java", "package fixture; public class Inherited extends Base {}");
        sources.put("io/github/seraphina/nyx/client/mixins/FixtureMixin.java", """
                package io.github.seraphina.nyx.client.mixins;
                import org.spongepowered.asm.mixin.*;
                import org.spongepowered.asm.mixin.injection.*;
                import org.spongepowered.asm.mixin.injection.callback.*;
                @Mixin(targets = "fixture.Base", remap = false)
                public class FixtureMixin {
                    @Shadow private int secret;
                    @Shadow private int secretMethod() { return 0; }
                    @Unique private int counter = 7;
                    @Inject(method = "value", at = @At("RETURN"), cancellable = true)
                    private void value(CallbackInfoReturnable<Integer> result) {
                        java.util.function.IntSupplier supplier = this::added;
                        result.setReturnValue(result.getReturnValue() + supplier.getAsInt());
                    }
                    @Unique private int added() { return ++counter + secret + secretMethod(); }
                    @Inject(method = "untouched", at = @At("RETURN"), cancellable = true)
                    private void untouched(CallbackInfoReturnable<Integer> result) {
                        result.setReturnValue(result.getReturnValue() + 10);
                    }
                    @Overwrite public int replaced() { return 91; }
                    @Redirect(method = "redirected", at = @At(value = "INVOKE", target = "Ljava/lang/Math;abs(I)I"))
                    private int redirect(int value) { return 42; }
                    @Inject(method = "<init>", at = @At("RETURN"))
                    private void constructed(CallbackInfo info) { counter += 100; }
                }
                """);
        List<String> compilerArgs = new ArrayList<>(List.of("-proc:none", "-classpath", System.getProperty("java.class.path"), "-d", directory.toString()));
        for (var entry : sources.entrySet()) {
            Path file = directory.resolve(entry.getKey());
            Files.createDirectories(file.getParent());
            Files.writeString(file, entry.getValue());
            compilerArgs.add(file.toString());
        }
        if (ToolProvider.getSystemJavaCompiler().run(null, System.out, System.err, compilerArgs.toArray(String[]::new)) != 0) {
            throw new AssertionError("Fixture compilation failed");
        }
        for (String file : sources.keySet()) {
            String name = file.substring(0, file.length() - 5);
            loader.bytecode.put(name.replace('/', '.'), Files.readAllBytes(directory.resolve(name + ".class")));
        }
        IClassBytecodeProvider provider = (IClassBytecodeProvider) Proxy.newProxyInstance(loader.getParent(), new Class[]{IClassBytecodeProvider.class}, (proxy, method, arguments) -> {
            String name = ((String) arguments[0]).replace('/', '.');
            byte[] bytes = loader.bytecode.get(name);
            if (bytes == null) {
                try (InputStream input = loader.getResourceAsStream(name.replace('.', '/') + ".class")) {
                    if (input == null) {
                        throw new ClassNotFoundException(name);
                    }
                    bytes = input.readAllBytes();
                }
            }
            ClassNode node = new ClassNode();
            new ClassReader(bytes).accept(node, 0);
            return node;
        });
        IClassProvider classes = (IClassProvider) Proxy.newProxyInstance(loader.getParent(), new Class[]{IClassProvider.class}, (proxy, method, arguments) -> {
            if (method.getName().equals("getClassPath")) {
                return new URL[0];
            }
            return Class.forName((String) arguments[0], arguments.length > 1 && (boolean) arguments[1], loader.getParent());
        });
        ReEntranceLock lock = new ReEntranceLock(1);
        IMixinService service = (IMixinService) Proxy.newProxyInstance(loader.getParent(), new Class[]{IMixinService.class}, (proxy, method, arguments) -> switch (method.getName()) {
            case "getName" -> "Nyx integration fixture";
            case "isValid" -> true;
            case "getInitialPhase" -> MixinEnvironment.Phase.DEFAULT;
            case "getReEntranceLock" -> lock;
            case "getBytecodeProvider" -> provider;
            case "getClassProvider" -> classes;
            case "getPrimaryContainer" -> new ContainerHandleVirtual("nyx-test");
            case "getMixinContainers", "getPlatformAgents" -> List.of();
            case "getSideName" -> "CLIENT";
            case "getLogger" -> new LoggerAdapterConsole((String) arguments[0]);
            case "getResourceAsStream" -> {
                String resource = (String) arguments[0];
                if (resource.equals("nyxclient.mixins.json")) {
                    yield new ByteArrayInputStream("""
                            {"required":true,"minVersion":"0.8","package":"io.github.seraphina.nyx.client.mixins",
                            "compatibilityLevel":"JAVA_17","refmap":"fixture-refmap.json","mixins":["FixtureMixin"],"injectors":{"defaultRequire":1}}
                            """.getBytes(StandardCharsets.UTF_8));
                }
                if (resource.equals("fixture-refmap.json")) {
                    yield new ByteArrayInputStream("""
                            {"mappings":{"io/github/seraphina/nyx/client/mixins/FixtureMixin":{"value":"m_001_()I"}}}
                            """.getBytes(StandardCharsets.UTF_8));
                }
                if (resource.equals("foreign.mixins.json")) {
                    throw new AssertionError("Foreign configuration was read");
                }
                yield loader.getResourceAsStream(resource);
            }
            default -> null;
        });
        Map<Object, Object> properties = new HashMap<>();
        Map<String, IPropertyKey> keys = new HashMap<>();
        IGlobalPropertyService globals = (IGlobalPropertyService) Proxy.newProxyInstance(loader.getParent(), new Class[]{IGlobalPropertyService.class}, (proxy, method, arguments) -> switch (method.getName()) {
            case "resolveKey" -> keys.computeIfAbsent((String) arguments[0], name -> new IPropertyKey() {});
            case "setProperty" -> properties.put(arguments[0], arguments[1]);
            case "getProperty", "getPropertyString" -> properties.getOrDefault(arguments[0], arguments.length > 1 ? arguments[1] : null);
            default -> null;
        });
        MixinService.boot();
        var lookup = MethodHandles.privateLookupIn(MixinService.class, MethodHandles.lookup());
        Object singleton = lookup.findStaticVarHandle(MixinService.class, "instance", MixinService.class).get();
        lookup.findVarHandle(MixinService.class, "service", IMixinService.class).set(singleton, service);
        lookup.findVarHandle(MixinService.class, "propertyService", IGlobalPropertyService.class).set(singleton, globals);
        MixinBootstrap.init();
        MixinEnvironment.getDefaultEnvironment().getRemappers().add((IRemapper) Proxy.newProxyInstance(loader.getParent(), new Class[]{IRemapper.class}, (proxy, method, arguments) -> {
            if (method.getName().equals("mapFieldName")) {
                return arguments[1].equals("secret") ? "f_001_" : arguments[1];
            }
            if (method.getName().equals("mapMethodName")) {
                return arguments[1];
            }
            return arguments[0];
        }));
        if (args.length != 0) {
            for (String name : List.of("MixinConfig", "MixinInfo", "MixinProcessor")) {
                Class.forName("org.spongepowered.asm.mixin.transformer." + name);
            }
            VirtualMachine vm = VirtualMachine.attach(Long.toString(ProcessHandle.current().pid()));
            try {
                vm.loadAgent(args[0]);
                vm.loadAgent(args[0]);
            } finally {
                vm.detach();
            }
        }
        Mixins.addConfiguration("foreign.mixins.json");
        Mixins.addConfiguration("nyxclient.mixins.json");
        Class<?> transformerType = Class.forName("org.spongepowered.asm.mixin.transformer.MixinTransformer");
        loader.transformer = (IMixinTransformer) MethodHandles.privateLookupIn(transformerType, MethodHandles.lookup())
                .findConstructor(transformerType, MethodType.methodType(void.class)).invoke();
        for (String name : List.of("Grandchild", "Child", "Inherited", "Base")) {
            Class<?> type = loader.loadClass("fixture." + name);
            Object instance = type.getConstructor().newInstance();
            int expected = name.equals("Grandchild") ? 119 : name.equals("Child") ? 118 : 117;
            if ((int) type.getMethod("m_001_").invoke(instance) != expected
                    || (int) type.getMethod("m_001_").invoke(instance) != expected + 1
                    || (int) type.getMethod("untouched").invoke(instance) != 14
                    || (int) type.getMethod("replaced").invoke(instance) != 91
                    || (int) type.getMethod("redirected").invoke(instance) != 42) {
                throw new AssertionError("Incorrect inherited mixin behavior: " + name);
            }
            if ((name.equals("Child") || name.equals("Grandchild")) && (int) type.getMethod("m_001_", int.class).invoke(instance, 9) != 9) {
                throw new AssertionError("Unrelated overload was transformed");
            }
            if (!name.equals("Base") && type.getDeclaredFields().length != 0) {
                throw new AssertionError("Duplicated inherited field state: " + name);
            }
        }
        System.out.println("PASS: foreign configuration blocked, child-first loading, inheritance, remapping, overloads, shared state, private shadows, method references, constructors, redirect and overwrite");
    }

    @Override
    protected Class<?> findClass(String name) throws ClassNotFoundException {
        byte[] bytes = this.bytecode.get(name);
        if (bytes == null || !name.startsWith("fixture.")) {
            throw new ClassNotFoundException(name);
        }
        bytes = this.transformer.transformClassBytes(name, name, bytes);
        return defineClass(name, bytes, 0, bytes.length);
    }
}
