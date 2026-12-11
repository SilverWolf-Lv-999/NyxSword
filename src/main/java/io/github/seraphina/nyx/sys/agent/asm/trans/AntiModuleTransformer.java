package io.github.seraphina.nyx.sys.agent.asm.trans;

import io.github.seraphina.nyx.sys.agent.asm.AgentTransformer;
import io.github.seraphina.nyx.sys.agent.asm.ann.AutoRegister;
import io.github.seraphina.nyx.sys.agent.bootstrap.utility.ModuleUtility;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.VarInsnNode;

import java.security.ProtectionDomain;

@AutoRegister(canRedfine = true, canRetrans = true, order = -100)
public final class AntiModuleTransformer implements AgentTransformer {
    @Override
    public boolean targets(Class<?> type) {
        return type == ModuleLayer.class;
    }

    @Override
    public byte[] transform(Module module, ClassLoader loader, String className, Class<?> classBeingRedefined,
                            ProtectionDomain protectionDomain, byte[] classfileBuffer) {
        ModuleUtility.open(module);
        if (!"java/lang/ModuleLayer".equals(className)) {
            return null;
        }
        ClassReader reader = new ClassReader(classfileBuffer);
        ClassNode node = new ClassNode();
        reader.accept(node, 0);
        for (var method : node.methods) {
            if (!method.name.equals("<init>")) {
                continue;
            }
            for (var instruction : method.instructions.toArray()) {
                if (instruction.getOpcode() == Opcodes.RETURN) {
                    InsnList hook = new InsnList();
                    hook.add(new VarInsnNode(Opcodes.ALOAD, 0));
                    hook.add(new MethodInsnNode(Opcodes.INVOKESTATIC,
                            "io/github/seraphina/nyx/sys/agent/bootstrap/utility/ModuleUtility",
                            "openLayer", "(Ljava/lang/ModuleLayer;)V", false));
                    method.instructions.insertBefore(instruction, hook);
                }
            }
        }
        ClassWriter writer = new ClassWriter(reader, ClassWriter.COMPUTE_MAXS);
        node.accept(writer);
        return writer.toByteArray();
    }
}
