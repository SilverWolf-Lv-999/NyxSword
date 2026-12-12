package io.github.seraphina.nyx.sys.agent.asm.trans;

import io.github.seraphina.nyx.sys.agent.asm.AgentTransformer;
import io.github.seraphina.nyx.sys.agent.asm.ann.AutoRegister;
import io.github.seraphina.nyx.sys.agent.bootstrap.utility.MixinUtility;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Handle;
import org.objectweb.asm.tree.*;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.invoke.VarHandle;
import java.lang.reflect.Modifier;
import java.security.ProtectionDomain;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@AutoRegister(canRedfine = true, canRetrans = true, order = 100)
public final class MixinFixTransformer implements AgentTransformer, Opcodes {
    private static final String HOOK = "io/github/seraphina/nyx/sys/agent/bootstrap/utility/MixinUtility";
    private static final String PREFIX = "org/spongepowered/asm/mixin/transformer/";
    private static final ClassValue<Map<String, MethodHandle>> METHODS = new ClassValue<>() {
        @Override
        protected Map<String, MethodHandle> computeValue(Class<?> type) {
            return new ConcurrentHashMap<>();
        }
    };
    private static final ClassValue<Map<String, VarHandle>> FIELDS = new ClassValue<>() {
        @Override
        protected Map<String, VarHandle> computeValue(Class<?> type) {
            return new ConcurrentHashMap<>();
        }
    };
    private final Map<Object, Map<String, ClassNode>> metadata = new WeakHashMap<>();

    public MixinFixTransformer() throws ReflectiveOperationException {
        MixinUtility.callback = MethodHandles.lookup().findVirtual(MixinFixTransformer.class, "dispatch",
                MethodType.methodType(Object.class, int.class, Object.class, Object.class, Object.class)).bindTo(this);
    }

    @Override
    public boolean targets(Class<?> type) {
        String name = type.getName().replace('.', '/');
        return name.equals(PREFIX + "MixinConfig") || name.equals(PREFIX + "MixinInfo")
                || name.equals(PREFIX + "MixinProcessor");
    }

