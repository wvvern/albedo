package dev.albedo.core;

import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class FrameMemoTest {
    @Test
    void eachKeyIsAnsweredOnceAFrameWithTheSameAnswer() {
        AtomicInteger asked = new AtomicInteger();
        FrameMemo<String, Integer> memo = new FrameMemo<String, Integer>(s -> {
            asked.incrementAndGet();
            return s.isEmpty() ? null : s.length();
        });
        String a = "abc", none = "";
        for (int i = 0; i < 10; i++) {
            assertEquals(3, memo.get(a));
            assertNull(memo.get(none));
        }
        assertEquals(2, asked.get());
        memo.clear();
        assertEquals(3, memo.get(a));
        assertEquals(3, asked.get());
    }

    @Test
    void aCrowdLargerThanTheMemoStartsItAgain() {
        AtomicInteger asked = new AtomicInteger();
        FrameMemo<Object, Integer> memo = new FrameMemo<Object, Integer>(o -> asked.incrementAndGet());
        Object first = new Object();
        memo.get(first);
        for (int i = 0; i < 5000; i++) memo.get(new Object());
        assertEquals(5002, memo.get(first));
    }
}
