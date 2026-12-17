package dev.albedo.core.texture;

import dev.albedo.core.Category;
import dev.albedo.core.PixelBuffer;
import dev.albedo.core.Policy;
import dev.albedo.core.config.Appearance;
import dev.albedo.core.config.TeamColor;
import dev.albedo.core.config.Teams;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import static dev.albedo.core.texture.TextureFixtures.GRAY;
import static dev.albedo.core.texture.TextureFixtures.filled;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

class TeamTexturesTest {
    private static final String SKIN = "minecraft:skins/ab12";
    private static final Teams SOLID = Teams.OFF.withOn(true).withLook(Appearance.solid(0xFFFFFFFF));

    private final TextureStore store = new TextureStore();
    private final Map<Integer, PixelBuffer.Heap> live = new TreeMap<Integer, PixelBuffer.Heap>();
    private final List<String> warnings = new ArrayList<String>();
    private boolean broken;
    private long nanos, paintNanos;
    private long now = TeamTextures.SWEEP_MS;
    private final TeamTextures<Integer> copies = new TeamTextures<Integer>(new TeamTextures.Backend<Integer>() {
        @Override
        public Integer make(int slot, PixelBuffer.Heap pixels) {
            if (broken) throw new IllegalStateException("no texture");
            assertNull(live.put(slot, pixels), "the slot is free");
            nanos += paintNanos;
            return slot;
        }

        @Override
        public void free(Integer texture) {
            assertNotNull(live.remove(texture), "freed once");
        }
    }, () -> nanos);

    TeamTexturesTest() {
        load(SKIN, Appearance.ORIGINAL);
        frame(SOLID);
    }

    private void load(String name, Appearance look) {
        PixelBuffer.Heap image = filled(2, 1, GRAY);
        image.setArgb(1, 0, 0);
        store.record(name, Layout.of(name), image, new TextureFixtures.FakeUpload(), Collections.singletonList(look));
    }

    private void frame(Teams teams) {
        copies.update(teams, now, (message, e) -> warnings.add(message));
    }

    private Integer get(TeamColor team) {
        return copies.get(store, SKIN, team);
    }

    @Test
    void eachTeamGetsOneCopyInItsColorFromTheNextFrameOn() {
        assertNull(get(TeamColor.RED), "nothing is made while the game draws");
        assertNull(get(TeamColor.RED));
        assertNull(get(TeamColor.BLUE));
        frame(SOLID);
        assertEquals(2, live.size());
        PixelBuffer.Heap red = live.get(get(TeamColor.RED));
        assertEquals(TeamColor.RED.argb, red.getArgb(0, 0));
        assertEquals(0, red.getArgb(1, 0) >>> 24, "holes stay");
        assertEquals(TeamColor.BLUE.argb, live.get(get(TeamColor.BLUE)).getArgb(0, 0));
        assertNull(copies.get(store, "minecraft:skins/unknown", TeamColor.RED));
    }

    @Test
    void aChangeOfTheTeamLookMakesNewCopiesInTheSameSlots() {
        get(TeamColor.RED);
        get(TeamColor.BLUE);
        frame(SOLID);
        frame(SOLID.withColor(TeamColor.RED, 0xFF112233));
        assertNull(get(TeamColor.RED));
        assertEquals(1, get(TeamColor.BLUE), "the other teams keep their copies");
        frame(SOLID.withColor(TeamColor.RED, 0xFF112233));
        assertEquals(0, get(TeamColor.RED), "the lowest slot");
        assertEquals(0xFF112233, live.get(0).getArgb(0, 0));
        frame(Teams.OFF);
        assertEquals(0, live.size(), "off frees all");
    }

    @Test
    void aCopyThatNothingDrawsIsFreed() {
        get(TeamColor.RED);
        frame(SOLID);
        sweep();
        assertEquals(1, live.size(), "used since the last sweep");
        get(TeamColor.RED);
        sweep();
        assertEquals(1, live.size());
        sweep();
        assertEquals(0, live.size());
    }

