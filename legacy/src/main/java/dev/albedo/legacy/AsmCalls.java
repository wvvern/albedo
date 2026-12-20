package dev.albedo.legacy;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.spongepowered.asm.lib.Opcodes;
import org.spongepowered.asm.lib.tree.MethodInsnNode;

final class AsmCalls {
    static final Logger LOG = LogManager.getLogger("albedo");

    private AsmCalls() {}

    static boolean is(MethodInsnNode call, int opcode, String owner, String desc, String mcpName, String srgName) {
        return call.getOpcode() == opcode && call.owner.equals(owner) && call.desc.equals(desc)
                && (call.name.equals(mcpName) || call.name.equals(srgName));
    }

    static boolean isOptiFineType(String owner, String simpleName) {
        return owner.equals(simpleName) || owner.endsWith("/" + simpleName);
    }

    static MethodInsnNode invokeStatic(String owner, String name, String desc) {
        return new MethodInsnNode(Opcodes.INVOKESTATIC, owner, name, desc, false);
    }
}
