package io.github.seraphina.nyx.sys.agent.asm.utility;

import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.FrameNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.LabelNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.TryCatchBlockNode;
import org.objectweb.asm.tree.VarInsnNode;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class BytecodeUtility implements Opcodes {
    public static void addFallback(MethodNode method, String owner, int nameIndex, boolean bytes) {
        int base = method.maxLocals;
        int saved = bytes ? 3 : 2;
        LabelNode start = new LabelNode();
        LabelNode end = new LabelNode();
        LabelNode handler = new LabelNode();
        LabelNode found = new LabelNode();
        InsnList prefix = new InsnList();
        prefix.add(new VarInsnNode(ALOAD, 0));
        prefix.add(new VarInsnNode(ASTORE, base));
        prefix.add(new VarInsnNode(ALOAD, nameIndex));
        prefix.add(new VarInsnNode(ASTORE, base + 1));
        if (bytes) {
            prefix.add(new VarInsnNode(ALOAD, nameIndex + 1));
            prefix.add(new VarInsnNode(ASTORE, base + 2));
        } else {
            prefix.add(new VarInsnNode(ALOAD, base));
            prefix.add(new VarInsnNode(ALOAD, base + 1));
            prefix.add(new MethodInsnNode(INVOKESTATIC,
                    "io/github/seraphina/nyx/sys/agent/bootstrap/utility/ClassLoaderUtility",
                    "enter", "(Ljava/lang/ClassLoader;Ljava/lang/String;)V", false));
        }
        prefix.add(start);
        for (var instruction : method.instructions.toArray()) {
            if (instruction instanceof FrameNode frame) {
                int slots = 0;
                for (Object local : frame.local) {
                    slots += local.equals(LONG) || local.equals(DOUBLE) ? 2 : 1;
                }
                frame.local.addAll(Collections.nCopies(base - slots, TOP));
                frame.local.add(owner);
                frame.local.add("java/lang/String");
                if (bytes) {
                    frame.local.add("java/lang/String");
                }
            }
        }
        method.instructions.insert(prefix);
        List<Object> locals = new ArrayList<>(Collections.nCopies(base, TOP));
        locals.add(owner);
        locals.add("java/lang/String");
        if (bytes) {
            locals.add("java/lang/String");
        }
        String result = bytes ? "[B" : "java/lang/Class";
        method.instructions.add(end);
        method.instructions.add(handler);
        method.instructions.add(new FrameNode(F_NEW, locals.size(), locals.toArray(), 1, new Object[]{"java/lang/Exception"}));
        method.instructions.add(new VarInsnNode(ASTORE, base + saved));
        method.instructions.add(new VarInsnNode(ALOAD, base));
        method.instructions.add(new VarInsnNode(ALOAD, base + 1));
        if (bytes) {
            method.instructions.add(new VarInsnNode(ALOAD, base + 2));
        }
        method.instructions.add(new MethodInsnNode(INVOKESTATIC,
                "io/github/seraphina/nyx/sys/agent/bootstrap/utility/ClassLoaderUtility",
                bytes ? "findClassBytes" : "findClass", bytes
                ? "(Ljava/lang/ClassLoader;Ljava/lang/String;Ljava/lang/String;)[B"
                : "(Ljava/lang/ClassLoader;Ljava/lang/String;)Ljava/lang/Class;", false));
        method.instructions.add(new InsnNode(DUP));
        method.instructions.add(new JumpInsnNode(IFNONNULL, found));
        method.instructions.add(new InsnNode(POP));
        method.instructions.add(new VarInsnNode(ALOAD, base + saved));
        method.instructions.add(new InsnNode(ATHROW));
        method.instructions.add(found);
        locals.add("java/lang/Exception");
        method.instructions.add(new FrameNode(F_NEW, locals.size(), locals.toArray(), 1, new Object[]{result}));
        method.instructions.add(new InsnNode(ARETURN));
        method.tryCatchBlocks.add(new TryCatchBlockNode(start, end, handler, "java/lang/ClassNotFoundException"));
        method.tryCatchBlocks.add(new TryCatchBlockNode(start, end, handler, "java/lang/SecurityException"));
        if (!bytes) {
            for (var instruction : method.instructions.toArray()) {
                if (instruction.getOpcode() == ARETURN) {
                    InsnList finish = new InsnList();
                    finish.add(new VarInsnNode(ALOAD, base));
                    finish.add(new VarInsnNode(ALOAD, base + 1));
                    finish.add(new MethodInsnNode(INVOKESTATIC,
                            "io/github/seraphina/nyx/sys/agent/bootstrap/utility/ClassLoaderUtility",
                            "finish", "(Ljava/lang/Class;Ljava/lang/ClassLoader;Ljava/lang/String;)Ljava/lang/Class;", false));
                    method.instructions.insertBefore(instruction, finish);
                }
            }
            LabelNode cleanupEnd = new LabelNode();
            LabelNode cleanup = new LabelNode();
            method.instructions.add(cleanupEnd);
            method.instructions.add(cleanup);
            locals.remove(locals.size() - 1);
            method.instructions.add(new FrameNode(F_NEW, locals.size(), locals.toArray(), 1, new Object[]{"java/lang/Throwable"}));
            method.instructions.add(new VarInsnNode(ASTORE, base + saved));
            method.instructions.add(new VarInsnNode(ALOAD, base));
            method.instructions.add(new VarInsnNode(ALOAD, base + 1));
            method.instructions.add(new MethodInsnNode(INVOKESTATIC,
                    "io/github/seraphina/nyx/sys/agent/bootstrap/utility/ClassLoaderUtility",
                    "exit", "(Ljava/lang/ClassLoader;Ljava/lang/String;)V", false));
            method.instructions.add(new VarInsnNode(ALOAD, base + saved));
            method.instructions.add(new InsnNode(ATHROW));
            method.tryCatchBlocks.add(new TryCatchBlockNode(start, cleanupEnd, cleanup, null));
        }
        method.maxLocals = base + saved + 1;
    }
}
