package io.github.seraphina.nyx.sys.agent;

import io.github.seraphina.nyx.Boot;

import java.lang.instrument.Instrumentation;

public final class NyxMain {
    public static void premain(String arguments, Instrumentation instrumentation) {
        Boot.main(new String[]{arguments});
    }

    public static void agentmain(String arguments, Instrumentation instrumentation) {
        Boot.main(new String[]{arguments});
    }
}
