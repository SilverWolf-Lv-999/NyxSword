package io.github.seraphina.nyx.sys.agent.bootstrap.utility;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.invoke.CallSite;
import java.lang.invoke.ConstantCallSite;
import java.lang.invoke.VarHandle;

public final class MixinUtility {
    public static volatile MethodHandle callback;

    public static CallSite bootstrap(MethodHandles.Lookup caller, String name, MethodType type, String owner, int opcode) throws ReflectiveOperationException {
        Class<?> target = Class.forName(owner.replace('/', '.'), false, caller.lookupClass().getClassLoader());
        MethodHandles.Lookup lookup = MethodHandles.privateLookupIn(target, caller);
        MethodHandle handle;
        if (opcode >= 178 && opcode <= 181) {
            boolean read = opcode == 178 || opcode == 180;
            boolean isStatic = opcode == 178 || opcode == 179;
            Class<?> fieldType = read ? type.returnType() : type.parameterType(type.parameterCount() - 1);
            VarHandle field = isStatic ? lookup.findStaticVarHandle(target, name, fieldType) : lookup.findVarHandle(target, name, fieldType);
            handle = field.toMethodHandle(read ? VarHandle.AccessMode.GET : VarHandle.AccessMode.SET);
        } else {
            handle = opcode == 184 ? lookup.findStatic(target, name, type)
                    : lookup.findVirtual(target, name, type.dropParameterTypes(0, 1));
        }
        return new ConstantCallSite(handle.asType(type));
    }

    public static Object invoke(int operation, Object first, Object second, Object third) {
        try {
            return callback.invokeExact(operation, first, second, third);
        } catch (Throwable throwable) {
            throw new IllegalStateException("Nyx Mixin hook failed: " + operation, throwable);
        }
    }
}
