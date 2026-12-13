package dev.albedo.core.menu;

import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PictureTest {
    private final Deque<Runnable> work = new ArrayDeque<Runnable>();
    private final List<Throwable> errors = new ArrayList<Throwable>();
    private final List<String> painted = new ArrayList<String>();

    private Picture<String, String> picture(Picture.Painter<String, String> painter) {
        return new Picture<String, String>(work::add, errors::add, painter);
    }

    private final Picture<String, String> picture = picture((key, newest) -> {
        painted.add(key);
        return "picture of " + key;
    });

    private void finish() { while (!work.isEmpty()) work.remove().run(); }

    @Test
    void itIsKeptUntilItsKeyChanges() {
        assertNull(picture.of("a"));
        finish();
        assertEquals("picture of a", picture.of(new String("a")));
        assertEquals("a", picture.lastKey());
        assertTrue(work.isEmpty());
        assertEquals("picture of a", picture.of("b"), "the one before shows until the next one is ready");
        finish();
        assertEquals("picture of b", picture.of("b"));
    }

    @Test
    void onlyTheNewestKeyIsPainted() {
        for (String key : new String[]{"a", "b", "c"}) picture.of(key);
        assertEquals(1, work.size());
        finish();
        assertEquals(Arrays.asList("c"), painted);
    }

    @Test
    void oneThatBeganIsShownAlsoWhenASliderMovesOn() {
        List<String> newest = new ArrayList<String>();
        List<Picture<String, String>> self = new ArrayList<Picture<String, String>>();
        self.add(picture((key, next) -> {
            if (newest.isEmpty()) self.get(0).of("b");
            newest.add(next.get());
            return key;
        }));
        self.get(0).of("a");
        work.remove().run();
        assertEquals("a", self.get(0).of("b"));
        finish();
        assertEquals("b", self.get(0).of("b"));
        assertEquals(Arrays.asList("b", "b"), newest);
    }

    @Test
    void oneThatStoppedLeavesTheOneBefore() {
        Picture<String, String> stops = picture((key, newest) -> key.equals("b") ? null : key);
        stops.of("a");
        finish();
        stops.of("b");
        finish();
        assertEquals("a", stops.last());
        assertEquals("a", stops.lastKey());
    }

    @Test
    void anErrorDoesNotStopTheNextOne() {
        Picture<String, String> fails = picture((key, newest) -> {
            if (key.equals("a")) throw new NoClassDefFoundError("x");
            return key;
        });
        fails.of("a");
        finish();
        assertNull(fails.of("a"));
        assertTrue(work.isEmpty(), "it does not try the same again");
        assertEquals(1, errors.size());
        fails.of("b");
        finish();
        assertEquals("b", fails.of("b"));
    }
}