    @Override
    public byte[] transform(Module module, ClassLoader loader, String className, Class<?> classBeingRedefined,
                            ProtectionDomain protectionDomain, byte[] classfileBuffer) {
        if (className == null || !(className.equals(PREFIX + "MixinConfig")
                || className.equals(PREFIX + "MixinInfo") || className.equals(PREFIX + "MixinProcessor"))) {
            return null;
        }
        ClassReader reader = new ClassReader(classfileBuffer);
        ClassNode node = new ClassNode();
        reader.accept(node, ClassReader.EXPAND_FRAMES);
        int hooks = 0;
        for (MethodNode method : node.methods) {
            if (className.equals(PREFIX + "MixinConfig") && method.name.equals("create")
                    && method.desc.startsWith("(Ljava/lang/String;")) {
                InsnList prefix = new InsnList();
                LabelNode accepted = new LabelNode();
                prefix.add(new LdcInsnNode("nyxclient.mixins.json"));
                prefix.add(new VarInsnNode(ALOAD, 0));
                prefix.add(new MethodInsnNode(INVOKEVIRTUAL, "java/lang/String", "equals", "(Ljava/lang/Object;)Z", false));
                prefix.add(new JumpInsnNode(IFNE, accepted));
                prefix.add(new InsnNode(ACONST_NULL));
                prefix.add(new InsnNode(ARETURN));
                prefix.add(accepted);
                prefix.add(new FrameNode(F_NEW, 2, new Object[]{"java/lang/String", "org/spongepowered/asm/mixin/MixinEnvironment"}, 0, null));
                method.instructions.insert(prefix);
                hooks++;
            } else if (className.equals(PREFIX + "MixinConfig") && method.name.equals("onLoad")) {
                method.instructions.insert(hook(0, 0, 2, -1, null));
                hooks++;
            } else if (className.equals(PREFIX + "MixinInfo") && method.name.equals("loadMixinClass")) {
                for (AbstractInsnNode instruction : method.instructions.toArray()) {
                    if (instruction.getOpcode() == ARETURN) {
                        method.instructions.insertBefore(instruction, hook(1, -2, 0, -1, "org/objectweb/asm/tree/ClassNode"));
                        hooks++;
                    }
                }
            } else if (className.equals(PREFIX + "MixinInfo") && method.name.equals("createContextFor")) {
                for (AbstractInsnNode instruction : method.instructions.toArray()) {
                    if (instruction instanceof MethodInsnNode call && call.name.equals("getClassNode")) {
                        method.instructions.insert(instruction, hook(3, -2, 0, 1, PREFIX + "MixinInfo$MixinClassNode"));
                        hooks++;
                    }
                }
            } else if (className.equals(PREFIX + "MixinProcessor") && method.name.equals("applyMixins")) {
                method.instructions.insert(hook(5, 0, -1, -1, null));
                hooks++;
                for (AbstractInsnNode instruction : method.instructions.toArray()) {
                    if (instruction instanceof MethodInsnNode call && call.owner.equals(PREFIX + "MixinConfig")
                            && (call.name.equals("hasMixinsFor") || call.name.equals("getMixinsFor"))) {
                        InsnList replacement = new InsnList();
                        replacement.add(new InsnNode(POP));
                        replacement.add(new LdcInsnNode(2));
                        replacement.add(new InsnNode(SWAP));
                        replacement.add(new VarInsnNode(ALOAD, 3));
                        replacement.add(new InsnNode(ACONST_NULL));
                        replacement.add(new MethodInsnNode(INVOKESTATIC, HOOK, "invoke",
                                "(ILjava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;", false));
                        replacement.add(new TypeInsnNode(CHECKCAST, "java/util/List"));
                        if (call.name.equals("hasMixinsFor")) {
                            replacement.add(new MethodInsnNode(INVOKEINTERFACE, "java/util/List", "isEmpty", "()Z", true));
                            replacement.add(new InsnNode(ICONST_1));
                            replacement.add(new InsnNode(IXOR));
                        }
                        method.instructions.insertBefore(call, replacement);
                        method.instructions.remove(call);
                        hooks++;
                    } else if (instruction.getOpcode() == IRETURN) {
                        method.instructions.insertBefore(instruction, hook(4, 0, 3, -1, null));
                        hooks++;
                    }
                }
            } else if (className.equals(PREFIX + "MixinProcessor") && method.name.equals("selectConfigs")) {
                method.instructions.insert(hook(5, 0, -1, -1, null));
                hooks++;
            }
        }
        if (hooks == 0) {
            throw new IllegalStateException("Unsupported Mixin implementation: " + className);
        }
        ClassWriter writer = new ClassWriter(reader, ClassWriter.COMPUTE_MAXS);
        node.accept(writer);
        return writer.toByteArray();
    }

    private static InsnList hook(int operation, int first, int second, int third, String result) {
        InsnList instructions = new InsnList();
        instructions.add(new LdcInsnNode(operation));
        if (first == -2) {
            instructions.add(new InsnNode(SWAP));
        } else {
            instructions.add(first < 0 ? new InsnNode(ACONST_NULL) : new VarInsnNode(ALOAD, first));
        }
        instructions.add(second < 0 ? new InsnNode(ACONST_NULL) : new VarInsnNode(ALOAD, second));
        instructions.add(third < 0 ? new InsnNode(ACONST_NULL) : new VarInsnNode(ALOAD, third));
        instructions.add(new MethodInsnNode(INVOKESTATIC, HOOK, "invoke",
                "(ILjava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;", false));
        instructions.add(result == null ? new InsnNode(POP) : new TypeInsnNode(CHECKCAST, result));
        return instructions;
    }

