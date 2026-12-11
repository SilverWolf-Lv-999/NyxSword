package io.github.seraphina.nyx.sys.utility;

import com.sun.jna.Function;
import com.sun.jna.Pointer;

import java.io.File;
import java.io.InputStream;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.jar.Attributes;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;
import java.util.jar.Manifest;

public class SysUtility {
    public static synchronized void restartJVM() {
        if ("1".equals(System.getProperty("nyx-boot")) || "1".equals(System.getProperty("nyx-restarting"))) {
            return;
        }
        if (!System.getProperty("os.name").startsWith("Windows")) {
            throw new UnsupportedOperationException("JVM restart requires Windows");
        }

        try {
            MethodHandles.Lookup lookup = MethodHandles.publicLookup();
            Function function = (Function) lookup.findStatic(Function.class, "getFunction",
                    MethodType.methodType(Function.class, String.class, String.class)).invoke("kernel32", "GetCommandLineW");
            Pointer pointer = (Pointer) lookup.findVirtual(Function.class, "invokePointer",
                    MethodType.methodType(Pointer.class, Object[].class)).invoke(function, new Object[0]);
            String commandLine = (String) lookup.findVirtual(Pointer.class, "getWideString",
                    MethodType.methodType(String.class, long.class)).invoke(pointer, 0L);

            Path directory = Files.createTempDirectory("nyx-restart-");
            Path agent = Path.of(SysUtility.class.getProtectionDomain().getCodeSource().getLocation().toURI());
            if (agent.getFileSystem().provider().getScheme().equals("union")) {
                agent = (Path) lookup.findVirtual(agent.getFileSystem().getClass(), "getPrimaryPath",
                        MethodType.methodType(Path.class)).invoke(agent.getFileSystem());
            }
            boolean generatedAgent = Files.isDirectory(agent);
            if (generatedAgent) {
                agent = directory.resolve("nyx-agent.jar");
                Manifest manifest = new Manifest();
                Attributes attributes = manifest.getMainAttributes();
                attributes.putValue("Manifest-Version", "1.0");
                attributes.putValue("Premain-Class", "io.github.seraphina.nyx.sys.agent.NyxMain");
                attributes.putValue("Agent-Class", "io.github.seraphina.nyx.sys.agent.NyxMain");
                attributes.putValue("Can-Redefine-Classes", "true");
                attributes.putValue("Can-Retransform-Classes", "true");
                try (JarOutputStream output = new JarOutputStream(Files.newOutputStream(agent), manifest)) {
                    for (String name : List.of("io/github/seraphina/nyx/Boot.class", "io/github/seraphina/nyx/sys/agent/NyxMain.class", "nyx/agent-runtime.jar")) {
                        try (InputStream input = SysUtility.class.getResourceAsStream("/" + name)) {
                            if (input == null) {
                                throw new IllegalStateException("Missing agent entry: " + name);
                            }
                            output.putNextEntry(new JarEntry(name));
                            input.transferTo(output);
                            output.closeEntry();
                        }
                    }
                }
            }

            Map<String, String> environment = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
            environment.putAll(System.getenv());
            List<String> arguments = JvmArgumentUtility.restartArguments(commandLine, environment,
                    "-javaagent:" + agent.toAbsolutePath() + "=" + ProcessHandle.current().pid());
            Path argumentFile = directory.resolve("restart.args");
            Files.write(argumentFile, arguments.stream().map(argument -> "\"" + argument
                    .replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n")
                    .replace("\r", "\\r").replace("\t", "\\t").replace("\f", "\\f") + "\"").toList(),
                    Charset.forName(System.getProperty("native.encoding", Charset.defaultCharset().name())));
            environment.keySet().removeIf(name -> name.equalsIgnoreCase("JAVA_TOOL_OPTIONS")
                    || name.equalsIgnoreCase("JDK_JAVA_OPTIONS") || name.equalsIgnoreCase("_JAVA_OPTIONS"));
            StringBuilder environmentScript = new StringBuilder();
            environment.forEach((name, value) -> environmentScript.append("    '").append(name.replace("'", "''"))
                    .append("' = '").append(value.replace("'", "''")).append("'\n"));
            Path scriptFile = directory.resolve("restart.ps1");
            try (InputStream input = SysUtility.class.getResourceAsStream("/nyx/restart.ps1")) {
                if (input == null) {
                    throw new IllegalStateException("Missing PowerShell restart script");
                }
                String script = new String(input.readAllBytes(), StandardCharsets.UTF_8)
                        .replace("__NYX_JAVA__", ProcessHandle.current().info().command().orElseThrow().replace("'", "''"))
                        .replace("__NYX_PID__", Long.toString(ProcessHandle.current().pid()))
                        .replace("__NYX_AGENT__", generatedAgent ? "nyx-agent.jar" : "")
                        .replace("__NYX_ENVIRONMENT__", environmentScript);
                Files.writeString(scriptFile, "\ufeff" + script, StandardCharsets.UTF_8);
            }

            ProcessBuilder builder = new ProcessBuilder(Path.of(System.getenv("SystemRoot"), "System32", "WindowsPowerShell", "v1.0", "powershell.exe").toString(),
                    "-NoProfile", "-NonInteractive", "-ExecutionPolicy", "Bypass", "-WindowStyle", "Hidden", "-File", scriptFile.toString())
                    .redirectInput(ProcessBuilder.Redirect.from(new File("NUL")))
                    .redirectErrorStream(true)
                    .redirectOutput(directory.resolve("powershell.log").toFile());
            System.setProperty("nyx-restarting", "1");
            System.out.println("[Nyx] Restarting JVM " + ProcessHandle.current().pid() + "; log: " + directory.resolve("restart.log"));
            builder.start();
        } catch (Throwable throwable) {
            System.clearProperty("nyx-restarting");
            throw new IllegalStateException("Failed to restart JVM with the Nyx agent", throwable);
        }
    }
}
