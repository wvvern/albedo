package dev.albedo.legacy;

import com.mojang.authlib.GameProfile;
import dev.albedo.core.Albedo;
import dev.albedo.core.Keys;
import dev.albedo.core.config.Toggle;
import dev.albedo.core.dev.ChromaTiming;
import dev.albedo.core.dev.GlReadback;
import dev.albedo.core.dev.Harness;
import dev.albedo.core.dev.HarnessHost;
import dev.albedo.core.dev.HarnessLog;
import dev.albedo.core.dev.SkyDone;
import dev.albedo.legacy.harness.HarnessGame;
import dev.albedo.settingsui.game.MenuScreen;
import dev.albedo.settingsui.game.SettingsMenu;
import dev.albedo.settingsui.harness.LegacyMenuGame;
import dev.albedo.settingsui.harness.MenuGame;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityOtherPlayerMP;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.texture.ITextureObject;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.BufferUtils;
import org.lwjgl.LWJGLUtil;
import org.lwjgl.input.Keyboard;
import org.lwjgl.opengl.Display;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.IntBuffer;
import java.util.Arrays;
import java.util.List;

/** Development-only: what the test harness needs from the game (see {@link Harness}). */
public final class LegacyHarnessHost implements HarnessHost {
    /** The Windows virtual key of a typed character that has no key of its own. */
    private static final int VK_PACKET = 0xE7;
    private static final int X11_LEFT_BUTTON = 1;
    /** Parts of the lParam of a Windows key message: repeat count 1, the extended key, the bits of a key that goes up, the scancode. */
    private static final long REPEAT_ONE = 1L, EXTENDED_KEY = 1L << 24, KEY_UP_BITS = 3L << 30;
    private static final int SCANCODE_SHIFT = 16;
    /** The slot of the command replaceitem for slot.armor.chest. */
    private static final int CHEST_SLOT = 102;

    @Override
    public boolean inWorld() {
        return Game.world() != null && HarnessGame.player() != null;
    }

    @Override
    public void openWorld(String name) {
        HarnessGame.openFlatWorld(name);
    }

    /** Runs a command where {@code &} starts a color code, because the names of these versions take no JSON. */
    @Override
    public void runCommand(String command) {
        MinecraftServer server = Minecraft.getMinecraft().getIntegratedServer();
        if (server == null) {
            HarnessLog.fail("no singleplayer server");
            return;
        }
        server.addScheduledTask(() -> {
            List<EntityPlayerMP> players = HarnessGame.players(server);
            if (players.isEmpty()) HarnessLog.fail("no player for: " + command);
            else server.getCommandManager().executeCommand(players.get(0), command.replace('&', '\u00A7'));
        });
    }

    @Override
    public void addPlayer(int id, String name, double x, boolean sneaking, boolean armored) {
        EntityOtherPlayerMP player = new EntityOtherPlayerMP(Game.world(), new GameProfile(HarnessHost.profileId(id), name));
        player.setPosition(x, HarnessGame.player().posY, 1.5);
        player.setSneaking(sneaking);
        if (armored) player.replaceItemInInventory(CHEST_SLOT, new ItemStack(Item.getByNameOrId("iron_chestplate")));
        Game.world().addEntityToWorld(id, player);
    }

    @Override
    public void crack(int x, int y, int z, int stage) {
        HarnessGame.crack(x, y, z, stage);
    }

    @Override
    public void framePixels(Harness.FramePixels done) {
        Minecraft mc = Minecraft.getMinecraft();
        int w = mc.displayWidth, h = mc.displayHeight;
        done.accept(w, h, GlReadback.argbTopDown(readFrame(w, h), w, h));
    }

    /** The BGRA pixels of the frame of the game, from the bottom row up. */
    private static IntBuffer readFrame(int w, int h) {
        Minecraft mc = Minecraft.getMinecraft();
        if (OpenGlHelper.isFramebufferEnabled()) mc.getFramebuffer().bindFramebuffer(true);
        IntBuffer pixels = BufferUtils.createIntBuffer(w * h);
        GL11.glPixelStorei(GL11.GL_PACK_ALIGNMENT, 4);
        GL11.glReadPixels(0, 0, w, h, GL12.GL_BGRA, GL12.GL_UNSIGNED_INT_8_8_8_8_REV, pixels);
        return pixels;
    }

    @Override
    public void setHudVisible(boolean visible) {
        Minecraft.getMinecraft().gameSettings.hideGUI = !visible;
    }

