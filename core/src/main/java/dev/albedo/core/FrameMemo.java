package dev.albedo.core;

import java.util.IdentityHashMap;
import java.util.Map;
import java.util.function.Function;

/** Answers of one frame by key identity, for a question that the game asks for each draw of the same thing. Not thread-safe. */
public final class FrameMemo<K, V> {
    /** A crowd larger than this is no frame of the game, so the answers start again. */
    private static final int MOST = 1024;
    private static final Object NONE = new Object();

    private final Function<K, V> answer;
    private final Map<K, Object> answers = new IdentityHashMap<K, Object>();

    public FrameMemo(Function<K, V> answer) {
        this.answer = answer;
    }

    @SuppressWarnings("unchecked")
    public V get(K key) {
        Object known = answers.get(key);
        if (known == null) {
            if (answers.size() >= MOST) answers.clear();
            V v = answer.apply(key);
            answers.put(key, v == null ? NONE : v);
            return v;
        }
        return known == NONE ? null : (V) known;
    }

    /** At the end of a frame, when the answers can change. */
    public void clear() {
        answers.clear();
    }
}
