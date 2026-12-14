package dev.albedo.core.texture;

import dev.albedo.core.Category;
import dev.albedo.core.PixelBuffer;
import dev.albedo.core.Policy;
import dev.albedo.core.config.Appearance;
import dev.albedo.core.config.Chroma;
import dev.albedo.core.config.Teams;

import java.util.Collections;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Every loaded texture with a copy of its original pixels, safe for the worker threads that load textures on modern versions:
 * record and forget lock the store, and repaint does not lock, because record puts a new entry in place of an old one and
 * never changes an entry that a repaint can read.
 */
public final class TextureStore {
    /** How an adapter writes new pixels into a loaded texture on the client thread. */
    public interface Upload {
        /**
         * @param pixels the new pixels, the same size as the original
         * @return false when a reload has replaced the texture
         */
        boolean upload(PixelBuffer pixels) throws Exception;

        /**
         * Whether the adapter adds the hue of moving Chroma colors to this texture in each frame, so that a paint leaves the
         * hue out: with a GPU pass for an atlas sprite, and with {@link #move} for the cracks.
         */
        default boolean gpuHue() {
            return false;
        }

        /** Whether only a resource reload can change the texture, which then has no {@link #upload}. */
        default boolean reloadOnly() {
            return false;
        }
    }

    /** The upload for a texture type from a different mod. */
    public static final Upload RELOAD_ONLY = new Upload() {
        @Override
        public boolean upload(PixelBuffer pixels) {
            throw new IllegalStateException("a reload-only texture has no upload");
        }

        @Override
        public boolean reloadOnly() {
            return true;
        }
    };

    public static final class Result {
        public final int repainted;
        /** Textures whose new look needs a resource reload, because their upload failed or is {@link #RELOAD_ONLY}. */
        public final int needReload;
        /** Textures that only a resource reload can make see-through, which is no failure: {@link Layout#needsReload}. */
        public final int seeThrough;

        Result(int repainted, int needReload, int seeThrough) {
            this.repainted = repainted;
            this.needReload = needReload;
            this.seeThrough = seeThrough;
        }
    }

    static final class Entry {
        final Layout layout;
        final PixelBuffer.Heap original;
        final Upload upload;
        /** The {@link Layout#averages} of the original. */
        final Map<TextureKey, Integer> averages;
        /** True for a skin, cape or elytra that the game downloads, which a resource reload cannot change. */
        final boolean downloaded;
        /** The part of a player that the texture covers, or null. */
        final Teams.Part part;
        /** The looks that the game loaded the texture with, or null. */
        final List<Appearance> loaded;
        private volatile Boolean seeThrough;
        /** One reference, so that a reader sees the looks and the GPU hue of one paint. */
        private volatile Painted painted;

        Entry(Layout layout, PixelBuffer.Heap original, Upload upload, List<Appearance> applied, boolean downloaded) {
            this.layout = layout;
            this.original = original;
            this.upload = upload;
            this.averages = layout.averages(original);
            this.downloaded = downloaded;
            this.part = TextureClassifier.partOf(layout.key());
            this.loaded = applied;
            this.painted = new Painted(applied, upload.gpuHue());
        }

        /** Whether the see-through parts of the texture can look another way, which those of an opaque block cannot. */
        boolean seeThrough() {
            Boolean known = seeThrough;
            if (known == null) seeThrough = known = layout.seeThrough(original);
            return known;
        }

        long bytes() { return 4L * original.width() * original.height(); }

        Painted painted() { return painted; }

        void painted(List<Appearance> looks, boolean gpuHue) {
            painted = new Painted(looks, gpuHue);
        }

        void markDirty() {
            painted = new Painted(null, painted.gpuHue);
        }

        /** Whether the look of the texture itself hides it now. */
        boolean hidden() {
            List<Appearance> looks = painted.looks;
            return looks != null && looks.get(0).mode() == Appearance.Mode.HIDDEN;
        }

        boolean stale(boolean gpuHueNow) {
            return painted.gpuHue != gpuHueNow;
        }
    }

    static final class Painted {
        final List<Appearance> looks;
        final boolean gpuHue;
        /** The texture with its moving colors, which {@link TextureStore#move} makes at its first call. */
        private Thumbnail moving;

        Painted(List<Appearance> looks, boolean gpuHue) {
            this.looks = looks;
            this.gpuHue = gpuHue;
        }

        boolean movesOnGpu() {
            if (!gpuHue) return false;
            if (looks == null) return true;
            for (Appearance a : looks) if (a.chromaMoves()) return true;
            return false;
        }
    }

    /** Above this many bytes of original pixels (very large resource packs), changes fall back to a reload. */
    static final long DEFAULT_BUDGET = 128L << 20;