    /** 1.8.9 has no command for the line above the hotbar, so the text goes where its packet puts it. */
    @Override
    public void overlay(String text) {
        Game.showMessage("\u00A7b" + text);
    }

    @Override
    public ChromaTiming.GpuTimer chromaTimer() {
        return new HarnessGpuTimer();
    }

    @Override
    public void closeScreen() {
        Minecraft.getMinecraft().displayGuiScreen(null);
    }

    /** Puts the events in the queue of the LWJGL 2 mouse of X11; the mouse of Windows has none that the harness can add to. */
    @Override
    public boolean mouseButton(int guiX, int guiY, boolean down) {
        if (!onLinux()) return false;
        int scale = new ScaledResolution(Minecraft.getMinecraft()).getScaleFactor();
        long nanos = Minecraft.getSystemTime() * 1_000_000L;
        try {
            Object display = field(Display.class, null, "display_impl");
            Object mouse = field(display.getClass(), display, "mouse");
            Method move = mouse.getClass().getDeclaredMethod("setCursorPos", boolean.class, int.class, int.class, long.class);
            move.setAccessible(true);
            move.invoke(mouse, false, guiX * scale + scale / 2, guiY * scale + scale / 2, nanos);
            Method button = mouse.getClass().getDeclaredMethod("handleButton", boolean.class, int.class, byte.class, long.class);
            button.setAccessible(true);
            button.invoke(mouse, false, X11_LEFT_BUTTON, (byte) (down ? 1 : 0), nanos);
            return true;
        } catch (ReflectiveOperationException e) {
            HarnessLog.fail("the LWJGL 2 window has no X11 mouse queue: " + e);
            return false;
        }
    }

    /**
     * Calls the handler of the key messages of the LWJGL 2 window, as Windows does, where LWJGL keeps the state of
     * Control itself; the LWJGL 2 key code is the scancode, with 0x80 for an extended key.
     */
    @Override
    public boolean key(Keys.Key key, boolean down, boolean ctrl) {
        if (onLinux()) return linuxKeyEvent(key.lwjgl2, down, 0, false);
        int virtualKey = virtualKey(key.lwjgl2);
        if (virtualKey < 0) return false;
        long lParam = REPEAT_ONE | (long) (key.lwjgl2 & 0x7F) << SCANCODE_SHIFT | (key.lwjgl2 >= 0x80 ? EXTENDED_KEY : 0L)
                | (down ? 0L : KEY_UP_BITS);
        return windowMessage("handleKeyButton", virtualKey, lParam);
    }

    /**
     * Calls the handler of the character messages of the LWJGL 2 window, as Windows does after a key goes down; Windows
     * sends a character with no key between a press and a release of VK_PACKET.
     */
    @Override
    public boolean character(char c, boolean afterKey) {
        // LWJGL 2 on Linux gives a character as the press of no key, as for a character of the input method. While a text
        // screen takes repeats, it goes in as a repeat: Minecraft.dispatchKeypresses of 1.8.9 reads the character of a press
        // of no key as a key code, so W would be F11 and @ would be F6, and it skips a repeat.
        if (onLinux()) return linuxKeyEvent(Keyboard.KEY_NONE, true, c, Keyboard.areRepeatEventsEnabled());
        if (!afterKey && !windowMessage("handleKeyButton", VK_PACKET, REPEAT_ONE)) return false;
        boolean sent = windowMessage("handleChar", c, REPEAT_ONE);
        if (!afterKey) windowMessage("handleKeyButton", VK_PACKET, REPEAT_ONE | KEY_UP_BITS);
        return sent;
    }

    @Override
    public boolean settingsOpen() {
        return SettingsMenu.current() instanceof MenuScreen;
    }

    @Override
    public MenuGame menu() {
        return new LegacyMenuGame((text, problem) -> Albedo.get().platform().warn(text, problem));
    }

    private static boolean windowMessage(String handler, long wParam, long lParam) {
        try {
            Object display = field(Display.class, null, "display_impl");
            Method method = display.getClass().getDeclaredMethod(handler, long.class, long.class, long.class);
            method.setAccessible(true);
            method.invoke(display, wParam, lParam, Minecraft.getSystemTime());
            return true;
        } catch (ReflectiveOperationException e) {
            HarnessLog.fail("the LWJGL 2 window has no Windows key messages: " + e);
            return false;
        }
    }

    /** Whether LWJGL 2 runs its X11 display, which reads the keys of X events and has no message handler to call. */
    private static boolean onLinux() {
        return LWJGLUtil.getPlatform() == LWJGLUtil.PLATFORM_LINUX;
    }