    private synchronized Object dispatch(int operation, Object first, Object second, Object third) throws Throwable {
        if (operation == 0) {
            String mixinPackage = (String) field(first, "mixinPackage").get(first);
            String plugin = (String) field(first, "pluginClassName").get(first);
            if (!"nyxclient.mixins.json".equals(second)
                    || !("io.github.seraphina.nyx.client.mixins".equals(mixinPackage)
                    || "io.github.seraphina.nyx.client.mixins.".equals(mixinPackage))
                    || plugin != null && !plugin.startsWith("io.github.seraphina.nyx.")) {
                throw new IllegalStateException("Rejected foreign Mixin configuration: " + second);
            }
            return null;
        }
        if (operation == 5) {
            for (String name : List.of("configs", "pendingConfigs")) {
                Iterator<?> iterator = ((List<?>) field(first, name).get(first)).iterator();
                while (iterator.hasNext()) {
                    if (!"nyxclient.mixins.json".equals(call(iterator.next(), "getName"))) {
                        iterator.remove();
                    }
                }
            }
            Class<?> mixins = Class.forName("org.spongepowered.asm.mixin.Mixins", true, first.getClass().getClassLoader());
            Iterator<?> configurations = ((Set<?>) call(mixins, "getConfigs")).iterator();
            while (configurations.hasNext()) {
                if (!"nyxclient.mixins.json".equals(call(configurations.next(), "getName"))) {
                    configurations.remove();
                }
            }
            return null;
        }
        if (operation == 1) {
            String name = (String) call(second, "getClassName");
            if (!name.startsWith("io.github.seraphina.nyx.client.mixins.") || name.indexOf('/') >= 0) {
                throw new IllegalStateException("Rejected foreign Mixin: " + name);
            }
            ClassNode node = node(first);
            Map<String, String> names = new HashMap<>();
            for (FieldNode member : node.fields) {
                if (annotation(member.visibleAnnotations, "Lorg/spongepowered/asm/mixin/Shadow;") == null) {
                    String renamed = "nyx$" + name.replace('.', '$') + "$" + member.name;
                    names.put(member.name + member.desc, renamed);
                    member.name = renamed;
                }
            }
            for (MethodNode method : node.methods) {
                for (AbstractInsnNode instruction : method.instructions) {
                    if (instruction instanceof FieldInsnNode member && member.owner.equals(node.name)) {
                        member.name = names.getOrDefault(member.name + member.desc, member.name);
                    }
                }
            }
            replace(first, node);
            return first;
        }
        if (operation == 2) {
            if (!"nyxclient.mixins.json".equals(call(first, "getName"))) {
                return List.of();
            }
            Map<?, ?> mapping = (Map<?, ?>) field(first, "mixinMapping").get(first);
            LinkedHashSet<Object> mixins = new LinkedHashSet<>();
            Set<String> visited = new HashSet<>();
            ClassNode header = new ClassNode();
            header.name = (String) field(second, "name").get(second);
            header.superName = (String) field(second, "superName").get(second);
            for (ClassNode ancestor = header; ancestor != null && visited.add(ancestor.name);
                 ancestor = metadata(first, ancestor.superName)) {
                List<?> entries = (List<?>) mapping.get(ancestor.name.replace('/', '.'));
                if (entries != null) {
                    mixins.addAll(entries);
                }
            }
            return new ArrayList<>(mixins);
        }
        if (operation == 4) {
            String name = (String) field(second, "name").get(second);
            for (Object config : (List<?>) field(first, "configs").get(first)) {
                Map<?, ?> mapping = (Map<?, ?>) field(config, "mixinMapping").get(config);
                List<?> direct = (List<?>) mapping.get(name.replace('/', '.'));
                if (direct == null || direct.isEmpty()) {
                    continue;
                }
                for (Object member : (List<?>) field(second, "fields").get(second)) {
                    if (((String) field(member, "name").get(member)).startsWith("nyx$io$github$seraphina$nyx$client$mixins$")) {
                        VarHandle access = field(member, "access");
                        access.set(member, (int) access.get(member) & ~(ACC_PRIVATE | ACC_PROTECTED) | ACC_PUBLIC);
                    }
                }
            }
            return null;
        }
        ClassNode mixin = node(first);
        Object targetNode = call(third, "getClassNode");
        ClassNode target = node(targetNode);
        List<?> targets = (List<?>) call(second, "getTargetClasses");
        if (targets.contains(target.name) || targets.contains(target.name.replace('/', '.'))) {
            return first;
        }
        Object config = call(second, "getParent");
        ClassNode root = metadata(config, target.superName);
        Set<String> visited = new HashSet<>();
        while (root != null && !targets.contains(root.name) && !targets.contains(root.name.replace('/', '.')) && visited.add(root.name)) {
            root = metadata(config, root.superName);
        }
        if (root == null || !(targets.contains(root.name) || targets.contains(root.name.replace('/', '.')))) {
            throw new IllegalStateException("Missing Mixin ancestor for " + target.name);
        }
        Object remappers = call(call(config, "getEnvironment"), "getRemappers");
        Map<String, String> fields = new HashMap<>();
        Map<String, String> shadows = new HashMap<>();
        for (FieldNode member : mixin.fields) {
            AnnotationNode shadow = annotation(member.visibleAnnotations, "Lorg/spongepowered/asm/mixin/Shadow;");
            String name = shadow == null ? member.name : (String) call(remappers, "mapFieldName", root.name, member.name, member.desc);
            fields.put(member.name + member.desc, name);
        }
        for (MethodNode method : mixin.methods) {
            AnnotationNode shadow = annotation(method.visibleAnnotations, "Lorg/spongepowered/asm/mixin/Shadow;");
            if (shadow != null) {
                String prefix = (String) value(shadow, "prefix", "shadow$");
                String name = method.name.startsWith(prefix) ? method.name.substring(prefix.length()) : method.name;
                shadows.put(method.name + method.desc, (String) call(remappers, "mapMethodName", root.name, name, method.desc));
            }
        }
        String owner = root.name;
        Set<String> inheritedMethods = new HashSet<>();
        for (MethodNode method : root.methods) {
            inheritedMethods.add(method.name + method.desc);
        }
        mixin.fields.clear();
        mixin.methods.removeIf(method -> method.name.startsWith("<") || shadows.containsKey(method.name + method.desc)
                || annotation(method.visibleAnnotations, "Lorg/spongepowered/asm/mixin/gen/Accessor;") != null
                || annotation(method.visibleAnnotations, "Lorg/spongepowered/asm/mixin/gen/Invoker;") != null
                || annotation(method.visibleAnnotations, "Lorg/spongepowered/asm/mixin/Overwrite;") != null
                && target.methods.stream().noneMatch(candidate -> candidate.name.equals(method.name) && candidate.desc.equals(method.desc)));
        Set<String> retained = new HashSet<>();
        ClassLoader mixinLoader = second.getClass().getClassLoader();
        Class<?> selectorType = Class.forName("org.spongepowered.asm.mixin.injection.selectors.TargetSelector", true, mixinLoader);
        Class<?> elementType = Class.forName("org.spongepowered.asm.mixin.injection.selectors.ElementNode", true, mixinLoader);
        for (MethodNode method : mixin.methods) {
            boolean injector = false;
            if (method.visibleAnnotations != null) {
                for (AnnotationNode annotation : method.visibleAnnotations) {
                    if (value(annotation, "method", null) instanceof List<?> list) {
                        injector = true;
                        set(annotation, "require", 0);
                        set(annotation, "expect", 0);
                        Set<String> inherited = new LinkedHashSet<>();
                        Object mapper = call(config, "getReferenceMapper");
                        for (Object selector : list) {
                            String mapped = (String) call(mapper, "remap", mixin.name, selector);
                            mapped = mapped.replace("L" + owner + ";", "L" + target.name + ";");
                            Object parsed = call(selectorType, "parse", mapped, null);
                            call(parsed, "validate");
                            for (Object candidate : (List<?>) field(targetNode, "methods").get(targetNode)) {
                                String name = (String) field(candidate, "name").get(candidate);
                                String descriptor = (String) field(candidate, "desc").get(candidate);
                                int access = (int) field(candidate, "access").get(candidate);
                                if (name.startsWith("<") || (access & (ACC_ABSTRACT | ACC_NATIVE)) != 0
                                        || !inheritedMethods.contains(name + descriptor)) {
                                    continue;
                                }
                                Object element = call(elementType, "of", targetNode, candidate);
                                if ((boolean) call(call(parsed, "match", element), "isExactMatch")) {
                                    inherited.add(name + descriptor);
                                }
                            }
                        }
                        set(annotation, "method", new ArrayList<>(inherited));
                        if (!inherited.isEmpty()) {
                            retained.add(method.name + method.desc);
                        }
                    }
                }
            }
            if (!injector && target.methods.stream().anyMatch(candidate -> candidate.name.equals(method.name) && candidate.desc.equals(method.desc))) {
                retained.add(method.name + method.desc);
            }
        }
        boolean expanded;
        do {
            expanded = false;
            for (MethodNode method : mixin.methods) {
                if (!retained.contains(method.name + method.desc)) {
                    continue;
                }
                for (AbstractInsnNode instruction : method.instructions) {
                    if (instruction instanceof MethodInsnNode member && member.owner.equals(mixin.name)) {
                        expanded |= retained.add(member.name + member.desc);
                    } else if (instruction instanceof InvokeDynamicInsnNode dynamic) {
                        for (Object argument : dynamic.bsmArgs) {
                            if (argument instanceof Handle handle && handle.getOwner().equals(mixin.name)) {
                                expanded |= retained.add(handle.getName() + handle.getDesc());
                            }
                        }
                    }
                }
            }
        } while (expanded);
        mixin.methods.removeIf(method -> !retained.contains(method.name + method.desc));
        for (MethodNode method : mixin.methods) {
            if (method.visibleAnnotations != null) {
                method.visibleAnnotations.removeIf(annotation -> value(annotation, "method", null) instanceof List<?> list && list.isEmpty());
            }
            for (AbstractInsnNode instruction : method.instructions.toArray()) {
                if (instruction instanceof FieldInsnNode member && member.owner.equals(mixin.name)
                        && fields.containsKey(member.name + member.desc)) {
                    member.name = fields.get(member.name + member.desc);
                    member.owner = owner;
                    if (!owner.startsWith("net/minecraft/") && !owner.startsWith("net/minecraftforge/")) {
                        String receiver = member.getOpcode() == GETSTATIC || member.getOpcode() == PUTSTATIC ? "" : "L" + owner + ";";
                        String descriptor = member.getOpcode() == GETFIELD || member.getOpcode() == GETSTATIC
                                ? "(" + receiver + ")" + member.desc : "(" + receiver + member.desc + ")V";
                        method.instructions.set(member, new InvokeDynamicInsnNode(member.name, descriptor,
                                new Handle(H_INVOKESTATIC, HOOK, "bootstrap",
                                        "(Ljava/lang/invoke/MethodHandles$Lookup;Ljava/lang/String;Ljava/lang/invoke/MethodType;Ljava/lang/String;I)Ljava/lang/invoke/CallSite;", false), owner, member.getOpcode()));
                    }
                } else if (instruction instanceof MethodInsnNode member && member.owner.equals(mixin.name)
                        && shadows.containsKey(member.name + member.desc)) {
                    member.name = shadows.get(member.name + member.desc);
                    member.owner = owner;
                    if (member.getOpcode() == INVOKESPECIAL) {
                        member.setOpcode(INVOKEVIRTUAL);
                    }
                    if (!owner.startsWith("net/minecraft/") && !owner.startsWith("net/minecraftforge/")) {
                        String descriptor = member.getOpcode() == INVOKESTATIC ? member.desc : "(L" + owner + ";" + member.desc.substring(1);
                        method.instructions.set(member, new InvokeDynamicInsnNode(member.name, descriptor,
                                new Handle(H_INVOKESTATIC, HOOK, "bootstrap",
                                        "(Ljava/lang/invoke/MethodHandles$Lookup;Ljava/lang/String;Ljava/lang/invoke/MethodType;Ljava/lang/String;I)Ljava/lang/invoke/CallSite;", false), owner, member.getOpcode()));
                    }
                }
            }
        }
        replace(first, mixin);
        return first;
    }