    private final long budget;
    /** By texture name, because some textures share a key, for example the OptiFine connected textures of one block. */
    private final Map<String, Entry> entries = new ConcurrentHashMap<String, Entry>();
    private final AtomicLong bytes = new AtomicLong();
    /** Bytes of the downloaded textures, which are not in the budget because only a repaint can change them. */
    private final AtomicLong downloadedBytes = new AtomicLong();
    private final TextureCatalog catalog = new TextureCatalog();
    /** Names of textures that did not fit in the budget until a smaller record of the same name. */
    private final Set<String> overBudget = Collections.newSetFromMap(new ConcurrentHashMap<String, Boolean>());
    /** Set on the thread that repaints, so that a load hook that the upload runs does not record the texture again. */
    private final ThreadLocal<Boolean> repainting = new ThreadLocal<Boolean>();

    private final AtomicInteger paints = new AtomicInteger();
    /** Counts each record and drop of any texture, for the cache of {@link #movingChroma}. */
    private final AtomicInteger changes = new AtomicInteger();
    /** As {@link #changes}, but without the skins and capes that come while the game runs. */
    private final AtomicInteger packChanges = new AtomicInteger();
    /** The categories with a key whose kept textures all have GPU hue, stamped with {@link #changes}. */
    private final Stamped<Set<Category>> movingChroma = new Stamped<Set<Category>>();

    public TextureStore() {
        this(DEFAULT_BUDGET);
    }

    TextureStore(long budget) {
        this.budget = budget;
    }

    /** Whether every changeable texture has its original, so that {@link #repaint} can reach all of them. */
    public boolean complete() {
        return overBudget.isEmpty();
    }

    /** True on the thread of a running {@link #repaint}, where load hooks must leave the image alone. */
    public boolean repainting() {
        return Boolean.TRUE.equals(repainting.get());
    }

    /**
     * Keeps a copy of {@code image} before the caller changes it, unless no setting changes it or {@code upload} is null.
     *
     * @param name the texture name, for example "minecraft:blocks/stone", which replaces a kept texture of that name
     * @param upload null for a copy that must not replace the kept texture, for example a skin placeholder
     * @param applied the looks the caller gives the image now, from {@link Layout#looks}, or null when they are not known
     * @return true when the store keeps the texture, which it does not for a texture over the budget
     */
    public boolean record(String name, Layout layout, PixelBuffer image, Upload upload, List<Appearance> applied) {
        if (layout.key().category() == Category.OTHER || upload == null) return false;
        boolean downloaded = TextureClassifier.isDownloaded(name);
        Entry next = new Entry(layout, PixelBuffer.Heap.copyOf(image), upload, applied, downloaded);
        synchronized (this) { // worker threads record at the same time on modern versions
            Entry before = entries.get(name);
            long delta = next.bytes() - (before == null ? 0 : before.bytes());
            if (downloaded) {
                downloadedBytes.addAndGet(delta);
            } else {
                if (bytes.get() + delta > budget) {
                    overBudget.add(name);
                    if (before != null) forget(name, before); // the image of the resource packs before the reload
                    return false;
                }
                overBudget.remove(name);
                bytes.addAndGet(delta);
            }
            entries.put(name, next);
            changes.incrementAndGet();
            if (!downloaded) packChanges.incrementAndGet();
            if (next.painted().movesOnGpu() || before != null && before.painted().movesOnGpu()) paints.incrementAndGet();
            catalog.replace(before, next);
        }
        return true;
    }

    public long downloadedBytes() {
        return downloadedBytes.get();
    }

    public void invalidate(String name) {
        Entry e = entries.get(name);
        if (e != null) e.markDirty();
    }

    public void invalidateGpuHue() {
        for (Entry e : entries.values()) {
            if (e.stale(e.upload.gpuHue())) e.markDirty();
        }
    }

    public Result repaint(Policy policy) {
        int repainted = 0, needReload = 0, seeThrough = 0;
        boolean moved = false;
        repainting.set(Boolean.TRUE);
        try {
            for (Map.Entry<String, Entry> e : entries.entrySet()) {
                Entry entry = e.getValue();
                List<Appearance> want = entry.layout.looks(policy);
                Painted now = entry.painted();
                if (want.equals(now.looks)) continue;
                if (entry.upload.reloadOnly()) {
                    needReload++;
                    continue;
                }
                if (entry.layout.needsReload(want) && !want.equals(entry.loaded)) {
                    entry.painted(want, now.gpuHue); // one reload for it is enough
                    seeThrough++;
                    continue;
                }
                boolean gpuHue = entry.upload.gpuHue();
                // With the hue from the GPU, the pixels do not depend on the Chroma speed, so only the texels change.
                if (now.gpuHue && gpuHue && onlySpeedChanges(now.looks, want)) {
                    entry.painted(want, true);
                    moved = true;
                    continue;
                }
                moved |= now.movesOnGpu();
                try {
                    PixelBuffer.Heap pixels = entry.original.copy();
                    entry.layout.paint(want, pixels, gpuHue);
                    if (entry.upload.upload(pixels)) {
                        entry.painted(want, gpuHue);
                        moved |= entry.painted().movesOnGpu();
                        repainted++;
                    } else {
                        forget(e.getKey(), entry);
                    }
                } catch (Exception ex) {
                    // A reload cannot change a downloaded texture, so the store lets it keep its look.
                    if (entry.downloaded) forget(e.getKey(), entry);
                    else needReload++;
                }
            }
        } finally {
            repainting.remove();
            if (moved) paints.incrementAndGet();
        }
        return new Result(repainted, needReload, seeThrough);
    }