    /**
     * Puts a key event in the queue of the LWJGL 2 keyboard of X11, as its X event handler does, and the state of the key in
     * the buffer that Keyboard.isKeyDown reads; the time is in nanoseconds, as that of an X event.
     */
    private static boolean linuxKeyEvent(int code, boolean down, int character, boolean repeat) {
        try {
            Object display = field(Display.class, null, "display_impl");
            Object keyboard = field(display.getClass(), display, "keyboard");
            byte state = (byte) (down ? 1 : 0);
            if (code != Keyboard.KEY_NONE) ((byte[]) field(keyboard.getClass(), keyboard, "key_down_buffer"))[code] = state;
            Method put = keyboard.getClass().getDeclaredMethod("putKeyboardEvent", int.class, byte.class, int.class, long.class, boolean.class);
            put.setAccessible(true);
            put.invoke(keyboard, code, state, character, Minecraft.getSystemTime() * 1_000_000L, repeat);
            return true;
        } catch (ReflectiveOperationException e) {
            HarnessLog.fail("the LWJGL 2 window has no X11 key queue: " + e);
            return false;
        }
    }

    private static Object field(Class<?> owner, Object instance, String name) throws ReflectiveOperationException {
        Field field = owner.getDeclaredField(name);
        field.setAccessible(true);
        return field.get(instance);
    }

    /** The Windows virtual key that LWJGL 2 maps to the key code, or -1. */
    private static int virtualKey(int lwjglCode) {
        try {
            Method map = Class.forName("org.lwjgl.opengl.WindowsKeycodes").getDeclaredMethod("mapVirtualKeyToLWJGLCode", int.class);
            map.setAccessible(true);
            for (int vk = 1; vk < 256; vk++) if ((Integer) map.invoke(null, vk) == lwjglCode) return vk;
        } catch (ReflectiveOperationException e) {
            HarnessLog.fail("LWJGL 2 has no Windows key codes: " + e);
        }
        return -1;
    }

    @Override
    public void quit() {
        Minecraft.getMinecraft().shutdown();
    }

    @Override
    public void quiet() {
        Minecraft mc = Minecraft.getMinecraft();
        HarnessGame.mute();
        mc.gameSettings.pauseOnLostFocus = false;
        // The view bobbing of 1.8.9 tilts the camera of a falling player by up to 10 degrees, so that the camera does not look where the harness aims.
        mc.gameSettings.viewBobbing = false;
    }

    @Override
    public void setFov(int degrees) {
        Minecraft.getMinecraft().gameSettings.fovSetting = degrees;
    }

    @Override
    public boolean drawSharpSky(Harness.SkyDraw d, SkyDone done) {
        return HarnessSharpSky.draw(d, done);
    }

    @Override
    public List<String> hookNames() {
        return Arrays.asList(LegacyHooks.AFTER_SOLID, LegacyHooks.BEFORE_CLOUDS, LegacyHooks.TINT, LegacyHooks.SHADE, LegacyHooks.RELOAD_STEP,
                LegacyHooks.TEXTURE_UPLOAD, LegacyHooks.ELYTRA, LegacyHooks.HEAD_SLOT, LegacyHooks.PARTICLE_BITS, LegacyHooks.PARTICLE_TINT,
                LegacyHooks.TEAM_SKIN, LegacyHooks.TEAM_ARMOR, LegacyHooks.TEAM_DYE,
                Toggle.CAPE.key, Toggle.NAME_TAGS.key, Toggle.TITLES.key, Toggle.ACTION_BAR.key, Toggle.BOSS_BARS.key, Toggle.SCOREBOARD.key);
    }

    /** Reads the clouds texture back from the GPU, because a hidden look makes all of its pixels transparent. */
    @Override
    public boolean cloudsDrawn() {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.gameSettings.shouldRenderClouds() == 0) return false;
        ITextureObject clouds = mc.getTextureManager().getTexture(new ResourceLocation("textures/environment/clouds.png"));
        if (clouds == null) return false;
        GlStateManager.bindTexture(clouds.getGlTextureId());
        int width = GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_WIDTH);
        int height = GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_HEIGHT);
        IntBuffer pixels = BufferUtils.createIntBuffer(width * height);
        GL11.glGetTexImage(GL11.GL_TEXTURE_2D, 0, GL12.GL_BGRA, GL12.GL_UNSIGNED_INT_8_8_8_8_REV, pixels);
        for (int i = 0; i < width * height; i++) {
            if ((pixels.get(i) >>> 24) != 0) return true;
        }
        return false;
    }
}