    private ClassNode metadata(Object config, String name) throws Throwable {
        if (name == null) {
            return null;
        }
        Map<String, ClassNode> cache = this.metadata.computeIfAbsent(config, key -> new HashMap<>());
        ClassNode result = cache.get(name);
        if (result == null) {
            Object service = field(config, "service").get(config);
            result = node(call(call(service, "getBytecodeProvider"), "getClassNode", name.replace('/', '.')));
            for (MethodNode method : result.methods) {
                method.instructions.clear();
                method.tryCatchBlocks.clear();
                method.localVariables = null;
            }
            cache.put(name, result);
        }
        return result;
    }

    private static AnnotationNode annotation(List<AnnotationNode> annotations, String descriptor) {
        return annotations == null ? null : annotations.stream().filter(value -> value.desc.equals(descriptor)).findFirst().orElse(null);
    }

    private static Object value(AnnotationNode annotation, String name, Object fallback) {
        if (annotation.values != null) {
            for (int index = 0; index < annotation.values.size(); index += 2) {
                if (name.equals(annotation.values.get(index))) {
                    return annotation.values.get(index + 1);
                }
            }
        }
        return fallback;
    }

    private static void set(AnnotationNode annotation, String name, Object value) {
        if (annotation.values == null) {
            annotation.values = new ArrayList<>();
        }
        for (int index = 0; index < annotation.values.size(); index += 2) {
            if (name.equals(annotation.values.get(index))) {
                annotation.values.set(index + 1, value);
                return;
            }
        }
        annotation.values.add(name);
        annotation.values.add(value);
    }

