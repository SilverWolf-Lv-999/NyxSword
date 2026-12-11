package io.github.seraphina.nyx.sys.agent.registry;

import java.lang.instrument.ClassFileTransformer;
import java.security.ProtectionDomain;

public final class TransformerRegistration implements ClassFileTransformer {
    private final ClassFileTransformer transformer;
    private volatile Throwable failure;

    public TransformerRegistration(ClassFileTransformer transformer) {
        this.transformer = transformer;
    }

    public Throwable failure() {
        return this.failure;
    }

    @Override
    public byte[] transform(Module module, ClassLoader loader, String className, Class<?> classBeingRedefined,
                            ProtectionDomain protectionDomain, byte[] classfileBuffer) {
        try {
            return this.transformer.transform(module, loader, className, classBeingRedefined, protectionDomain, classfileBuffer);
        } catch (Throwable throwable) {
            this.failure = throwable;
            System.err.println("[Nyx] Transformer failed for " + className);
            throwable.printStackTrace(System.err);
            return null;
        }
    }
}
