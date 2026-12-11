package io.github.seraphina.nyx.sys.agent;

import io.github.seraphina.nyx.agentfixture.RestrictiveClassLoader;
import com.sun.tools.attach.VirtualMachine;

import javax.tools.ToolProvider;
import javax.script.ScriptEngineManager;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.module.Configuration;
import java.lang.module.ModuleFinder;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;
import java.util.jar.Manifest;

public final class AgentIntegrationTest {
    public static void main(String[] args) throws Throwable {
        if (args.length != 0) {
            Class.forName("io.github.seraphina.nyx.agentfixture.RestrictiveClassLoader");
            Class.forName("cpw.mods.cl.ModuleClassLoader");
            VirtualMachine vm = VirtualMachine.attach(Long.toString(ProcessHandle.current().pid()));
            try {
                vm.loadAgent(args[0]);
                vm.loadAgent(args[0]);
            } finally {
                vm.detach();
            }
        }
        MethodHandles.Lookup stringLookup = MethodHandles.privateLookupIn(String.class, MethodHandles.lookup());
        stringLookup.findVarHandle(String.class, "value", byte[].class).get("nyx");
        if (!String.class.getModule().isOpen("java.lang") || !String.class.getModule().isExported("jdk.internal.misc")) {
            throw new AssertionError("JDK packages are not globally open and exported");
        }
        ClassLoader restrictive = new RestrictiveClassLoader();
        Class<?> fixture = restrictive.loadClass("io.github.seraphina.nyx.agentfixture.LoaderFixture");
        if (fixture.getClassLoader() != AgentIntegrationTest.class.getClassLoader()
                || System.getProperty("nyx.fixture.initialized") != null) {
            throw new AssertionError("Class identity or initialization changed");
        }
        for (int index = 0; index < 20; index++) {
            try {
                restrictive.loadClass("missing.nyx.Type");
                throw new AssertionError("Missing class resolved");
            } catch (ClassNotFoundException expected) {
            }
        }
        if (restrictive.getResource("io/github/seraphina/nyx/agentfixture/LoaderFixture.class") == null
                || !restrictive.getResources("io/github/seraphina/nyx/agentfixture/LoaderFixture.class").hasMoreElements()) {
            throw new AssertionError("Cross-loader resources unavailable");
        }
        Path directory = Files.createTempDirectory(Path.of("build"), "agent-test-");
        Map<String, String> sources = Map.of(
                "nyx.hidden/module-info.java", "module nyx.hidden {}",
                "nyx.hidden/nyx/secret/Hidden.java", "package nyx.secret; public class Hidden { private static String secret() { return \"opened\"; } public static String visible() { return secret(); } }",
                "nyx.hidden/nyx/secret/Companion.java", "package nyx.secret; public class Companion {}",
                "nyx.consumer/module-info.java", "module nyx.consumer {}",
                "nyx.consumer/nyx/consumer/Consumer.java", "package nyx.consumer; public class Consumer { public static String call() { return nyx.secret.Hidden.visible(); } }");
        for (var entry : sources.entrySet()) {
            Path file = directory.resolve("src").resolve(entry.getKey());
            Files.createDirectories(file.getParent());
            Files.writeString(file, entry.getValue());
        }
        Path modules = directory.resolve("modules");
        int result = ToolProvider.getSystemJavaCompiler().run(null, System.out, System.err,
                "-proc:none", "--module-source-path", directory.resolve("src").toString(), "-d", modules.toString(),
                "--add-reads", "nyx.consumer=nyx.hidden", "--add-exports", "nyx.hidden/nyx.secret=nyx.consumer",
                "-m", "nyx.hidden,nyx.consumer");
        if (result != 0) {
            throw new AssertionError("Fixture compilation failed: " + result);
        }
        Files.writeString(modules.resolve("nyx.hidden/nyx/secret/resource.txt"), "resource");
        ModuleFinder finder = ModuleFinder.of(modules);
        Configuration configuration = ModuleLayer.boot().configuration().resolve(finder, ModuleFinder.of(), Set.of("nyx.hidden", "nyx.consumer"));
        ModuleLayer layer = ModuleLayer.boot().defineModulesWithManyLoaders(configuration, ClassLoader.getPlatformClassLoader());
        Module hidden = layer.findModule("nyx.hidden").orElseThrow();
        Module consumer = layer.findModule("nyx.consumer").orElseThrow();
        if (!consumer.canRead(hidden) || !hidden.isOpen("nyx.secret") || !hidden.isExported("nyx.secret")) {
            throw new AssertionError("New module graph was not opened");
        }
        Class<?> hiddenType = Class.forName(hidden, "nyx.secret.Hidden");
        String secret = (String) MethodHandles.privateLookupIn(hiddenType, MethodHandles.lookup())
                .findStatic(hiddenType, "secret", MethodType.methodType(String.class)).invokeExact();
        Class<?> consumerType = Class.forName(consumer, "nyx.consumer.Consumer");
        String call = (String) MethodHandles.publicLookup().findStatic(consumerType, "call", MethodType.methodType(String.class)).invokeExact();
        if (!secret.equals("opened") || !call.equals("opened")) {
            throw new AssertionError("Private access or bytecode linkage failed");
        }
        if (consumer.getClassLoader().getResource("nyx/secret/resource.txt") == null) {
            throw new AssertionError("Unexported module resource unavailable");
        }
        Class<?> moduleLoader = Class.forName("cpw.mods.cl.ModuleClassLoader");
        ClassLoader cpwLoader = (ClassLoader) MethodHandles.publicLookup().findConstructor(moduleLoader,
                MethodType.methodType(void.class, String.class, Configuration.class, List.class))
                .invoke("NYX-TEST", Configuration.empty(), List.of(layer));
        if (cpwLoader.loadClass("nyx.secret.Hidden") != hiddenType) {
            throw new AssertionError("cpw fallback class identity mismatch");
        }
        byte[] bytes = (byte[]) MethodHandles.privateLookupIn(moduleLoader, MethodHandles.lookup()).findVirtual(moduleLoader,
                "getMaybeTransformedClassBytes", MethodType.methodType(byte[].class, String.class, String.class))
                .invoke(cpwLoader, "nyx.secret.Hidden", "test");
        if (bytes.length < 4 || bytes[0] != (byte) 0xCA) {
            throw new AssertionError("cpw bytecode lookup failed");
        }
        URL[] jars = new URL[2];
        int jarIndex = 0;
        for (String name : List.of("Hidden", "Companion")) {
            Path jar = directory.resolve(name + ".jar");
            Manifest manifest = new Manifest();
            manifest.getMainAttributes().putValue("Manifest-Version", "1.0");
            manifest.getMainAttributes().putValue("Sealed", "true");
            try (JarOutputStream output = new JarOutputStream(Files.newOutputStream(jar), manifest)) {
                output.putNextEntry(new JarEntry("nyx/secret/" + name + ".class"));
                Files.copy(modules.resolve("nyx.hidden/nyx/secret/" + name + ".class"), output);
                output.closeEntry();
            }
            jars[jarIndex++] = jar.toUri().toURL();
        }
        try (URLClassLoader sealedLoader = new URLClassLoader(jars, null)) {
            var find = MethodHandles.privateLookupIn(URLClassLoader.class, MethodHandles.lookup())
                    .findVirtual(URLClassLoader.class, "findClass", MethodType.methodType(Class.class, String.class));
            Class<?> first = (Class<?>) find.invoke(sealedLoader, "nyx.secret.Hidden");
            Class<?> second = (Class<?>) find.invoke(sealedLoader, "nyx.secret.Companion");
            if (first.getClassLoader() != sealedLoader || second.getClassLoader() != sealedLoader || first.getPackage().isSealed()) {
                throw new AssertionError("Sealed jars did not load into the same package");
            }
        }
        try (URLClassLoader laterLoader = new URLClassLoader(new URL[0], null)) {
            if (!hidden.isOpen("nyx.secret", laterLoader.getUnnamedModule()) || !consumer.canRead(laterLoader.getUnnamedModule())) {
                throw new AssertionError("Future unnamed modules are restricted");
            }
        }
        var engine = new ScriptEngineManager().getEngineByName("nashorn");
        if (engine == null || ((Number) engine.eval("var total=0; for(var i=0;i<50;i++) total+=i; total;")).intValue() != 1225) {
            throw new AssertionError("Nashorn generated class loading failed");
        }
        System.out.println("PASS: module graph, private handles, JVM linkage, custom/cpw loaders, resources, missing classes, class identity, lazy initialization, sealed jars and Nashorn generation");
    }
}
