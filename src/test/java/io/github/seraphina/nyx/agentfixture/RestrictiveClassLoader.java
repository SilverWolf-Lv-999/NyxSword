package io.github.seraphina.nyx.agentfixture;

public final class RestrictiveClassLoader extends ClassLoader {
    public RestrictiveClassLoader() {
        super(null);
    }

    @Override
    protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
        if (name.startsWith("io.github.seraphina.nyx.agentfixture.")) {
            throw new SecurityException(name);
        }
        return super.loadClass(name, resolve);
    }
}
