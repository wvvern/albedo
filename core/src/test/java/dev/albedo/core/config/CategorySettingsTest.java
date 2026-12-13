package dev.albedo.core.config;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CategorySettingsTest {
    private static final Appearance RED = Appearance.solid(0xFFFF0000);
    private static final Rule LEAVES = new Rule("Leaves", Collections.singletonList("*leaves*"),
            Appearance.ORIGINAL.withAlpha(Appearance.Alpha.OPAQUE), EnumSet.of(Appearance.Field.ALPHA));

    @Test
    void vanillaLeavesTheGroupsAsTheyAre() {
        CategorySettings flat = new CategorySettings(RED, false, Collections.singletonList(LEAVES));
        Appearance leaves = flat.lookOf(LEAVES);
        CategorySettings vanilla = flat.withStyle(Appearance.Mode.ORIGINAL);
        assertEquals(Appearance.Mode.ORIGINAL, vanilla.style());
        assertEquals(Appearance.ORIGINAL, vanilla.lookOf(null));
        assertEquals(leaves, vanilla.lookOf(LEAVES));
        assertEquals(flat, vanilla.withStyle(Appearance.Mode.SOLID));
        assertEquals(Appearance.Mode.HIDDEN, vanilla.withStyle(Appearance.Mode.HIDDEN).lookOf(null).mode());
    }

    @Test
    void withoutGroupsVanillaIsAnOrdinaryStyle() {
        CategorySettings vanilla = new CategorySettings(RED, false, Collections.<Rule>emptyList()).withStyle(Appearance.Mode.ORIGINAL);
        assertFalse(vanilla.onlyGroups());
        assertEquals(Appearance.Mode.ORIGINAL, vanilla.appearance().mode());
        assertEquals(0xFFFF0000, vanilla.appearance().color(), "the color is there when the style comes back");
    }

    @Test
    void theStyleThatIsThereChangesNothing() {
        CategorySettings only = new CategorySettings(RED, false, true, Collections.singletonList(LEAVES));
        assertSame(only, only.withStyle(Appearance.Mode.ORIGINAL));
        CategorySettings flat = new CategorySettings(RED, false, Collections.singletonList(LEAVES));
        assertSame(flat, flat.withStyle(Appearance.Mode.SOLID));
    }

    @Test
    void withoutItsGroupsAVanillaPlaceIsReallyVanilla() {
        CategorySettings only = new CategorySettings(RED, false, true, Arrays.asList(LEAVES, LEAVES));
        CategorySettings none = only.withoutRules();
        assertTrue(none.rules().isEmpty());
        assertFalse(none.onlyGroups());
        assertEquals(Appearance.ORIGINAL, none.lookOf(null).withColor(0xFFFFFFFF));
        assertEquals(RED, new CategorySettings(RED, false, Collections.singletonList(LEAVES)).withoutRules().lookOf(null));
    }
}
