package io.github.seraphina.nyx;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;

public class Boot {
    public static void main(String[] args) {
        if (args.length != 1 || args[0] == null) {
            throw new IllegalArgumentException("Expected the previous JVM PID");
        }
        long pid = Long.parseLong(args[0]);
        if (pid <= 0 || pid == ProcessHandle.current().pid()) {
            throw new IllegalArgumentException("Invalid previous JVM PID: " + pid);
        }
        System.setProperty("nyx-boot", "1");
        System.out.println("[Nyx] JVM " + ProcessHandle.current().pid() + " replacing JVM " + pid);
        String signal = System.getProperty("nyx.restart.signal");
        if (signal != null) {
            try {
                Files.writeString(Path.of(signal), Long.toString(ProcessHandle.current().pid()));
            } catch (IOException exception) {
                throw new IllegalStateException("Failed to signal the previous JVM launcher", exception);
            }
        }
        ProcessHandle.of(pid).ifPresent(process -> {
            if (process.isAlive() && !process.destroyForcibly() && signal == null) {
                throw new IllegalStateException("Failed to terminate previous JVM: " + pid);
            }
            process.onExit().orTimeout(30, TimeUnit.SECONDS).join();
        });
        System.out.println("[Nyx] Previous JVM " + pid + " terminated");
    }
}
