package io.github.seraphina.nyx.sys.agent.asm.trans;

import io.github.seraphina.nyx.sys.agent.asm.AgentTransformer;
import io.github.seraphina.nyx.sys.agent.asm.ann.AutoRegister;
import io.github.seraphina.nyx.sys.agent.asm.utility.BytecodeUtility;
import io.github.seraphina.nyx.sys.agent.bootstrap.utility.ClassLoaderUtility;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.FrameNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.LabelNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.VarInsnNode;

import java.io.IOException;
import java.io.InputStream;
import java.security.ProtectionDomain;
import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;

@AutoRegister(canRedfine = true, canRetrans = true)
public final class ClassLoaderTransformer implements AgentTransformer, Opcodes {
    private static final String HOOK = "io/github/seraphina/nyx/sys/agent/bootstrap/utility/ClassLoaderUtility";
    private final Map<ClassLoader, Map<String, Boolean>> hierarchy = new WeakHashMap<>();

    @Override
    public boolean targets(Class<?> type) {
        return ClassLoader.class.isAssignableFrom(type) || type == Package.class;
    }

    private boolean isLoader(ClassLoader loader, String name) throws IOException {
        if (name == null || name.equals("java/lang/Object")) {
            return false;
        }
        if (name.equals("java/lang/ClassLoader")) {
            return true;
        }
        Boolean result;
        synchronized (this) {
            result = this.hierarchy.computeIfAbsent(loader, key -> new HashMap<>()).get(name);
        }
        if (result != null) {
            return result;
        }
        try (InputStream input = loader == null ? ClassLoader.getSystemResourceAsStream(name + ".class")
                : loader.getResourceAsStream(name + ".class")) {
            if (input == null) {
                return false;
            }
            result = isLoader(loader, new ClassReader(input).getSuperName());
            synchronized (this) {
                this.hierarchy.get(loader).put(name, result);
            }
            return result;
        }
    }