    static boolean onlySpeedChanges(List<Appearance> before, List<Appearance> after) {
        if (before == null || before.size() != after.size()) return false;
        for (int i = 0; i < after.size(); i++) {
            Appearance a = before.get(i), b = after.get(i);
            if (a.chromaMoves() != b.chromaMoves()) return false;
            Chroma c = b.chroma().withSpeed(a.chroma().speed());
            if (!a.equals(b.withEffects(b.bevel(), b.outline(), c))) return false;
        }
        return true;
    }

    /**
     * A number that changes after each record, drop and repaint of a texture whose Chroma colors move on the GPU, so that
     * an adapter knows when to read the {@link #chromaTexels} again (a downloaded skin does not change it).
     */
    public int paints() {
        return paints.get();
    }

    /**
     * Whether the GPU pass moves the Chroma colors of some kind of texture in a category: a key whose kept textures all
     * have GPU hue, where a key that also has a stand-alone texture without it does not count because the game draws that one.
     */
    public boolean movingChroma(Category category) {
        return movingChroma.get(changes.get(), this::movingChromaCategories).contains(category);
    }

    private Set<Category> movingChromaCategories() {
        Map<TextureKey, Boolean> keys = new HashMap<TextureKey, Boolean>();
        for (Entry e : entries.values()) {
            Boolean before = keys.get(e.layout.key());
            keys.put(e.layout.key(), (before == null || before) && e.upload.gpuHue());
        }
        Set<Category> moving = EnumSet.noneOf(Category.class);
        for (Map.Entry<TextureKey, Boolean> k : keys.entrySet()) if (k.getValue()) moving.add(k.getKey().category());
        return moving;
    }

    /**
     * Puts the {@link ChromaTexels} of one frame of a texture into {@code out}, for the look that the texture has in the
     * game, when its upload has {@link Upload#gpuHue}.
     *
     * @param w the width of one frame in the atlas
     * @param h the height of one frame in the atlas
     * @return false when the texture is not kept, has no GPU hue or has no moving colors, which leaves {@code out} as it is
     */
    public boolean chromaTexels(String name, int w, int h, int[] out) {
        Entry entry = entries.get(name);
        if (entry == null) return false;
        Painted now = entry.painted();
        return now.gpuHue && now.looks != null && entry.layout.chromaTexels(now.looks, entry.original, w, h, out);
    }

    /**
     * Uploads a stand-alone texture with its moving Chroma colors of a moment, for one whose upload has {@link Upload#gpuHue}
     * although no GPU pass reaches it. Any other texture and one with no moving colors stay as they are.
     *
     * @param turns the part of a turn for each speed, from {@link Chroma#turns}
     */
    public void move(String name, float[] turns) throws Exception {
        Entry entry = entries.get(name);
        Painted now = entry == null ? null : entry.painted();
        if (now == null || now.looks == null || !now.movesOnGpu()) return;
        if (now.moving == null) {
            PixelBuffer.Heap pixels = entry.original.copy();
            int[] texels = new int[pixels.argb().length];
            entry.layout.paint(now.looks, pixels, true);
            entry.layout.chromaTexels(now.looks, entry.original, pixels.width(), pixels.height(), texels);
            now.moving = new Thumbnail(pixels, texels, 0);
        }
        repainting.set(Boolean.TRUE);
        try {
            if (!entry.upload.upload(now.moving.at(turns))) forget(name, entry);
        } finally {
            repainting.remove();
        }
    }

    /** A number that changes after each record and drop of a texture of the resource packs. */
    int packChanges() {
        return packChanges.get();
    }

    /** The kept textures by name, where a texture never changes after it is there. */
    Map<String, Entry> entries() {
        return entries;
    }

    /** What the store keeps of a texture, or null; a new load of the texture makes a new entry. */
    Entry entry(String name) {
        return entries.get(name);
    }

    /** A copy of the original pixels of a texture, or null when the store does not keep it. */
    PixelBuffer.Heap original(String name) {
        Entry entry = entry(name);
        return entry == null ? null : entry.original.copy();
    }

    public synchronized void forget(String name) {
        Entry e = entries.get(name);
        if (e != null) forget(name, e);
        overBudget.remove(name);
    }

    private synchronized void forget(String name, Entry entry) {
        if (entries.remove(name, entry)) {
            changes.incrementAndGet();
            if (!entry.downloaded) packChanges.incrementAndGet();
            if (entry.painted().movesOnGpu()) paints.incrementAndGet();
            (entry.downloaded ? downloadedBytes : bytes).addAndGet(-entry.bytes());
            catalog.remove(entry);
        }
    }

    public Map<String, Integer> catalog(Category category) {
        return catalog.view(category, entries);
    }

    public Map<String, Integer> itemBits() {
        return catalog.itemBits(entries);
    }

    public static Upload intoArray(final int[] target) {
        return pixels -> {
            ((PixelBuffer.Heap) pixels).copyInto(target);
            return true;
        };
    }
}
