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
    void aCrowdLargerThanAFrameStartsAgain() {
        AtomicInteger asked = new AtomicInteger();
        FrameMemo<Object, Object> memo = new FrameMemo<Object, Object>(o -> {
            asked.incrementAndGet();
            return o;
        });
        for (int i = 0; i < 5000; i++) memo.get(new Object());
        assertEquals(5000, asked.get());
    }
}