    private static VarHandle field(Object receiver, String name) throws ReflectiveOperationException {
        Map<String, VarHandle> fields = FIELDS.get(receiver.getClass());
        VarHandle handle = fields.get(name);
        if (handle == null) {
            for (Class<?> type = receiver.getClass(); type != null; type = type.getSuperclass()) {
                try {
                    handle = MethodHandles.privateLookupIn(type, MethodHandles.lookup()).unreflectVarHandle(type.getDeclaredField(name));
                    fields.put(name, handle);
                    return handle;
                } catch (NoSuchFieldException ignored) {
                }
            }
            throw new NoSuchFieldException(receiver.getClass().getName() + "." + name);
        }
        return handle;
    }

    private static Object call(Object receiver, String name, Object... arguments) throws Throwable {
        String key = name + Arrays.stream(arguments).map(argument -> argument == null ? "null" : argument.getClass().getName()).toList();
        boolean isStatic = receiver instanceof Class<?>;
        Class<?> receiverType = isStatic ? (Class<?>) receiver : receiver.getClass();
        Map<String, MethodHandle> methods = METHODS.get(receiverType);
        MethodHandle handle = methods.get(key);
        if (handle == null) {
            search: for (Class<?> type = receiverType; type != null; type = type.getSuperclass()) {
                for (var method : type.getDeclaredMethods()) {
                    if (!method.getName().equals(name) || method.getParameterCount() != arguments.length || Modifier.isStatic(method.getModifiers()) != isStatic) {
                        continue;
                    }
                    Class<?>[] parameters = method.getParameterTypes();
                    boolean matches = true;
                    for (int index = 0; index < parameters.length; index++) {
                        Class<?> parameter = MethodType.methodType(parameters[index]).wrap().returnType();
                        matches &= arguments[index] == null || parameter.isInstance(arguments[index]);
                    }
                    if (matches) {
                        handle = MethodHandles.privateLookupIn(type, MethodHandles.lookup()).unreflect(method).asFixedArity();
                        methods.put(key, handle);
                        break search;
                    }
                }
            }
            if (handle == null) {
                throw new NoSuchMethodException(receiver.getClass().getName() + "." + key);
            }
        }
        List<Object> values = new ArrayList<>(arguments.length + 1);
        if (!isStatic) {
            values.add(receiver);
        }
        Collections.addAll(values, arguments);
        return handle.invokeWithArguments(values);
    }

