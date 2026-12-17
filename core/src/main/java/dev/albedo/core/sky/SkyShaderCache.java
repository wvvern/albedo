package dev.albedo.core.sky;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;

public final class SkyShaderCache<T> {
    public static final int SIZE = 4;

    private final int size;
    private final Function<String, T> create;
    private final Consumer<T> close;
    private final Map<String, T> shaders = new LinkedHashMap<String, T>(8, 0.75f, true);

    public SkyShaderCache(int size, Function<String, T> create, Consumer<T> close) {
        this.size = size;
        this.create = create;
        this.close = close;
    }

    public T get(String steps) {
        T shader = shaders.get(steps);
        if (shader != null) return shader;
        shader = create.apply(steps);
        shaders.put(steps, shader);
        Iterator<T> oldest = shaders.values().iterator();
        while (shaders.size() > size) {
            close.accept(oldest.next());
            oldest.remove();
        }
        return shader;
    }
}
