package dev.albedo.modern.harness;

import net.minecraft.client.CloudStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.NarratorStatus;
import net.minecraft.client.Options;
import net.minecraft.sounds.SoundSource;

/**
 * Development-only: the options that the test harness sets, which became option objects in 1.19 and 1.19.3, and the cloud
 * option and renderer that it reads, whose getters have other names in other versions.
 */
public final class HarnessOptions {
    private HarnessOptions() {}

    public static void quiet() {
        Options o = Minecraft.getInstance().options;
        //? if >=1.19.3 {
        if (o.getSoundSourceOptionInstance(SoundSource.MASTER).get() != 0.0) o.getSoundSourceOptionInstance(SoundSource.MASTER).set(0.0);
        //?} else {
        /*if (o.getSoundSourceVolume(SoundSource.MASTER) != 0f) o.setSoundCategoryVolume(SoundSource.MASTER, 0f);
        *///?}
        //? if >=1.19 {
        if (o.narrator().get() != NarratorStatus.OFF) o.narrator().set(NarratorStatus.OFF);
        //?} else {
        /*o.narratorStatus = NarratorStatus.OFF;
        *///?}
        // A window on a hidden desktop never has focus; pausing would stop the command queue.
        o.pauseOnLostFocus = false;
    }

    public static void setFov(int degrees) {
        //? if >=1.19 {
        Minecraft.getInstance().options.fov().set(degrees);
        //?} else {
        /*Minecraft.getInstance().options.fov = degrees;
        *///?}
    }

    /** The cloud option as the game reads it, after {@code CloudsMixin}. */
    public static CloudStatus cloudStatus() {
        Options options = Minecraft.getInstance().options;
        //? if >=26.1 {
        return options.getCloudStatus();
        //?} else {
        /*return options.getCloudsType();
        *///?}
    }

    /** The cloud renderer of the level renderer, or null before 1.21.2, where the level renderer draws the clouds itself. */
    public static Object cloudRenderer() {
        //? if >=26.2 {
        return Minecraft.getInstance().levelRenderer.cloudRenderer();
        //?} elif >=1.21.2 {
        /*return Minecraft.getInstance().levelRenderer.getCloudRenderer();
        *///?} else {
        /*return null;
        *///?}
    }
}
