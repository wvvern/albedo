package dev.albedo.modern;

import com.mojang.authlib.GameProfile;
import dev.albedo.core.Albedo;
import dev.albedo.core.Keys;
import dev.albedo.core.config.Toggle;
import dev.albedo.core.dev.ChromaTiming;
import dev.albedo.core.dev.Harness;
import dev.albedo.core.dev.HarnessHost;
import dev.albedo.core.dev.HarnessLog;
import dev.albedo.core.dev.SkyDone;
import dev.albedo.modern.harness.HarnessKeyboard;
import dev.albedo.modern.harness.HarnessMouse;
import dev.albedo.modern.harness.HarnessOptions;
import dev.albedo.modern.harness.HarnessShots;
import dev.albedo.modern.harness.HarnessWorlds;
import dev.albedo.settingsui.game.MenuScreen;
import dev.albedo.settingsui.game.SettingsMenu;
import dev.albedo.settingsui.harness.MenuGame;
import dev.albedo.settingsui.harness.ModernMenuGame;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.List;

public final class ModernHarnessHost implements HarnessHost {
    @Override
    public boolean inWorld() {
        Minecraft mc = Minecraft.getInstance();
        return mc.level != null && mc.player != null;
    }

    @Override
    public boolean loading() {
        //? if >=26.2 {
        return Minecraft.getInstance().gui.overlay() != null;
        //?} else {
        /*return Minecraft.getInstance().getOverlay() != null;
        *///?}
    }

    @Override
    public void openWorld(String name) {
        HarnessWorlds.open(name);
    }

