package dev.albedo.legacy;

import org.spongepowered.asm.lib.Opcodes;
import org.spongepowered.asm.lib.tree.AbstractInsnNode;
import org.spongepowered.asm.lib.tree.ClassNode;
import org.spongepowered.asm.lib.tree.MethodInsnNode;
import org.spongepowered.asm.lib.tree.MethodNode;

import java.util.EnumSet;
import java.util.Set;

/** Adds the tint, shading and quad hooks to the block renderers of OptiFine, which draw with other calls than the ones of the game. */
final class OptiFineRenderPatch {
    private enum Hook {
        QUAD,
        FACE_BRIGHTNESS,
        TINT
    }

    private static final String HOOKS = "dev/albedo/legacy/LegacyHooks";
    private static final String GAME = "dev/albedo/legacy/Game";
    private static final String WORLD_RENDERER = "net/minecraft/client/renderer/WorldRenderer";
    private static final String BUFFER_BUILDER = "net/minecraft/client/renderer/BufferBuilder";
    private static final String COLOR_MULTIPLIER_DESC = "(Lnet/minecraft/world/IBlockAccess;Lnet/minecraft/util/BlockPos;I)I";
    private static final String BLOCK_COLORS = "net/minecraft/client/renderer/color/BlockColors";
    private static final String BLOCK_COLORS_DESC =
            "(Lnet/minecraft/block/state/IBlockState;Lnet/minecraft/world/IBlockAccess;Lnet/minecraft/util/math/BlockPos;I)I";
    private static final String FACE_BRIGHTNESS_DESC = "(Lnet/minecraft/util/EnumFacing;)F";

    private OptiFineRenderPatch() {}

    static void apply(ClassNode target) {
        boolean fluid = target.name.endsWith("/BlockFluidRenderer");
        Set<Hook> found = EnumSet.noneOf(Hook.class);
        int count = 0;
        for (MethodNode method : target.methods) {
            for (AbstractInsnNode insn : method.instructions.toArray()) {
                if (!(insn instanceof MethodInsnNode)) continue;
                MethodInsnNode call = (MethodInsnNode) insn;
                if (!fluid && isAddVertexData(call)) {
                    method.instructions.set(call, AsmCalls.invokeStatic(GAME, "addQuad", "(L" + call.owner + ";[I)V"));
                    found.add(Hook.QUAD);
                    count++;
                } else if (isFaceBrightness(call)) {
                    method.instructions.insert(call, hook("faceBrightness", "(F)F"));
                    found.add(Hook.FACE_BRIGHTNESS);
                    count++;
                } else {
                    String name = tintHook(call, fluid);
                    if (name == null) continue;
                    method.instructions.insert(call, hook(name, "(I)I"));
                    found.add(Hook.TINT);
                    count++;
                }
            }
        }
        Set<Hook> required = fluid ? EnumSet.of(Hook.FACE_BRIGHTNESS, Hook.TINT) : EnumSet.of(Hook.QUAD, Hook.TINT);
        String message = "OptiFine: " + count + " Albedo hooks " + found + " in " + target.name;
        if (!found.containsAll(required)) AsmCalls.LOG.warn(message + " (expected " + required + ")");
        else AsmCalls.LOG.info(message);
    }

    private static MethodInsnNode hook(String name, String desc) {
        return AsmCalls.invokeStatic(HOOKS, name, desc);
    }

    private static boolean isAddVertexData(MethodInsnNode call) {
        return AsmCalls.is(call, Opcodes.INVOKEVIRTUAL, WORLD_RENDERER, "([I)V", "addVertexData", "func_178981_a")
                || AsmCalls.is(call, Opcodes.INVOKEVIRTUAL, BUFFER_BUILDER, "([I)V", "addVertexData", "func_178981_a");
    }

    private static boolean isFaceBrightness(MethodInsnNode call) {
        return call.owner.endsWith("/FaceBakery")
                && AsmCalls.is(call, Opcodes.INVOKESTATIC, call.owner, FACE_BRIGHTNESS_DESC, "getFaceBrightness", "func_178412_b");
    }

    private static String tintHook(MethodInsnNode call, boolean fluid) {
        boolean customColors = AsmCalls.isOptiFineType(call.owner, "CustomColors");
        if (customColors && call.name.equals("getColorMultiplier") && call.desc.endsWith(")I")) return "optiFineBlockTint";
        if (customColors && call.name.equals("getFluidColor") && call.desc.endsWith(")I")) return "fluidTint";
        boolean blockColorMultiplier = call.getOpcode() == Opcodes.INVOKEVIRTUAL && call.desc.equals(COLOR_MULTIPLIER_DESC)
                && (call.name.equals("colorMultiplier") || call.name.equals("func_180662_a"));
        boolean blockColorsMultiplier = AsmCalls.is(call, Opcodes.INVOKEVIRTUAL, BLOCK_COLORS, BLOCK_COLORS_DESC,
                "colorMultiplier", "func_186724_a");
        if (blockColorMultiplier || blockColorsMultiplier) return fluid ? "fluidTint" : "blockTint";
        return null;
    }
}
