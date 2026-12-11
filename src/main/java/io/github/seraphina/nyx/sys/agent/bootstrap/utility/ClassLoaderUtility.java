package io.github.seraphina.nyx.sys.agent.bootstrap.utility;

import java.io.IOException;
import java.io.InputStream;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.ref.WeakReference;
import java.net.URL;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Enumeration;
import java.util.HashSet;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

public final class ClassLoaderUtility {
    private static final Map<ClassLoader, WeakReference<ClassLoader>> REGISTERED_LOADERS = new WeakHashMap<>();
    private static final List<WeakReference<ClassLoader>> LOADERS = new CopyOnWriteArrayList<>();
    private static final Map<String, List<WeakReference<ClassLoader>>> PACKAGES = new ConcurrentHashMap<>();
    private static final ThreadLocal<Set<String>> RESOLVING = ThreadLocal.withInitial(HashSet::new);
    private static final ThreadLocal<Map<String, Map<ClassLoader, Integer>>> LOADING = ThreadLocal.withInitial(HashMap::new);

    public static void enter(ClassLoader loader, String name) {
        Map<ClassLoader, Integer> active = LOADING.get().computeIfAbsent(name, key -> new IdentityHashMap<>());
        active.put(loader, active.getOrDefault(loader, 0) + 1);
    }

    public static void exit(ClassLoader loader, String name) {
        Map<String, Map<ClassLoader, Integer>> loading = LOADING.get();
        Map<ClassLoader, Integer> active = loading.get(name);
        int count = active.get(loader) - 1;
        if (count == 0) {
            active.remove(loader);
        } else {
            active.put(loader, count);
        }
        if (active.isEmpty()) {
            loading.remove(name);
        }
        if (loading.isEmpty()) {
            LOADING.remove();
        }
    }

    public static Class<?> finish(Class<?> result, ClassLoader loader, String name) {
        exit(loader, name);
        return result;
    }

    public static void register(ClassLoader loader) {
        register(loader, null);
    }

    public static synchronized void register(ClassLoader loader, String packageName) {
        if (loader == null || "nyx-agent".equals(loader.getName())) {
            return;
        }
        WeakReference<ClassLoader> reference = REGISTERED_LOADERS.get(loader);
        if (reference == null) {
            reference = new WeakReference<>(loader);
            REGISTERED_LOADERS.put(loader, reference);
            LOADERS.removeIf(item -> item.get() == null);
            LOADERS.add(reference);
        }
        if (packageName != null) {
            List<WeakReference<ClassLoader>> owners = PACKAGES.computeIfAbsent(packageName, key -> new CopyOnWriteArrayList<>());
            if (!owners.contains(reference)) {
                owners.removeIf(item -> item.get() == null);
                owners.add(reference);
            }
        }
    }

    private static List<ClassLoader> candidates(ClassLoader requester, String packageName) {
        List<ClassLoader> result = new ArrayList<>();
        for (WeakReference<ClassLoader> item : PACKAGES.getOrDefault(packageName, List.of())) {
            ClassLoader loader = item.get();
            if (loader != null && loader != requester) {
                result.add(loader);
            }
        }
        for (WeakReference<ClassLoader> item : LOADERS) {
            ClassLoader loader = item.get();
            if (loader != null && loader != requester && !result.contains(loader)) {
                result.add(loader);
            }
        }
        return result;
    }

    public static Class<?> findClass(ClassLoader requester, String name) {
        String key = "class:" + name;
        Set<String> resolving = RESOLVING.get();
        if (!resolving.add(key)) {
            return null;
        }
        try {
            for (ClassLoader loader : candidates(requester, name.substring(0, Math.max(0, name.lastIndexOf('.'))))) {
                Map<ClassLoader, Integer> active = LOADING.get().get(name);
                if (active != null && active.containsKey(loader)) {
                    continue;
                }
                try {
                    return Class.forName(name, false, loader);
                } catch (ClassNotFoundException | SecurityException ignored) {
                }
            }
            return null;
        } finally {
            resolving.remove(key);
            if (resolving.isEmpty()) {
                RESOLVING.remove();
            }
        }
    }

    public static Class<?> classOrFind(Class<?> result, ClassLoader requester, String name) {
        return result == null ? findClass(requester, name) : result;
    }

    public static URL resourceOrFind(URL result, ClassLoader requester, String name) {
        if (result != null) {
            return result;
        }
        String key = "resource:" + name;
        Set<String> resolving = RESOLVING.get();
        if (!resolving.add(key)) {
            return null;
        }
        try {
            String packageName = name.substring(0, Math.max(0, name.lastIndexOf('/'))).replace('/', '.');
            for (ClassLoader loader : candidates(requester, packageName)) {
                URL resource = loader.getResource(name);
                if (resource != null) {
                    return resource;
                }
            }
            return null;
        } finally {
            resolving.remove(key);
            if (resolving.isEmpty()) {
                RESOLVING.remove();
            }
        }
    }

    public static Enumeration<URL> resourcesOrFind(Enumeration<URL> result, ClassLoader requester, String name) throws IOException {
        if (result.hasMoreElements()) {
            return result;
        }
        String key = "resources:" + name;
        Set<String> resolving = RESOLVING.get();
        if (!resolving.add(key)) {
            return result;
        }
        try {
            List<URL> resources = new ArrayList<>();
            String packageName = name.substring(0, Math.max(0, name.lastIndexOf('/'))).replace('/', '.');
            for (ClassLoader loader : candidates(requester, packageName)) {
                Enumeration<URL> found = loader.getResources(name);
                while (found.hasMoreElements()) {
                    URL resource = found.nextElement();
                    if (!resources.contains(resource)) {
                        resources.add(resource);
                    }
                }
            }
            return Collections.enumeration(resources);
        } finally {
            resolving.remove(key);
            if (resolving.isEmpty()) {
                RESOLVING.remove();
            }
        }
    }

    public static byte[] findClassBytes(ClassLoader requester, String name, String context) {
        URL resource = resourceOrFind(null, requester, name.replace('.', '/') + ".class");
        if (resource == null) {
            return null;
        }
        try (InputStream input = resource.openStream()) {
            byte[] bytes = input.readAllBytes();
            Class<?> owner = requester.getClass();
            while (owner != null && !owner.getName().equals("cpw.mods.cl.ModuleClassLoader")) {
                owner = owner.getSuperclass();
            }
            if (owner != null) {
                return (byte[]) MethodHandles.privateLookupIn(owner, MethodHandles.lookup()).findVirtual(owner,
                        "maybeTransformClassBytes", MethodType.methodType(byte[].class, byte[].class, String.class, String.class))
                        .invoke(requester, bytes, name, context);
            }
            return bytes;
        } catch (Throwable throwable) {
            throw new IllegalStateException("Failed to read class bytes for " + name, throwable);
        }
    }
}
