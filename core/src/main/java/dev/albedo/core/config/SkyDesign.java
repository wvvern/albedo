package dev.albedo.core.config;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class SkyDesign {
    public static final int MAX_LAYERS = 8;

    public enum Celestial implements FileKey { SHOW, HIDE }

    public enum Light implements FileKey { FIXED, DAY_NIGHT }

    public enum Extent implements FileKey { SPHERE, HORIZON }

    public enum Render implements FileKey { SHARP, FAST }

    public enum Spikes implements FileKey { SCREEN, SKY }

    public static final SkyDesign NONE = new SkyDesign(Collections.<SkyLayer>emptyList(), Celestial.SHOW, Light.FIXED, Extent.HORIZON);

    private final String name;
    private final List<SkyLayer> layers;
    private final Celestial celestial;
    private final Light light;
    private final Extent extent;
    private final Render render;
    private final Spikes spikes;
    private final SkyTurning turning;

    public SkyDesign(List<SkyLayer> layers, Celestial celestial, Light light, Extent extent) {
        this("", layers, celestial, light, extent, Render.SHARP, Spikes.SCREEN, SkyTurning.DEFAULT);
    }

    public SkyDesign(List<SkyLayer> layers, Celestial celestial, Light light, Extent extent, Render render, Spikes spikes,
            SkyTurning turning) {
        this("", layers, celestial, light, extent, render, spikes, turning);
    }

    public SkyDesign(String name, List<SkyLayer> layers, Celestial celestial, Light light, Extent extent, Render render, Spikes spikes,
            SkyTurning turning) {
        this.name = name == null ? "" : name.trim();
        this.layers = Collections.unmodifiableList(new ArrayList<SkyLayer>(layers));
        this.celestial = celestial;
        this.light = light;
        this.extent = extent;
        this.render = render;
        this.spikes = spikes;
        this.turning = turning;
    }

    public String name() { return name; }

    public List<SkyLayer> layers() { return layers; }

    public Celestial celestial() { return celestial; }

    public Light light() { return light; }

    public Extent extent() { return extent; }

    public Extent drawnExtent() { return turning.turns() ? Extent.SPHERE : extent; }

    public Render render() { return render; }

    public Spikes spikes() { return spikes; }

    public SkyTurning turning() { return turning; }

    public boolean isEmpty() { return layers.isEmpty(); }

    public boolean isFull() { return layers.size() >= MAX_LAYERS; }

    public SkyDesign withName(String next) { return new SkyDesign(next, layers, celestial, light, extent, render, spikes, turning); }

    public SkyDesign withLayers(List<SkyLayer> next) { return new SkyDesign(name, next, celestial, light, extent, render, spikes, turning); }

    public SkyDesign withCelestial(Celestial c) { return new SkyDesign(name, layers, c, light, extent, render, spikes, turning); }

    public SkyDesign withLight(Light l) { return new SkyDesign(name, layers, celestial, l, extent, render, spikes, turning); }

    public SkyDesign withExtent(Extent e) { return new SkyDesign(name, layers, celestial, light, e, render, spikes, turning); }

    public SkyDesign withRender(Render r) { return new SkyDesign(name, layers, celestial, light, extent, r, spikes, turning); }

    public SkyDesign withSpikes(Spikes k) { return new SkyDesign(name, layers, celestial, light, extent, render, k, turning); }

    public SkyDesign withTurning(SkyTurning t) { return new SkyDesign(name, layers, celestial, light, extent, render, spikes, t); }

    public SkyDesign texturesOnly() { return NONE.withCelestial(celestial); }

    public SkyDesign baked() {
        return new SkyDesign("", layers, celestial, light, drawnExtent(), Render.SHARP, Spikes.SCREEN, turning.baked());
    }

    public int nextId() {
        int max = 0;
        for (SkyLayer l : layers) max = Math.max(max, l.id());
        return max + 1;
    }

    public int indexOf(int id) {
        for (int i = 0; i < layers.size(); i++) if (layers.get(i).id() == id) return i;
        return -1;
    }

    public SkyDesign withLayer(int index, SkyLayer layer) {
        List<SkyLayer> next = new ArrayList<SkyLayer>(layers);
        next.set(index, layer);
        return withLayers(next);
    }

    public SkyDesign withAdded(SkyLayer.Kind kind) {
        List<SkyLayer> next = new ArrayList<SkyLayer>(layers);
        next.add(SkyLayer.of(nextId(), kind));
        return withLayers(next);
    }

    public SkyDesign withCopied(int index) {
        List<SkyLayer> next = new ArrayList<SkyLayer>(layers);
        next.add(index + 1, layers.get(index).withId(nextId()));
        return withLayers(next);
    }

    public SkyDesign withoutLayer(int index) {
        int gone = layers.get(index).id();
        List<SkyLayer> next = new ArrayList<SkyLayer>();
        for (int i = 0; i < layers.size(); i++) {
            if (i == index) continue;
            SkyLayer l = layers.get(i);
            next.add(l.mask().layer() == gone ? l.withMask(SkyMask.NONE) : l);
        }
        return withLayers(next);
    }

    public SkyLayer moveBlocker(int index, int by) {
        int other = index + by;
        if (other < 0 || other >= layers.size()) return null;
        SkyLayer lower = layers.get(Math.min(index, other)), upper = layers.get(Math.max(index, other));
        return upper.mask().layer() == lower.id() ? upper : null;
    }

    public SkyDesign withMoved(int index, int by) {
        List<SkyLayer> next = new ArrayList<SkyLayer>(layers);
        Collections.swap(next, index, index + by);
        return withLayers(next);
    }

    public List<SkyLayer> below(int index) {
        return layers.subList(0, Math.max(0, Math.min(index, layers.size())));
    }

    @Override
    public boolean equals(Object o) {
        if (!(o instanceof SkyDesign)) return false;
        SkyDesign d = (SkyDesign) o;
        return d.name.equals(name) && d.celestial == celestial && d.light == light && d.extent == extent && d.render == render
                && d.spikes == spikes && d.turning.equals(turning) && d.layers.equals(layers);
    }

    @Override
    public int hashCode() {
        int h = ((((name.hashCode() * 31 + layers.hashCode()) * 31 + celestial.ordinal()) * 31 + light.ordinal()) * 31 + extent.ordinal()) * 31
                + render.ordinal();
        return (h * 31 + spikes.ordinal()) * 31 + turning.hashCode();
    }
}
