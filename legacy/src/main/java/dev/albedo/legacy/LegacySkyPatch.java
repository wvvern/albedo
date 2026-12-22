package dev.albedo.legacy;

import org.spongepowered.asm.lib.Opcodes;
import org.spongepowered.asm.lib.tree.AbstractInsnNode;
import org.spongepowered.asm.lib.tree.ClassNode;
import org.spongepowered.asm.lib.tree.FieldInsnNode;
import org.spongepowered.asm.lib.tree.FrameNode;
import org.spongepowered.asm.lib.tree.InsnList;
import org.spongepowered.asm.lib.tree.InsnNode;
import org.spongepowered.asm.lib.tree.JumpInsnNode;
import org.spongepowered.asm.lib.tree.LabelNode;
import org.spongepowered.asm.lib.tree.MethodInsnNode;
import org.spongepowered.asm.lib.tree.MethodNode;
import org.spongepowered.asm.lib.tree.VarInsnNode;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * Sends the sky draw calls of RenderGlobal.renderSky to LegacySky. OptiFine rewrites this method, so a mixin with a fixed
 * target does not fit both forms of it. If the calls are not as expected, the custom sky stays off.
 */
final class LegacySkyPatch {
    private enum Part {
        SKY("drawSky", "skyVBO", "field_175012_t", "glSkyList", "field_72771_w"),
        STARS("drawStars", "starVBO", "field_175013_s", "starGLCallList", "field_72772_v"),
        DARK("drawDark", "sky2VBO", "field_175011_u", "glSkyList2", "field_72781_x");

        final String hook;
        final String[] fields;

        Part(String hook, String... fields) {
            this.hook = hook;
            this.fields = fields;
        }

        static Part of(String field) {
            for (Part part : values()) for (String name : part.fields) if (name.equals(field)) return part;
            return null;
        }
    }

    private static final String SKY = "dev/albedo/legacy/LegacySky";
    private static final String RENDER_GLOBAL = "net/minecraft/client/renderer/RenderGlobal";
    private static final String VERTEX_BUFFER = "net/minecraft/client/renderer/vertex/VertexBuffer";
    private static final String TESSELLATOR = "net/minecraft/client/renderer/Tessellator";
    private static final String GL_STATE_MANAGER = "net/minecraft/client/renderer/GlStateManager";
    private static final String WORLD = "net/minecraft/world/World";
    private static final String TEXTURE_MANAGER = "net/minecraft/client/renderer/texture/TextureManager";
    private static final String CUSTOM_SKY_DESC = "(L" + WORLD + ";L" + TEXTURE_MANAGER + ";F)V";
    private static final String CUSTOM_SKY_BRIDGE = "albedo$customSky";
    private static final int MESHES = 4;

    private static volatile boolean hooked;

    private LegacySkyPatch() {}

    static boolean hooked() {
        return hooked;
    }

    static void apply(ClassNode target) {
        Set<Part> found = EnumSet.noneOf(Part.class);
        List<MethodInsnNode> meshes = new ArrayList<>();
        String customSky = null;
        MethodNode method = findRenderSky(target);
        if (method != null) customSky = patchRenderSky(target.name, method, found, meshes);
        if (customSky != null) target.methods.add(customSkyBridge(customSky));
        hooked = found.size() == Part.values().length && meshes.size() == MESHES;
        String message = "Sky hooks in " + target.name + ": " + found + ", " + meshes.size() + " meshes, OptiFine custom sky " + (customSky != null);
        if (hooked) AsmCalls.LOG.info(message);
        else AsmCalls.LOG.warn(message + "; the custom sky is off, because renderSky is not as expected");
    }

    private static MethodNode findRenderSky(ClassNode target) {
        for (MethodNode method : target.methods) {
            if (method.desc.equals("(FI)V") && (method.name.equals("renderSky") || method.name.equals("func_174976_a"))) {
                return method;
            }
        }
        return null;
    }

