package dev.albedo.core.menu;

import dev.albedo.core.Category;
import dev.albedo.core.config.Appearance;
import dev.albedo.core.config.CategorySettings;
import dev.albedo.core.config.Presets;
import dev.albedo.core.config.Profile;
import dev.albedo.core.config.Rule;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ExceptionsTest {
    private static final Profile WHITE = Presets.all().get("quake-white").renamed("mine");
    private static final int RED = 0xFFA12722;

    private static Profile blocks(CategorySettings cs) { return WHITE.with(Category.BLOCKS, cs); }

    private static Appearance look(Exceptions.At at) { return at.place().lookOf(at.rule()); }

    @Test
    void theNameComesFromTheFirstTexture() {
        assertEquals("Red wool", Exceptions.nameOf("minecraft:red_wool"));
        assertEquals("Wool", Exceptions.nameOf("*wool*"));
        assertEquals("Creeper", Exceptions.nameOf("creeper/creeper"));
        assertEquals("", Exceptions.nameOf("/red|blue/"));
        assertEquals("", Exceptions.nameOf("*"));
        Exceptions.At at = Exceptions.withTexture(Exceptions.added(WHITE, Category.BLOCKS), Category.BLOCKS, "red_wool", "minecraft:red_wool", RED);
        assertEquals("Red wool", at.rule().name());
        at = Exceptions.withTexture(at, Category.BLOCKS, "stone", "minecraft:stone", 0xFF777777);
        assertEquals("Red wool", at.rule().name());
        assertEquals(Arrays.asList("red_wool", "stone"), at.rule().patterns());
        assertEquals("Red wool", Exceptions.owner(at.profile(), Category.BLOCKS, "minecraft:stone").displayName());
        assertEquals(Arrays.asList("stone"), Exceptions.withoutTexture(at, "red_wool").rule().patterns());
    }

    @Test
    void aNewOneHasTheStyleOfItsPlaceAndTheColorThatTheTextureHas() {
        Exceptions.At flat = Exceptions.withTexture(Exceptions.added(WHITE, Category.BLOCKS), Category.BLOCKS, "red_wool", "minecraft:red_wool", RED);
        assertEquals(Appearance.Mode.SOLID, look(flat).mode());
        assertEquals(0xFFFFFFFF, look(flat).color(), "all is white now");
        assertEquals(0, flat.index(), "it wins over the older ones");
        for (Appearance.Mode plain : new Appearance.Mode[]{Appearance.Mode.ORIGINAL, Appearance.Mode.HIDDEN}) {
            Profile p = blocks(WHITE.get(Category.BLOCKS).withStyle(plain));
            Exceptions.At tint = Exceptions.withTexture(Exceptions.added(p, Category.BLOCKS), Category.BLOCKS, "red_wool", "minecraft:red_wool", RED);
            assertEquals(Appearance.Mode.RECOLOR, look(tint).mode());
            assertEquals(RED, look(tint).color());
        }
    }

    @Test
    void whatThePlayerSetBeforeTheFirstTextureStays() {
        Exceptions.At at = Exceptions.added(WHITE, Category.BLOCKS);
        at = at.with(LookSetting.COLOR.with(at.place(), at.rule(), 0xFF00FF00).withName("Mine"));
        at = Exceptions.withTexture(at, Category.BLOCKS, "red_wool", "minecraft:red_wool", RED);
        assertEquals(0xFF00FF00, look(at).color());
        assertEquals("Mine", at.rule().name());
    }

    @Test
    void theFirstTextureAlsoGivesTheCategory() {
        Exceptions.At at = Exceptions.withTexture(Exceptions.added(WHITE, Category.BLOCKS), Category.FLUIDS,
                "water_still", "minecraft:water_still", RED);
        assertEquals(Category.FLUIDS, at.category());
        assertEquals(1, at.place().rules().size());
        assertEquals(WHITE.get(Category.BLOCKS), at.profile().get(Category.BLOCKS));
        assertEquals(WHITE, at.removed());
    }

    @Test
    void theStyleOfAnExceptionIsItsOwnAlsoWhereItIsTheOneOfItsPlace() {
        CategorySettings cs = WHITE.get(Category.BLOCKS);
        Rule leaves = cs.rules().get(0);
        assertEquals(Style.FLAT, Style.of(cs, leaves));
        Rule as = Style.AS_PLACE.in(cs, leaves);
        assertEquals(Style.AS_PLACE, Style.of(cs, as));
        Rule flat = Style.FLAT.in(cs, as);
        assertEquals(Style.FLAT, Style.of(cs, flat));
        assertEquals(Style.FLAT, Style.of(cs.withStyle(Appearance.Mode.RECOLOR), flat));
        assertEquals(Style.AS_PLACE, Style.of(cs, Style.AS_PLACE.in(cs, flat)));
    }

    @Test
    void aSettingOfAnExceptionGoesBackToItsBase() {
        CategorySettings base = WHITE.get(Category.BLOCKS);
        Rule leaves = base.rules().get(0);
        Rule red = LookSetting.COLOR.with(base, leaves, RED);
        Rule rainbow = LookSetting.RAINBOW_SPEED.with(base, LookSetting.RAINBOW.with(base, red, 40), 80);
        assertEquals(40, LookSetting.RAINBOW.get(base, rainbow));
        // The place has a new color, which the exception takes again.
        CategorySettings black = LookSetting.COLOR.in(Category.BLOCKS).with(WHITE, 0xFF000000).get(Category.BLOCKS);
        Rule again = LookSetting.COLOR.reset(black, rainbow, base, leaves);
        assertEquals(0xFF000000, LookSetting.COLOR.get(black, again));
        again = LookSetting.RAINBOW.reset(black, again, base, leaves);
        assertEquals(80, LookSetting.RAINBOW_SPEED.get(black, again), "one row is one setting");
        assertEquals(leaves, LookSetting.RAINBOW_SPEED.reset(black, again, base, leaves));
        Rule keeps = LookSetting.SEE_THROUGH.with(base, leaves, Appearance.Alpha.KEEP);
        assertEquals(leaves, LookSetting.SEE_THROUGH.reset(base, keeps, base, leaves));
    }

    @Test
    void theSameExceptionIsFoundAgainByItsTexturesOrItsName() {
        Rule a = rule("A", "a"), b = rule("B", "b"), c = rule("C", "c");
        assertEquals(Arrays.toString(new int[]{-1, 2, 0, 1}), Arrays.toString(Exceptions.pairs(
                Arrays.asList(rule("New", "new"), rule("Renamed", "c"), a.withPatterns(Arrays.asList("a", "more")), b), Arrays.asList(a, b, c))));
        assertEquals(Arrays.toString(new int[]{0, 1}), Arrays.toString(Exceptions.pairs(Arrays.asList(a, a), Arrays.asList(a, a))));
        assertTrue(Exceptions.pairs(Arrays.asList(rule("", "x")), Arrays.asList(rule("", "y")))[0] < 0);
    }

    static Rule rule(String name, String pattern) {
        return new Rule(name, Collections.singletonList(pattern), Appearance.solid(RED), false);
    }
}