    @Override
    public byte[] transform(Module module, ClassLoader loader, String className, Class<?> classBeingRedefined,
                            ProtectionDomain protectionDomain, byte[] classfileBuffer) {
        if (className == null || className.startsWith("io/github/seraphina/nyx/sys/agent/")
                || className.startsWith("org/objectweb/asm/")) {
            return null;
        }
        int slash = className.lastIndexOf('/');
        ClassLoaderUtility.register(loader, slash < 0 ? "" : className.substring(0, slash).replace('/', '.'));
        try {
            ClassReader reader = new ClassReader(classfileBuffer);
            boolean classLoader = classBeingRedefined != null ? ClassLoader.class.isAssignableFrom(classBeingRedefined)
                    : className.equals("java/lang/ClassLoader") || isLoader(loader, reader.getSuperName());
            synchronized (this) {
                this.hierarchy.computeIfAbsent(loader, key -> new HashMap<>()).put(className, classLoader);
            }
            if (!classLoader && !className.equals("java/lang/Package")) {
                return null;
            }
            ClassNode node = new ClassNode();
            reader.accept(node, ClassReader.EXPAND_FRAMES);
            boolean changed = false;
            for (var method : node.methods) {
                if ((method.access & (ACC_NATIVE | ACC_ABSTRACT)) != 0) {
                    continue;
                }
                boolean removeCheck = className.equals("java/lang/ClassLoader") &&
                        (method.name.equals("checkCerts") || method.name.equals("checkPackageAccess")
                                || method.name.equals("checkClassLoaderPermission"));
                boolean removeSealing = method.name.equals("isSealed") &&
                        (className.equals("java/lang/Package") || className.equals("java/net/URLClassLoader"));
                boolean openResources = method.name.equals("isOpen") && method.desc.equals("(Ljava/lang/module/ModuleReference;Ljava/lang/String;)Z")
                        && (className.equals("jdk/internal/loader/Loader") || className.equals("jdk/internal/loader/BuiltinClassLoader"));
                if (removeCheck || removeSealing || openResources) {
                    method.instructions.clear();
                    method.tryCatchBlocks.clear();
                    method.localVariables = null;
                    method.visibleLocalVariableAnnotations = null;
                    method.invisibleLocalVariableAnnotations = null;
                    if (removeSealing || openResources) {
                        method.instructions.add(new InsnNode(openResources ? ICONST_1 : ICONST_0));
                    }
                    method.instructions.add(new InsnNode(removeSealing || openResources ? IRETURN : RETURN));
                    changed = true;
                    continue;
                }
                if ((method.access & ACC_STATIC) != 0) {
                    continue;
                }
                String hook = null;
                String result = null;
                int nameIndex = 1;
                if ((method.name.equals("loadClass") || method.name.equals("findClass")) &&
                        (method.desc.equals("(Ljava/lang/String;)Ljava/lang/Class;")
                                || method.desc.equals("(Ljava/lang/String;Z)Ljava/lang/Class;")
                                || method.desc.equals("(Ljava/lang/String;Ljava/lang/String;)Ljava/lang/Class;"))) {
                    hook = "classOrFind";
                    result = "Ljava/lang/Class;";
                    nameIndex = method.desc.startsWith("(Ljava/lang/String;Ljava/lang/String;") ? 2 : 1;
                } else if ((method.name.equals("getResource") || method.name.equals("findResource")) &&
                        (method.desc.equals("(Ljava/lang/String;)Ljava/net/URL;")
                                || method.desc.equals("(Ljava/lang/String;Ljava/lang/String;)Ljava/net/URL;"))) {
                    hook = "resourceOrFind";
                    result = "Ljava/net/URL;";
                    nameIndex = method.desc.startsWith("(Ljava/lang/String;Ljava/lang/String;") ? 2 : 1;
                } else if ((method.name.equals("getResources") || method.name.equals("findResources")) &&
                        method.desc.equals("(Ljava/lang/String;)Ljava/util/Enumeration;")) {
                    hook = "resourcesOrFind";
                    result = "Ljava/util/Enumeration;";
                }
                for (var instruction : method.instructions.toArray()) {
                    if (hook != null && instruction.getOpcode() == ARETURN) {
                        InsnList call = new InsnList();
                        call.add(new VarInsnNode(ALOAD, 0));
                        call.add(new VarInsnNode(ALOAD, nameIndex));
                        call.add(new MethodInsnNode(INVOKESTATIC, HOOK, hook,
                                "(" + result + "Ljava/lang/ClassLoader;Ljava/lang/String;)" + result, false));
                        method.instructions.insertBefore(instruction, call);
                        changed = true;
                    } else if (className.equals("java/lang/ClassLoader") && method.name.equals("<init>")
                            && instruction.getOpcode() == RETURN) {
                        InsnList call = new InsnList();
                        call.add(new VarInsnNode(ALOAD, 0));
                        call.add(new MethodInsnNode(INVOKESTATIC, HOOK, "register", "(Ljava/lang/ClassLoader;)V", false));
                        method.instructions.insertBefore(instruction, call);
                        changed = true;
                    }
                }
                if ("classOrFind".equals(hook)) {
                    BytecodeUtility.addFallback(method, className, nameIndex, false);
                    if (method.name.equals("loadClass") && nameIndex == 1) {
                        LabelNode original = new LabelNode();
                        InsnList bootstrap = new InsnList();
                        bootstrap.add(new VarInsnNode(ALOAD, 1));
                        bootstrap.add(new LdcInsnNode("io.github.seraphina.nyx.sys.agent.bootstrap."));
                        bootstrap.add(new MethodInsnNode(INVOKEVIRTUAL, "java/lang/String", "startsWith", "(Ljava/lang/String;)Z", false));
                        bootstrap.add(new JumpInsnNode(IFEQ, original));
                        bootstrap.add(new VarInsnNode(ALOAD, 1));
                        bootstrap.add(new InsnNode(ICONST_0));
                        bootstrap.add(new InsnNode(ACONST_NULL));
                        bootstrap.add(new MethodInsnNode(INVOKESTATIC, "java/lang/Class", "forName", "(Ljava/lang/String;ZLjava/lang/ClassLoader;)Ljava/lang/Class;", false));
                        bootstrap.add(new InsnNode(ARETURN));
                        bootstrap.add(original);
                        Object[] locals = method.desc.contains(";Z)") ? new Object[]{className, "java/lang/String", INTEGER}
                                : new Object[]{className, "java/lang/String"};
                        bootstrap.add(new FrameNode(F_NEW, locals.length, locals, 0, new Object[0]));
                        method.instructions.insert(bootstrap);
                    }
                    changed = true;
                } else if (className.equals("cpw/mods/cl/ModuleClassLoader") && method.name.equals("getMaybeTransformedClassBytes")
                        && method.desc.equals("(Ljava/lang/String;Ljava/lang/String;)[B")) {
                    BytecodeUtility.addFallback(method, className, 1, true);
                    changed = true;
                }
            }
            if (!changed) {
                return null;
            }
            ClassWriter writer = new ClassWriter(reader, ClassWriter.COMPUTE_MAXS);
            node.accept(writer);
            return writer.toByteArray();
        } catch (Exception exception) {
            throw new IllegalStateException("Failed to transform class loader " + className, exception);
        }
    }
}
