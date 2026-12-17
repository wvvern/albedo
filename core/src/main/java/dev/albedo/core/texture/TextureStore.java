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

public final class TextureStore {
    public interface Upload {
        boolean upload(PixelBuffer pixels) throws Exception;

        default boolean gpuHue() {
            return false;
        }

        default boolean reloadOnly() {
            return false;
        }
    }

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
        public final int needReload;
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
        final Map<TextureKey, Integer> averages;
        final boolean downloaded;
        final Teams.Part part;
        final List<Appearance> loaded;
        private volatile Boolean seeThrough;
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

    static final long DEFAULT_BUDGET = 128L << 20;

    private final long budget;
    private final Map<String, Entry> entries = new ConcurrentHashMap<String, Entry>();
    private final AtomicLong bytes = new AtomicLong();
    private final AtomicLong downloadedBytes = new AtomicLong();
    private final TextureCatalog catalog = new TextureCatalog();
    private final Set<String> overBudget = Collections.newSetFromMap(new ConcurrentHashMap<String, Boolean>());
    private final ThreadLocal<Boolean> repainting = new ThreadLocal<Boolean>();

    private final AtomicInteger paints = new AtomicInteger();
    private final AtomicInteger changes = new AtomicInteger();
    private final AtomicInteger packChanges = new AtomicInteger();
    private final Stamped<Set<Category>> movingChroma = new Stamped<Set<Category>>();

    public TextureStore() {
        this(DEFAULT_BUDGET);
    }

    TextureStore(long budget) {
        this.budget = budget;
    }

    public boolean complete() {
        return overBudget.isEmpty();
    }

    public boolean repainting() {
        return Boolean.TRUE.equals(repainting.get());
    }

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

    public int paints() {
        return paints.get();
    }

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

    public boolean chromaTexels(String name, int w, int h, int[] out) {
        Entry entry = entries.get(name);
        if (entry == null) return false;
        Painted now = entry.painted();
        return now.gpuHue && now.looks != null && entry.layout.chromaTexels(now.looks, entry.original, w, h, out);
    }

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

    int packChanges() {
        return packChanges.get();
    }

    Map<String, Entry> entries() {
        return entries;
    }

    Entry entry(String name) {
        return entries.get(name);
    }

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