    private void sweep() {
        now += TeamTextures.SWEEP_MS;
        frame(SOLID);
    }

    @Test
    void aReleasedOrReloadedTextureLeavesItsCopyUnused() {
        get(TeamColor.RED);
        frame(SOLID);
        load(SKIN, Appearance.ORIGINAL);
        assertNull(get(TeamColor.RED), "a new image needs a new copy");
        frame(SOLID);
        assertEquals(1, get(TeamColor.RED));
        store.forget(SKIN);
        assertNull(get(TeamColor.RED));
        sweep();
        sweep();
        assertEquals(0, live.size());
    }

    @Test
    void aHiddenTextureStaysHidden() {
        store.repaint(TextureFixtures.policy(Category.PLAYERS, Appearance.of(Appearance.Mode.HIDDEN)));
        assertNull(get(TeamColor.RED));
        frame(SOLID);
        assertEquals(0, live.size());
        store.repaint(Policy.DISABLED);
        get(TeamColor.RED);
        frame(SOLID);
        assertNotNull(get(TeamColor.RED));
    }

    @Test
    void onlyWhatPlayersWearGetsACopy() {
        String[][] worn = {
            {"SKIN", "minecraft:skins/ab12"}, {"SKIN", "minecraft:textures/entity/steve.png"},
            {"SKIN", "minecraft:textures/entity/player/wide/zuri.png"},
            {"CAPE", "minecraft:capes/ab12"}, {"ARMOR", "minecraft:elytra/ab12"}, {"ARMOR", "minecraft:textures/entity/elytra.png"},
            {"ARMOR", "minecraft:textures/models/armor/leather_layer_1_overlay.png"}, {"ARMOR", "mod:textures/models/armor/steel_layer_2.png"},
            {"ARMOR", "minecraft:textures/entity/equipment/humanoid_leggings/iron.png"},
            {"ARMOR", "minecraft:textures/entity/equipment/wings/elytra.png"},
            {"null", "minecraft:textures/entity/creeper/creeper.png"}, {"null", "minecraft:textures/entity/equipment/horse_body/iron.png"},
            {"null", "minecraft:textures/misc/enchanted_item_glint.png"}, {"null", "minecraft:item/elytra"},
        };
        for (String[] w : worn) assertEquals(w[0], String.valueOf(TextureClassifier.partOf(TextureClassifier.classify(w[1]))), w[1]);
        frame(SOLID.with(Teams.Part.SKIN, false));
        get(TeamColor.RED);
        frame(SOLID.with(Teams.Part.SKIN, false));
        assertEquals(0, live.size(), "the filter leaves skins out");
    }

    @Test
    void aFullLobbyIsPaintedOverSomeFrames() {
        for (int i = 0; i < 20; i++) {
            load("minecraft:skins/" + i, Appearance.ORIGINAL);
            copies.get(store, "minecraft:skins/" + i, TeamColor.RED);
        }
        paintNanos = TeamTextures.PAINT_NANOS / 4;
        frame(SOLID);
        assertEquals(4, live.size());
        paintNanos = TeamTextures.PAINT_NANOS * 5;
        frame(SOLID);
        assertEquals(5, live.size(), "one copy that takes longer than the time of a frame");
        paintNanos = 0;
        frame(SOLID);
        assertEquals(20, live.size());
    }

    @Test
    void aFailureWarnsOnceAndKeepsTheTextureOfTheGame() {
        broken = true;
        get(TeamColor.RED);
        frame(SOLID);
        assertNull(get(TeamColor.RED));
        frame(SOLID);
        assertEquals(1, warnings.size());
        frame(Teams.OFF);
        broken = false;
        frame(SOLID);
        get(TeamColor.RED);
        frame(SOLID);
        assertNotNull(get(TeamColor.RED), "off and on again tries again");
        assertEquals(1, warnings.size());
    }
}
