package dev.albedo.core.menu;

import dev.albedo.core.PixelBuffer;
import dev.albedo.core.config.Presets;
import dev.albedo.core.config.Profile;

import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Executor;
import java.util.function.Consumer;

/**
 * Small photos of a world in the built-in profiles, which are in the mod. A profile that the player changed has none, because
 * its photo would show something else.
 */
public final class Photos {
    /** Reads the image of a file, which the core has no library for. */
    public interface Reader {
        PixelBuffer.Heap read(InputStream file) throws IOException;
    }

    private static final String FOLDER = "/assets/albedo/photos/";

    private final Reader reader;
    private final Executor worker;
    private final Consumer<Throwable> errors;
    private final Map<String, PixelBuffer.Heap> photos = new HashMap<String, PixelBuffer.Heap>();
    private final Set<String> broken = new HashSet<String>();
    private Profile last;
    private String lastName;

    Photos(Reader reader, Executor worker, Consumer<Throwable> errors) {
        this.reader = reader;
        this.worker = worker;
        this.errors = errors;
    }

    /** Whether a profile has a photo, which {@link #of} can still be reading. One that cannot be read counts as none. */
    public boolean has(Profile p) {
        String name = name(p);
        synchronized (photos) {
            return name != null && !broken.contains(name);
        }
    }

    /** The photo of a profile, or null while it is not ready and for a profile without one. */
    public PixelBuffer.Heap of(Profile p) {
        String name = name(p);
        if (name == null) return null;
        synchronized (photos) {
            if (photos.containsKey(name)) return photos.get(name);
            photos.put(name, null);
        }
        worker.execute(() -> read(name));
        return null;
    }

    private void read(String name) {
        try (InputStream in = Photos.class.getResourceAsStream(FOLDER + name + ".jpg")) {
            PixelBuffer.Heap photo = reader.read(in);
            synchronized (photos) {
                photos.put(name, photo);
            }
        } catch (IOException | RuntimeException | LinkageError e) {
            synchronized (photos) {
                broken.add(name);
            }
            errors.accept(e);
        }
    }

    private String name(Profile p) {
        if (p == last) return lastName;
        Profile own = Presets.all().get(p.name()), base = p.equals(own) ? own : Presets.baseOf(p);
        boolean same = base != null && Changes.of(p, base).isEmpty() && Photos.class.getResource(FOLDER + base.name() + ".jpg") != null;
        last = p;
        return lastName = same ? base.name() : null;
    }
}