    @Override
    public void runCommand(String command) {
        IntegratedServer server = Minecraft.getInstance().getSingleplayerServer();
        if (server == null) {
            HarnessLog.fail("no singleplayer server");
            return;
        }
        //? if >=1.19 {
        server.execute(() -> server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), command));
        //?} else {
        /*server.execute(() -> server.getCommands().performCommand(server.createCommandSourceStack(), command));
        *///?}
    }

    @Override
    public void addPlayer(int id, String name, double x, boolean sneaking, boolean armored) {
        ClientLevel level = Minecraft.getInstance().level;
        GameProfile profile = new GameProfile(HarnessHost.profileId(id), name);
        //? if >=1.19 && <1.19.3 {
        /*RemotePlayer player = new RemotePlayer(level, profile, null);
        *///?} else {
        RemotePlayer player = new RemotePlayer(level, profile);
        //?}
        player.setId(id);
        player.setPos(x, Minecraft.getInstance().player.getY(), 1.5);
        player.setShiftKeyDown(sneaking);
        if (armored) player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
        //? if >=1.20.2 {
        level.addEntity(player);
        //?} else {
        /*level.addPlayer(player.getId(), player);
        *///?}
    }

    @Override
    public void crack(int x, int y, int z, int stage) {
        BlockPos pos = new BlockPos(x, y, z);
        Minecraft.getInstance().level.destroyBlockProgress(pos.hashCode(), pos, stage);
    }

    @Override
    public void framePixels(Harness.FramePixels done) {
        HarnessShots.pixels(done);
    }

    @Override
    public void setHudVisible(boolean visible) {
        //? if >=26.2 {
        net.minecraft.client.gui.Hud hud = Minecraft.getInstance().gui.hud;
        if (hud.isHidden() == visible) hud.toggle();
        //?} else {
        /*Minecraft.getInstance().options.hideGui = !visible;
        *///?}
    }

    @Override
    public List<String> hookNames() {
        return Arrays.asList(ModernHooks.AFTER_SOLID, ModernHooks.SKY_SCALED, ModernHooks.TINT, ModernHooks.SODIUM_TINT, ModernHooks.SODIUM_WATER,
                ModernHooks.SODIUM_SHADE, ModernHooks.ITEM_ICON, ModernHooks.CLOUDS, ModernHooks.DRY_FOLIAGE, ModernHooks.FULLBRIGHT,
                ModernHooks.SHADOW, ModernHooks.ELYTRA, ModernHooks.HEAD_SLOT, ModernHooks.SKY_PASS, ModernHooks.PARTICLE_BITS, ModernHooks.PARTICLE_TINT,
                ModernHooks.TEAM_SKIN, ModernHooks.TEAM_ARMOR, ModernHooks.TEAM_DYE, Toggle.CAPE.key, Toggle.NAME_TAGS.key, Toggle.TITLES.key,
                Toggle.ACTION_BAR.key, Toggle.BOSS_BARS.key, Toggle.SCOREBOARD.key);
    }

    @Override
    public ChromaTiming.GpuTimer chromaTimer() {
        //? if device_chroma {
        return new HarnessChromaTimer();
        //?} else {
        /*return new HarnessGlTimeQuery();
        *///?}
    }

    @Override
    public void closeScreen() {
        ModernScreens.setScreen(null);
    }

    @Override
    public boolean mouseButton(int guiX, int guiY, boolean down) {
        HarnessMouse.leftButton(guiX, guiY, down);
        return true;
    }

    @Override
    public boolean key(Keys.Key key, boolean down, boolean ctrl) {
        HarnessKeyboard.key(key, down, ctrl);
        return true;
    }

    @Override
    public boolean character(char c, boolean afterKey) {
        return HarnessKeyboard.character(c);
    }

    @Override
    public boolean settingsOpen() {
        return SettingsMenu.current() instanceof MenuScreen;
    }

    @Override
    public MenuGame menu() {
        return new ModernMenuGame((text, problem) -> Albedo.get().platform().warn(text, problem));
    }

    @Override
    public void quit() {
        // The dev run of Architectury keeps two thread pools that are not daemons, so the JVM must stop when the game thread ends.
        Thread game = Thread.currentThread();
        Thread exit = new Thread(() -> {
            try {
                game.join();
            } catch (InterruptedException e) {
                return;
            }
            System.exit(0);
        }, "albedo-harness-exit");
        exit.setDaemon(true);
        exit.start();
        Minecraft.getInstance().stop();
    }

    @Override
    public void quiet() {
        HarnessOptions.quiet();
    }

    @Override
    public void setFov(int degrees) {
        HarnessOptions.setFov(degrees);
    }

    @Override
    public boolean drawSharpSky(Harness.SkyDraw d, SkyDone done) {
        //? if gl_fixed {
        /*return HarnessFixedSharpSky.draw(d, done);
        *///?}
        //? if renderpearl {
        return HarnessSharpSky.draw(d, done);
        //?} elif device_sky {
        /*return HarnessPrecompiledSharpSky.draw(d, done);
        *///?} elif gl_sky {
        /*return HarnessGlSharpSky.draw(d, done);
        *///?}
    }

    @Override
    public boolean skyBakePending() {
        dev.albedo.core.sky.SkyImage img = ModernSky.shaderPackInUse() ? null : Albedo.skyImage();
        //? if gl_fixed {
        /*return FixedSharpSky.pending(img);
        *///?}
        //? if renderpearl {
        return SharpSky.pending(img);
        //?} elif device_sky {
        /*return PrecompiledSharpSky.pending(img);
        *///?} elif gl_sky {
        /*return GlSharpSky.pending(img);
        *///?}
    }

    @Override
    public boolean cloudsDrawn() {
        if (HarnessOptions.cloudStatus() == CloudStatus.OFF) return false;
        Object renderer = HarnessOptions.cloudRenderer();
        return renderer == null || hasCloudCells(renderer);
    }

    /** Whether the cloud renderer holds the cells of clouds.png, which it draws nothing without; the dev run has Mojang names. */
    private static boolean hasCloudCells(Object renderer) {
        for (Field f : renderer.getClass().getDeclaredFields()) {
            if (!f.getType().getSimpleName().equals("TextureData")) continue;
            try {
                f.setAccessible(true);
                return f.get(renderer) != null;
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        }
        throw new IllegalStateException("the cloud renderer has no TextureData field");
    }
}
