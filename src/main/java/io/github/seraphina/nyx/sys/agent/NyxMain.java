package io.github.seraphina.nyx.sys.agent;

import io.github.seraphina.nyx.Boot;
import java.io.InputStream;
import java.lang.instrument.Instrumentation;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.jar.JarOutputStream;

public final class NyxMain {
    private static URLClassLoader runtimeLoader;
    private static JarFile bootstrapJar;

    public static void premain(String arguments, Instrumentation instrumentation) {
        initialize(instrumentation);
        if (arguments != null && !arguments.isBlank()) {
            Boot.main(new String[]{arguments});
        }
    }

    public static void agentmain(String arguments, Instrumentation instrumentation) {
        initialize(instrumentation);
    }

    private static synchronized void initialize(Instrumentation instrumentation) {
        if (runtimeLoader != null) {
            return;
        }
        try {
            Path directory = Files.createTempDirectory("nyx-agent-");
            directory.toFile().deleteOnExit();
            Path runtime = directory.resolve("runtime.jar");
            runtime.toFile().deleteOnExit();
            try (InputStream input = NyxMain.class.getResourceAsStream("/nyx/agent-runtime.jar")) {
                if (input == null) {
                    throw new IllegalStateException("Missing /nyx/agent-runtime.jar");
                }
                Files.copy(input, runtime);
            }
            Path bootstrap = directory.resolve("bootstrap.jar");
            bootstrap.toFile().deleteOnExit();
            try (JarFile source = new JarFile(runtime.toFile());
                 JarOutputStream output = new JarOutputStream(Files.newOutputStream(bootstrap))) {
                var entries = source.entries();
                while (entries.hasMoreElements()) {
                    JarEntry entry = entries.nextElement();
                    if (entry.getName().startsWith("io/github/seraphina/nyx/sys/agent/bootstrap/") && !entry.isDirectory()) {
                        output.putNextEntry(new JarEntry(entry.getName()));
                        try (InputStream input = source.getInputStream(entry)) {
                            input.transferTo(output);
                        }
                        output.closeEntry();
                    }
                }
            }
            bootstrapJar = new JarFile(bootstrap.toFile());
            instrumentation.appendToBootstrapClassLoaderSearch(bootstrapJar);
            URLClassLoader loader = new URLClassLoader("nyx-agent", new URL[]{runtime.toUri().toURL()}, ClassLoader.getPlatformClassLoader());
            Class<?> registry = Class.forName("io.github.seraphina.nyx.sys.agent.registry.AutoRegisterRegistry", true, loader);
            MethodHandles.publicLookup().findStatic(registry, "register", MethodType.methodType(void.class, Instrumentation.class))
                    .invokeExact(instrumentation);
            runtimeLoader = loader;
            System.setProperty("nyx-boot", "1");
        } catch (Throwable throwable) {
            throw new IllegalStateException("Failed to initialize the Nyx agent", throwable);
        }
    }
}