    private static String patchRenderSky(String owner, MethodNode method, Set<Part> found, List<MethodInsnNode> meshes) {
        String customSky = null;
        for (AbstractInsnNode insn : method.instructions.toArray()) {
            if (!(insn instanceof MethodInsnNode)) continue;
            MethodInsnNode call = (MethodInsnNode) insn;
            if (isTessellatorDraw(call)) {
                meshes.add(call);
                continue;
            }
            String partDesc = partHookDesc(call);
            if (partDesc != null) {
                Part part = Part.of(fieldBefore(call));
                if (part != null) {
                    method.instructions.set(call, hook(part.hook, partDesc));
                    found.add(part);
                }
            } else if (isCustomSky(call, "renderSky", CUSTOM_SKY_DESC)) {
                customSky = call.owner;
                method.instructions.set(call, AsmCalls.invokeStatic(owner, CUSTOM_SKY_BRIDGE, CUSTOM_SKY_DESC));
            } else if (isCustomSky(call, "hasSkyLayers", "(L" + WORLD + ";)Z")) {
                method.instructions.insert(call, hook("customSkyLayers", "(Z)Z"));
            }
        }
        if (meshes.size() == MESHES) {
            String desc = "(L" + TESSELLATOR + ";)V";
            method.instructions.set(meshes.get(0), hook("drawMesh", desc));
            method.instructions.set(meshes.get(MESHES - 1), hook("drawMesh", desc));
        }
        return customSky;
    }

    private static String partHookDesc(MethodInsnNode call) {
        if (isDrawArrays(call)) return "(L" + VERTEX_BUFFER + ";I)V";
        if (isCallList(call)) return "(I)V";
        return null;
    }

    private static MethodNode customSkyBridge(String owner) {
        MethodNode bridge = new MethodNode(Opcodes.ACC_PRIVATE | Opcodes.ACC_STATIC | Opcodes.ACC_SYNTHETIC, CUSTOM_SKY_BRIDGE,
                CUSTOM_SKY_DESC, null, null);
        LabelNode end = new LabelNode();
        InsnList code = bridge.instructions;
        code.add(hook("active", "()Z"));
        code.add(new JumpInsnNode(Opcodes.IFNE, end));
        code.add(new VarInsnNode(Opcodes.ALOAD, 0));
        code.add(new VarInsnNode(Opcodes.ALOAD, 1));
        code.add(new VarInsnNode(Opcodes.FLOAD, 2));
        code.add(AsmCalls.invokeStatic(owner, "renderSky", CUSTOM_SKY_DESC));
        code.add(end);
        code.add(new FrameNode(Opcodes.F_NEW, 3, new Object[]{WORLD, TEXTURE_MANAGER, Opcodes.FLOAT}, 0, new Object[0]));
        code.add(new InsnNode(Opcodes.RETURN));
        bridge.maxStack = 3;
        bridge.maxLocals = 3;
        return bridge;
    }

    private static MethodInsnNode hook(String name, String desc) {
        return AsmCalls.invokeStatic(SKY, name, desc);
    }

    private static String fieldBefore(MethodInsnNode call) {
        AbstractInsnNode insn = call.getPrevious();
        for (int steps = 0; insn != null && steps < 2; insn = insn.getPrevious()) {
            if (insn.getOpcode() < 0) continue;
            if (insn.getOpcode() == Opcodes.GETFIELD && ((FieldInsnNode) insn).owner.equals(RENDER_GLOBAL)) return ((FieldInsnNode) insn).name;
            steps++;
        }
        return null;
    }

    private static boolean isDrawArrays(MethodInsnNode call) {
        return AsmCalls.is(call, Opcodes.INVOKEVIRTUAL, VERTEX_BUFFER, "(I)V", "drawArrays", "func_177358_a");
    }

    private static boolean isCallList(MethodInsnNode call) {
        return AsmCalls.is(call, Opcodes.INVOKESTATIC, GL_STATE_MANAGER, "(I)V", "callList", "func_179148_o");
    }

    private static boolean isTessellatorDraw(MethodInsnNode call) {
        return AsmCalls.is(call, Opcodes.INVOKEVIRTUAL, TESSELLATOR, "()V", "draw", "func_78381_a");
    }

    private static boolean isCustomSky(MethodInsnNode call, String name, String desc) {
        return call.getOpcode() == Opcodes.INVOKESTATIC && AsmCalls.isOptiFineType(call.owner, "CustomSky")
                && call.name.equals(name) && call.desc.equals(desc);
    }
}
