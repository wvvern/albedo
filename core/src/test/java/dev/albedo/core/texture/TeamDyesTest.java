package dev.albedo.core.texture;

import dev.albedo.core.config.TeamColor;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TeamDyesTest {
    private static final int DYE = 0xFFA06540, WHITE = -1;
    // Two objects of the same value, as the leather layers of the equipment files.
    private static final Object CHEST = new StringBuilder("leather").toString(), LEGS = new StringBuilder("leather").toString();

    private final TeamDyes<String> dyes = new TeamDyes<String>();

    private void assertDraw(TeamColor team, Object layer, String copy, int color, String texture) {
        assertEquals(color, dyes.dye(team, layer, DYE));
        assertEquals(texture, dyes.texture("own", copy));
    }

    @Test
    void aPieceChangesItsDyeAndItsTextureInTheSameDraw() {
        assertDraw(TeamColor.RED, CHEST, null, DYE, "own");
        assertDraw(TeamColor.RED, CHEST, "red", DYE, "own");
        assertDraw(TeamColor.RED, CHEST, "red", WHITE, "red");
        assertDraw(TeamColor.BLUE, CHEST, "blue", DYE, "own");
        dyes.freed("red");
        assertDraw(TeamColor.RED, CHEST, null, DYE, "own");
        assertDraw(TeamColor.BLUE, CHEST, "blue", WHITE, "blue");
    }

    @Test
    void ironBootsWithoutACopyDoNotKeepTheLookFromALeatherChestplate() {
        for (int draw = 0; draw < 3; draw++) {
            assertDraw(TeamColor.RED, CHEST, "red", draw == 0 ? DYE : WHITE, draw == 0 ? "own" : "red");
            assertEquals("overlay", dyes.texture("own", "overlay"), "a texture without a dye");
            assertEquals("iron", dyes.texture("iron", null));
            dyes.end();
        }
    }

    @Test
    void leatherLeggingsWithoutACopyKeepTheirDyeNextToALeatherChestplate() {
        for (int draw = 0; draw < 3; draw++) {
            assertDraw(TeamColor.RED, CHEST, "red", draw == 0 ? DYE : WHITE, draw == 0 ? "own" : "red");
            assertDraw(TeamColor.RED, LEGS, null, DYE, "own");
            dyes.end();
        }
    }

    @Test
    void aDyeWithoutATextureEndsWithThePlayer() {
        dyes.dye(TeamColor.RED, CHEST, DYE);
        dyes.end();
        assertEquals("iron copy", dyes.texture("iron", "iron copy"));
        assertDraw(TeamColor.RED, CHEST, "red", DYE, "own");
    }
}
