package dev.albedo.core.config;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class JsonTest {
    @Test
    void textThatNestsTooDeepIsAnErrorAndDoesNotOverflowTheStack() {
        assertThrows(IllegalArgumentException.class, () -> Json.parse(nested(100_000)));
        assertEquals(nested(40), Json.write(Json.parse(nested(40))).replaceAll("\\s", ""));
    }

    @Test
    void neighborsDoNotAddToTheDepth() {
        StringBuilder many = new StringBuilder("[");
        for (int i = 0; i < 200; i++) many.append("[],");
        assertEquals(200, ((List<?>) Json.parse(many.append("]").toString())).size());
    }

    private static String nested(int levels) {
        StringBuilder text = new StringBuilder();
        for (int i = 0; i < levels; i++) text.append('[');
        for (int i = 0; i < levels; i++) text.append(']');
        return text.toString();
    }
}
