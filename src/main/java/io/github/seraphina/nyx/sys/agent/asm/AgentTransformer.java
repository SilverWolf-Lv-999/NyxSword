package io.github.seraphina.nyx.sys.agent.asm;

import java.lang.instrument.ClassFileTransformer;

public interface AgentTransformer extends ClassFileTransformer {
    boolean targets(Class<?> type);
}