    private static ClassNode node(Object foreign) throws Throwable {
        Class<?> writerType = Class.forName("org.objectweb.asm.ClassWriter", true, foreign.getClass().getClassLoader());
        Object writer = MethodHandles.publicLookup().findConstructor(writerType, MethodType.methodType(void.class, int.class)).invoke(0);
        call(foreign, "accept", writer);
        ClassNode result = new ClassNode();
        new ClassReader((byte[]) call(writer, "toByteArray")).accept(result, ClassReader.EXPAND_FRAMES);
        return result;
    }

    private static void replace(Object foreign, ClassNode node) throws Throwable {
        ClassWriter writer = new ClassWriter(0);
        node.accept(writer);
        ClassLoader loader = foreign.getClass().getClassLoader();
        Class<?> nodeType = Class.forName("org.objectweb.asm.tree.ClassNode", true, loader);
        for (var member : nodeType.getFields()) {
            if (!Modifier.isStatic(member.getModifiers()) && List.class.isAssignableFrom(member.getType())) {
                List<?> list = (List<?>) field(foreign, member.getName()).get(foreign);
                if (list != null) {
                    list.clear();
                }
            }
        }
        Class<?> readerType = Class.forName("org.objectweb.asm.ClassReader", true, loader);
        Object reader = MethodHandles.publicLookup().findConstructor(readerType, MethodType.methodType(void.class, byte[].class)).invoke(writer.toByteArray());
        call(reader, "accept", foreign, ClassReader.EXPAND_FRAMES);
    }
}
